import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, inject, input, output, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { firstValueFrom, tap } from 'rxjs';
import { DistributionControllerService } from '../../api/generated/api/distributionController.service';
import type { CampaignPlayerData, DistributeCard, SharedCardPreview, SharedPile } from '../../api/generated';
import type { ArtworkSource } from '../shared/artwork/artwork-image';
import { PlayingCard } from '../shared/playing-card/playing-card';

@Component({
  selector: 'share-distribution-dialog',
  imports: [FormsModule, MatButtonModule, PlayingCard],
  templateUrl: './distribution-dialog.html',
  styleUrls: ['./share-admin-dialog.css', './distribution-dialog.css'],
})
export class DistributionDialog {
  readonly campaign = input.required<string>();
  readonly session = input.required<string>();
  readonly players = input.required<CampaignPlayerData[]>();
  readonly piles = input.required<SharedPile[]>();
  readonly closed = output<void>();
  readonly delivered = output<string>();
  readonly failed = output<string>();
  readonly pilesRequested = output<void>();
  private readonly distribution = inject(DistributionControllerService);
  private readonly json = { httpHeaderAccept: 'application/json' as const, transferCache: false };
  private readonly deliveryDialog = viewChild<ElementRef<HTMLDialogElement>>('deliveryDialog');
  private generation = 0;
  readonly deliveryPile = signal('');
  readonly newPileName = signal('');
  readonly preview = signal<SharedCardPreview | null>(null);
  readonly deliveryError = signal('');
  readonly deliveryBusy = signal(false);
  readonly uncertain = signal(false);
  readonly previewImageReady = signal(false);
  readonly previewDetailsReady = signal(false);
  readonly destination = signal('group');
  readonly deliveryMode = signal<'' | 'HANDOUT' | 'INVENTORY'>('');
  readonly visibilityChoices = [
    { value: 'front', label: 'Front only' },
    { value: 'back', label: 'Front and back' },
    { value: 'stats', label: 'Front, back and stats' },
  ] as const;
  readonly deliveryVisibility = signal<'front' | 'back' | 'stats'>('front');
  private delivery: DistributeCard | null = null;
  private sourceItem = '';

  isOpen() {
    return this.deliveryDialog()?.nativeElement.open;
  }

  close() {
    ++this.generation;
    this.deliveryDialog()?.nativeElement.close();
    this.preview.set(null);
    this.delivery = null;
    this.uncertain.set(false);
    this.deliveryBusy.set(false);
  }

  readonly previewDetailsImage = (): ArtworkSource | null => this.preview()?.detailsImage && this.delivery ? {
    key: `preview-details:${this.campaign()}:${this.delivery.fingerprint}`,
    load: () => {
      const fingerprint = this.delivery!.fingerprint;
      return this.distribution.previewSharedDetailsImage(this.campaign(), this.delivery!).pipe(tap({
        next: () => { if (this.delivery?.fingerprint === fingerprint) this.previewDetailsReady.set(true); },
        error: () => { if (this.delivery?.fingerprint === fingerprint) this.previewDetailsReady.set(false); },
      }));
    },
  } : null;
  readonly previewArtwork = (): ArtworkSource | null =>
    this.preview()?.artwork && this.delivery
      ? {
          key: `${this.campaign()}.${this.delivery.fingerprint}`,
          load: () => {
            const fingerprint = this.delivery!.fingerprint;
            return this.distribution.previewSharedArtwork(this.campaign(), this.delivery!).pipe(
              tap({
                next: () => {
                  if (this.delivery?.fingerprint === fingerprint) this.previewImageReady.set(true);
                },
                error: () => {
                  if (this.delivery?.fingerprint === fingerprint) this.previewImageReady.set(false);
                },
              }),
            );
          },
        }
      : null;
  async open(item: string, destination: string, pile: string) {
    if (this.uncertain() && this.delivery && this.preview()) {
      this.deliveryDialog()?.nativeElement.showModal();
      return;
    }
    this.sourceItem = item;
    this.destination.set(destination);
    this.deliveryPile.set(pile);
    this.newPileName.set('');
    this.pilesRequested.emit();
    this.deliveryMode.set('');
    this.deliveryError.set('');
    this.uncertain.set(false);
    this.preview.set(null);
    this.delivery = null;
    this.deliveryDialog()?.nativeElement.showModal();
    await this.reviewDelivery();
  }
  async reviewDelivery() {
    const session = this.session();
    if (!session) return;
    const epoch = this.generation;
    this.deliveryVisibility.set('front');
    this.previewImageReady.set(false);
    this.previewDetailsReady.set(false);
    this.deliveryBusy.set(true);
    this.deliveryError.set('');
    try {
      const preview = await firstValueFrom(
        this.distribution.previewSharedCard(
          this.campaign(),
          { session, item: this.sourceItem },
          'body',
          false,
          this.json,
        ),
      );
      if (epoch !== this.generation || !this.deliveryDialog()?.nativeElement.open) return;
      this.delivery = {
        operation: crypto.randomUUID(),
        session,
        item: this.sourceItem,
        fingerprint: preview.fingerprint,
        mode: 'HANDOUT',
        recipient: null,
      };
      this.preview.set(preview);
      this.previewImageReady.set(!preview.artwork);
      this.previewDetailsReady.set(!preview.detailsImage);
      this.uncertain.set(false);
    } catch {
      if (epoch === this.generation) this.deliveryError.set('Cannot load preview. Retry review.');
    } finally {
      if (epoch === this.generation) this.deliveryBusy.set(false);
    }
  }
  async confirmDelivery() {
    if (
      !this.delivery ||
      !this.deliveryMode() ||
      this.deliveryBusy() ||
      !this.previewImageReady() ||
      !this.previewDetailsReady() ||
      (this.destination() === 'group' &&
        this.deliveryPile() === 'new' &&
        !this.newPileName().trim())
    )
      return;
    const epoch = this.generation;
    if (!this.uncertain())
      this.delivery = {
        ...this.delivery,
        mode: this.deliveryMode() as 'HANDOUT' | 'INVENTORY',
        revealBack: this.deliveryVisibility() !== 'front',
        revealStats: this.deliveryVisibility() === 'stats',
        recipient: this.destination() === 'group' ? null : this.destination(),
        pile:
          this.destination() === 'group' && this.deliveryPile() !== 'new'
            ? this.deliveryPile() || undefined
            : undefined,
        newPile:
          this.destination() === 'group' && this.deliveryPile() === 'new'
            ? this.newPileName()
            : undefined,
      };
    this.deliveryBusy.set(true);
    this.deliveryError.set('');
    try {
      await firstValueFrom(
        this.distribution.distributeSharedCard(
          this.campaign(),
          this.delivery,
          'body',
          false,
          this.json,
        ),
      );
      if (epoch !== this.generation) return;
      const destination = this.delivery.recipient || 'group';
      this.uncertain.set(false);
      this.deliveryDialog()?.nativeElement.close();
      this.preview.set(null);
      this.delivered.emit(destination);
    } catch (error) {
      if (epoch !== this.generation) return;
      if (error instanceof HttpErrorResponse && error.status === 404 && error.error?.code === 'sharing.card') {
        this.delivery = null;
        this.preview.set(null);
        this.uncertain.set(false);
        this.deliveryDialog()?.nativeElement.close();
        this.failed.emit('The shared card or player no longer exists. Review the collection before sharing again.');
        return;
      }
      if (error instanceof HttpErrorResponse && error.status === 409) {
        this.delivery = null;
        this.preview.set(null);
        this.pilesRequested.emit();
        this.deliveryError.set(
          error.error?.code === 'sharing.destination'
            ? 'Destination changed. Choose a current destination and review again.'
            : 'Prepared card changed. Review again before sharing.',
        );
      } else {
        this.uncertain.set(true);
        this.deliveryError.set(
          'Delivery could not be confirmed. Retry this delivery to avoid a duplicate.',
        );
      }
    } finally {
      if (epoch === this.generation) this.deliveryBusy.set(false);
    }
  }

}
