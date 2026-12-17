import {
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { firstValueFrom } from 'rxjs';
import {
  CardLibraryControllerService,
  LibraryEntry,
  MarkdownSelection,
  PreparationControllerService,
} from '../../api/generated';
import { WritingState } from '../writing/writing-state';
import { UnifiedLibraryState } from './unified-library-state';
import { markdownIssue, markdownStatus, safeSelection } from './markdown-status';

type Selection = { title: string; pin: MarkdownSelection };
type Result = Selection & { problem?: string };
const json = { httpHeaderAccept: 'application/json' as const };

@Component({
  selector: 'markdown-updates',
  imports: [MatButtonModule],
  templateUrl: './markdown-updates.html',
  styleUrls: ['./markdown-review.css', './markdown-updates.css'],
})
export class MarkdownUpdates {
  readonly library = inject(UnifiedLibraryState);
  private readonly writing = inject(WritingState);
  private readonly api = inject(CardLibraryControllerService);
  private readonly preparation = inject(PreparationControllerService);
  private readonly lifecycle = inject(DestroyRef);
  readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  readonly status = markdownStatus;
  readonly safe = safeSelection;
  readonly phase = signal<'browse' | 'confirm' | 'results'>('browse');
  readonly busy = signal(false);
  readonly error = signal('');
  readonly issues = signal(false);
  readonly query = signal('');
  readonly entries = signal<LibraryEntry[]>([]);
  readonly changes = computed(() => this.entries().filter(markdownStatus));
  readonly problems = computed(() => this.entries().filter(markdownIssue));
  readonly visible = computed(() => {
    const term = this.query().trim().toLowerCase();
    return (this.issues() ? this.problems() : this.changes()).filter((entry) =>
      [
        entry.title,
        markdownStatus(entry),
        ...(entry.sources ?? []).map((source) => source.path),
      ].some((value) => value?.toLowerCase().includes(term)),
    );
  });
  readonly selected = signal<Selection[]>([]);
  readonly ids = computed(() => new Set(this.selected().map((item) => item.pin.draft)));
  readonly sessions = signal(0);
  readonly results = signal<Result[]>([]);
  readonly succeeded = computed(() => this.results().filter((row) => !row.problem).length);
  private campaign = '';

  private current() {
    return !this.lifecycle.destroyed && this.campaign === this.library.campaign();
  }

  async open() {
    if (this.busy()) return;
    this.campaign = this.library.campaign();
    this.phase.set('browse');
    this.issues.set(false);
    this.query.set('');
    this.entries.set([]);
    this.selected.set([]);
    this.results.set([]);
    this.error.set('');
    this.busy.set(true);
    this.dialog().nativeElement.showModal();
    try {
      const entries = await this.library.markdownCatalogue();
      if (this.current()) this.entries.set(entries);
    } catch (error) {
      this.error.set(error instanceof Error ? error.message : 'Could not load Markdown changes.');
    } finally {
      this.busy.set(false);
    }
  }

  inspect(entry: LibraryEntry) {
    this.dialog().nativeElement.close();
    if (this.current()) void this.library.open(entry);
  }

  toggle(entry: LibraryEntry) {
    const pin = safeSelection(entry);
    if (!pin) return;
    this.selected.update((items) =>
      this.ids().has(pin.draft)
        ? items.filter((item) => item.pin.draft !== pin.draft)
        : [...items, { title: entry.title ?? pin.path!, pin }],
    );
  }

  selectVisible() {
    const items = new Map(this.selected().map((item) => [item.pin.draft, item]));
    for (const entry of this.visible()) {
      const pin = safeSelection(entry);
      if (pin) items.set(pin.draft, { title: entry.title ?? pin.path!, pin });
    }
    this.selected.set([...items.values()]);
  }

  async confirm() {
    if (this.busy() || !this.selected().length || !this.current()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      if (!(await this.writing.flush())) throw new Error('Resolve pending edits in Write first.');
      if (!this.current()) return;
      const cards = this.selected().map((row) => row.pin.card!);
      const usage = await firstValueFrom(this.preparation.sessionsUsingCards(this.campaign, cards));
      if (!this.current()) return;
      this.sessions.set(usage.sessions.length);
      this.phase.set('confirm');
    } catch (error) {
      this.error.set(error instanceof Error ? error.message : 'Could not check session usage.');
    } finally {
      this.busy.set(false);
    }
  }

  async apply() {
    if (this.busy() || this.phase() !== 'confirm' || !this.current()) return;
    this.busy.set(true);
    this.error.set('');
    try {
      if (!(await this.writing.flush())) {
        this.error.set('Resolve pending edits in Write first.');
        return;
      }
      const selected = this.selected();
      for (let start = 0; start < selected.length; start += 10) {
        if (!this.current()) return;
        const batch = selected.slice(start, start + 10);
        const selections = batch.map((row) => row.pin);
        try {
          const response = await firstValueFrom(
            this.api.updateMarkdown(this.campaign, { selections }, 'body', false, json),
          );
          const rows = batch.map((row) => {
            const outcome = response.outcomes?.find((item) => item.draft === row.pin.draft);
            if (outcome?.saved) {
              this.writing.acceptMarkdownUpdate(outcome.saved, row.pin.revision);
              return row;
            }
            return {
              ...row,
              problem: outcome?.problem ?? 'Result unknown. Check the card before retrying.',
            };
          });
          this.results.update((previous) => [...previous, ...rows]);
        } catch {
          this.results.update((previous) => [
            ...previous,
            ...batch.map((row) => ({
              ...row,
              problem: 'Result unknown. Check the card before retrying.',
            })),
            ...selected
              .slice(start + batch.length)
              .map((row) => ({ ...row, problem: 'Not attempted after a request failed.' })),
          ]);
          break;
        }
      }
      this.phase.set('results');
      if (this.current()) {
        this.library.notice.set('');
        await this.library.reload();
        if (this.current() && this.succeeded()) await this.library.checkMarkdownAttention();
      }
    } finally {
      this.busy.set(false);
    }
  }
}
