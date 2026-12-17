import { Component, ElementRef, computed, inject, input, output, signal, viewChild } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom, tap } from 'rxjs';
import { CopyUpdateControllerService } from '../../api/generated/api/copyUpdateController.service';
import type { ConfirmSharedCopyUpdate, SharedCopyReview } from '../../api/generated';
import type { ArtworkSource } from '../shared/artwork/artwork-image';
import { PlayingCard } from '../shared/playing-card/playing-card';

@Component({
  selector: 'copy-update-dialog',
  imports: [PlayingCard],
  templateUrl: './copy-update-dialog.html',
  styleUrl: './copy-update-dialog.css',
})
export class CopyUpdateDialog {
  readonly campaign = input.required<string>();
  readonly updated = output<void>();
  readonly closed = output<void>();

  private readonly api = inject(CopyUpdateControllerService);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private anchor = '';
  private generation = 0;
  private request: ConfirmSharedCopyUpdate | null = null;

  readonly review = signal<SharedCopyReview | null>(null);
  readonly selected = signal<string[]>([]);
  readonly focused = signal('');
  readonly error = signal('');
  readonly busy = signal(false);
  readonly uncertain = signal(false);
  readonly needsReview = signal(false);
  readonly frontReady = signal(false);
  readonly detailsReady = signal(false);
  readonly preview = computed(() => this.review()?.copies.find((copy) => copy.card.id === this.focused()));
  readonly front = computed(() => this.reviewImage(false));
  readonly details = computed(() => this.reviewImage(true));
  readonly canConfirm = computed(() =>
    !!this.review() && this.selected().length > 0 && this.frontReady() && this.detailsReady() &&
    !this.busy() && !this.needsReview()
  );

  open(anchor: string, selectAnchor: boolean) {
    this.anchor = anchor;
    this.dialog().nativeElement.showModal();
    void this.load(selectAnchor);
  }

  close() {
    ++this.generation;
    this.dialog().nativeElement.close();
  }

  onClose() {
    if (this.dialog().nativeElement.open) return;
    ++this.generation;
    this.busy.set(false);
    this.review.set(null);
    this.closed.emit();
  }

  async load(selectAnchor = false) {
    const generation = ++this.generation;
    this.review.set(null);
    this.selected.set([]);
    this.focused.set('');
    this.error.set('');
    this.needsReview.set(false);
    this.uncertain.set(false);
    this.request = null;
    this.frontReady.set(false);
    this.detailsReady.set(false);
    this.busy.set(true);
    try {
      const review = await firstValueFrom(this.api.reviewSharedCopies(this.campaign(), this.anchor));
      if (generation !== this.generation) return;
      const anchor = review.copies.find((copy) => copy.card.id === this.anchor);
      const first = anchor ?? review.copies[0];
      this.focused.set(first?.card.id ?? '');
      this.selected.set(selectAnchor && anchor ? [anchor.card.id] : []);
      this.frontReady.set(!first?.card.artwork);
      this.detailsReady.set(!first?.card.detailsImage);
      this.review.set(review);
    } catch (error) {
      if (generation !== this.generation) return;
      this.error.set(error instanceof HttpErrorResponse && error.status === 409
        ? 'The saved origin or its artwork could not be verified.'
        : 'Could not load the review.');
    } finally {
      if (generation === this.generation) this.busy.set(false);
    }
  }

  select(id: string, checked: boolean) {
    this.selected.update((selected) => checked ? [...selected, id] : selected.filter((item) => item !== id));
    if (checked) this.focused.set(id);
  }

  selectAll() {
    this.selected.set(this.review()?.copies.map((copy) => copy.card.id) ?? []);
  }

  async confirm() {
    const review = this.review();
    if (!review || !this.canConfirm()) return;
    const generation = this.generation;
    this.request ??= {
      operation: crypto.randomUUID(),
      logicalCard: review.logicalCard,
      copies: Object.fromEntries(review.copies.filter((copy) => this.selected().includes(copy.card.id))
        .map((copy) => [copy.card.id, copy.stamp])),
    };
    this.busy.set(true);
    this.error.set('');
    try {
      await firstValueFrom(this.api.confirmSharedCopyUpdate(this.campaign(), this.request));
      if (generation !== this.generation) return;
      this.updated.emit();
      this.close();
    } catch (error) {
      if (generation !== this.generation) return;
      const stale = error instanceof HttpErrorResponse && (error.status === 409 || error.status === 400);
      this.needsReview.set(stale);
      this.uncertain.set(!stale);
      this.error.set(stale
        ? 'Copies or saved content changed. Review again before updating.'
        : 'Could not confirm the result. Retry this update.');
    } finally {
      if (generation === this.generation) this.busy.set(false);
    }
  }

  private reviewImage(details: boolean): ArtworkSource | null {
    const review = this.review();
    const card = review?.copies[0]?.card;
    const key = details ? card?.detailsImageKey : card?.artworkKey;
    if (!review || !key) return null;
    const generation = this.generation;
    const campaign = this.campaign();
    const ready = details ? this.detailsReady : this.frontReady;
    return {
      key: `copy-review:${campaign}:${details}:${key}`,
      load: () => this.api.getCopyReviewImage(campaign, review.logicalCard, review.sourceFingerprint, details).pipe(tap({
        next: () => { if (generation === this.generation) ready.set(true); },
        error: () => {
          if (generation !== this.generation) return;
          ready.set(false);
          this.needsReview.set(true);
          this.error.set('Could not load the reviewed image. Reload the review.');
        },
      })),
    };
  }
}
