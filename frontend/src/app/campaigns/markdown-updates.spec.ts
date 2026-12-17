import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import {
  CardLibraryControllerService,
  LibraryEntry,
  PreparationControllerService,
} from '../../api/generated';
import { WritingState } from '../writing/writing-state';
import { UnifiedLibraryState } from './unified-library-state';
import { MarkdownUpdates } from './markdown-updates';
import { markdownSummary, safeSelection } from './markdown-status';

const card = (i: number): LibraryEntry => ({
  key: String(i),
  title: 'Card ' + i,
  card: 'card-' + i,
  draft: 'draft-' + i,
  revision: 0,
  sources: [{ syncState: 'MARKDOWN_CHANGED', safeUpdate: true, capture: 'first', path: i + '.md' }],
});

describe('C3 Markdown selection', () => {
  it('keeps synchronized and local-only edits quiet and fails closed on identity conflicts', () => {
    expect(
      markdownSummary([
        { sources: [{ syncState: 'SYNCHRONIZED' }] },
        { sources: [{ syncState: 'CARD_CHANGED' }] },
      ]),
    ).toBe('No Markdown changes');
    expect(safeSelection({ ...card(0), conflicts: ['duplicate'] })).toBeNull();
    expect(
      safeSelection({ ...card(1), sources: [...card(1).sources!, ...card(2).sources!] }),
    ).toBeNull();
    expect(safeSelection({ ...card(2), revision: undefined })).toBeNull();
  });

  it('guards both save boundaries and accounts for every card after transport failure', async () => {
    const flush = vi.fn().mockResolvedValue(false);
    const sessionsUsingCards = vi.fn().mockReturnValue(of({ sessions: [] }));
    const updateMarkdown = vi.fn().mockReturnValue(throwError(() => new Error('lost connection')));
    const reload = vi.fn();
    const entries = Array.from({ length: 12 }, (_, i) => card(i));
    TestBed.configureTestingModule({
      providers: [
        { provide: WritingState, useValue: { flush } },
        { provide: PreparationControllerService, useValue: { sessionsUsingCards } },
        { provide: CardLibraryControllerService, useValue: { updateMarkdown } },
        {
          provide: UnifiedLibraryState,
          useValue: {
            campaign: () => 'campaign',
            markdownCatalogue: async () => entries,
            markdownAttention: () => false,
            notice: { set: vi.fn() },
            reload,
            loading: () => false,
            sourceBusy: () => false,
            assemblyRunning: () => false,
            adding: () => false,
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(MarkdownUpdates);
    fixture.detectChanges();
    fixture.nativeElement.querySelector('dialog').showModal = vi.fn();
    const dialog = fixture.componentInstance;
    await dialog.open();
    dialog.query.set('0.md');
    dialog.selectVisible();
    expect(dialog.selected()).toHaveLength(2);
    dialog.query.set('');
    dialog.selectVisible();
    expect(dialog.selected()).toHaveLength(12);
    await dialog.confirm();
    expect(sessionsUsingCards).not.toHaveBeenCalled();
    flush.mockResolvedValueOnce(true);
    await dialog.confirm();
    await dialog.apply();
    expect(updateMarkdown).not.toHaveBeenCalled();
    flush.mockResolvedValue(true);
    await dialog.apply();
    expect(updateMarkdown).toHaveBeenCalledTimes(1);
    expect(dialog.results().filter((row) => row.problem?.includes('unknown'))).toHaveLength(10);
    expect(dialog.results().filter((row) => row.problem?.includes('Not attempted'))).toHaveLength(
      2,
    );
    expect(reload).toHaveBeenCalledOnce();
  });
});
