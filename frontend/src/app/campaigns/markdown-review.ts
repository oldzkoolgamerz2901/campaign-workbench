import { confirmCardChange } from '../writing/confirm-card-change';
import { markdownSelection } from './markdown-status';
import {
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MatButtonModule } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import {
  CardLibraryControllerService,
  LibraryEntry,
  MarkdownDecision,
  MarkdownReview,
  MarkdownSelection,
  MarkdownValues,
  PreparationControllerService,
} from '../../api/generated';
import { WritingState } from '../writing/writing-state';
import { UnifiedLibraryState } from './unified-library-state';

const json = { httpHeaderAccept: 'application/json' as const };

export function markdownLabel(entry: LibraryEntry) {
  if (!entry.draft || entry.conflicts?.length || entry.sources?.length !== 1) return '';
  switch (entry.sources[0].syncState) {
    case 'MARKDOWN_CHANGED':
      return 'Markdown changed';
    case 'BOTH_CHANGED':
      return 'Card and Markdown both changed';
    case 'REVIEW_REQUIRED':
      return 'Markdown needs review';
    default:
      return '';
  }
}

const fields: [keyof MarkdownValues, string][] = [
  ['title', 'Title'],
  ['type', 'Card type'],
  ['quote', 'Quote'],
  ['summary', 'Summary'],
  ['tags', 'Tags'],
  ['backText', 'Card back'],
  ['body', 'Document'],
];

function display(value: string | string[] | undefined) {
  if (Array.isArray(value)) return value.length ? JSON.stringify(value) : '';
  return (value ?? '').replace(/\r\n?/g, '\n');
}

// Skip long identical runs at the edges without constructing a quadratic diff.
export function markdownChanges(review: MarkdownReview) {
  return fields.flatMap(([field, label]) => {
    const saved = display(review.saved[field]),
      incoming = display(review.incoming[field]);
    if (saved === incoming) return [];
    let start = 0,
      end = 0;
    const limit = Math.min(saved.length, incoming.length);
    while (start < limit && saved[start] === incoming[start]) start++;
    while (
      end < limit - start &&
      saved[saved.length - 1 - end] === incoming[incoming.length - 1 - end]
    )
      end++;
    const compact = (value: string) =>
      (start > 140 ? '…' : '') +
      value.slice(Math.max(0, start - 140), value.length - Math.max(0, end - 140)) +
      (end > 140 ? '…' : '');
    return [
      {
        field,
        label,
        saved,
        incoming,
        left: compact(saved),
        right: compact(incoming),
        shortened: start > 140 || end > 140,
      },
    ];
  });
}

@Component({
  selector: 'markdown-review-dialog',
  imports: [MatButtonModule],
  templateUrl: './markdown-review.html',
  styleUrl: './markdown-review.css',
})
export class MarkdownReviewDialog {
  private readonly library = inject(UnifiedLibraryState);
  private readonly writing = inject(WritingState);
  private readonly api = inject(CardLibraryControllerService);
  private readonly sessions = inject(PreparationControllerService);
  private readonly lifecycle = inject(DestroyRef);
  readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  readonly entry = computed(() => {
    const selected = this.library.selectedEntry();
    if (!selected?.key) return null;
    // Add can create a working card while the reader still displays its captured source.
    const latest = this.library
      .entries()
      .find((row) => row.key === selected.key && (!selected.draft || row.draft === selected.draft));
    return latest ?? (this.library.stale() ? null : selected);
  });
  readonly label = computed(() => {
    const entry = this.entry();
    return entry ? markdownLabel(entry) : '';
  });
  readonly pending = computed(
    () =>
      this.library.refreshing() ||
      this.library.loading() ||
      this.library.assemblyRunning() ||
      this.library.adding() ||
      this.library.reading(),
  );
  readonly review = signal<MarkdownReview | null>(null);
  readonly changes = computed(() => {
    const data = this.review();
    return data ? markdownChanges(data) : [];
  });
  readonly usedIn = signal<string[]>([]);
  readonly error = signal('');
  readonly saving = signal(false);
  private request = 0;
  private reviewed?: { campaign: string; selection: MarkdownSelection };

  private current(request: number, campaign: string, selection: MarkdownSelection) {
    return (
      !this.lifecycle.destroyed &&
      request === this.request &&
      campaign === this.library.campaign() &&
      selection.draft === this.entry()?.draft
    );
  }
  private async flush() {
    if (!(await this.writing.flush()))
      throw new Error('Resolve unsaved changes in Write before reviewing Markdown.');
  }
  private message(error: unknown) {
    if (error instanceof HttpErrorResponse)
      return (
        error.error?.detail ??
        'Could not confirm the result. Reload the selected document before trying again.'
      );
    return error instanceof Error ? error.message : 'Could not review this file.';
  }
  async open() {
    const entry = this.entry(),
      selection = entry && markdownSelection(entry),
      campaign = this.library.campaign();
    if (!selection || !entry?.card || !this.label()) return;
    const request = ++this.request;
    this.reviewed = undefined;
    this.error.set('');
    this.review.set(null);
    this.dialog().nativeElement.showModal();
    try {
      await this.flush();
      if (!this.current(request, campaign, selection)) return;
      const [review, usage] = await Promise.all([
        firstValueFrom(this.api.reviewMarkdown(campaign, selection, 'body', false, json)),
        firstValueFrom(this.sessions.sessionsUsingCard(campaign, entry.card, 'body', false, json)),
      ]);
      if (!this.current(request, campaign, selection)) return;
      this.reviewed = { campaign, selection };
      this.usedIn.set(usage.sessions.map((s) => s.title));
      this.review.set(review);
    } catch (error) {
      if (this.current(request, campaign, selection)) {
        this.error.set(this.message(error));
        if (error instanceof HttpErrorResponse && error.status === 409)
          this.library.stale.set(true);
      }
    }
  }
  cancel() {
    this.request++;
    this.reviewed = undefined;
    this.dialog().nativeElement.close();
  }
  async decide(choice: MarkdownDecision.ChoiceEnum) {
    if (!this.reviewed || this.saving() || this.error()) return;
    const { campaign, selection } = this.reviewed,
      request = this.request;
    this.saving.set(true);
    try {
      await this.flush();
      if (!this.current(request, campaign, selection)) return;
      const result = await confirmCardChange(
        (confirmation) => this.api.decideMarkdown(campaign,
          confirmation ? { selection, choice, confirmation } : { selection, choice }, 'body', false, json),
        () => this.current(request, campaign, selection),
      );
      if (!result) return;
      const saved = result.value;
      this.writing.acceptMarkdownUpdate(saved, selection.revision);
      if (!this.current(request, campaign, selection)) return;
      this.cancel();
      await this.library.reopen();
      if (
        !this.lifecycle.destroyed &&
        campaign === this.library.campaign() &&
        selection.draft === this.entry()?.draft &&
        !this.library.error()
      ) {
        this.library.notice.set(
          choice === 'UPDATE'
            ? 'Card updated from Markdown.'
            : 'Saved card kept. Markdown file unchanged.',
        );
        await this.library.checkMarkdownAttention();
      }
    } catch (error) {
      if (this.current(request, campaign, selection)) {
        this.error.set(this.message(error));
        this.library.stale.set(true);
      }
    } finally {
      this.saving.set(false);
    }
  }
}
