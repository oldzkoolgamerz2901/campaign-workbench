import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { CardLibraryControllerService, PreparationControllerService } from '../../api/generated';
import { WritingState } from '../writing/writing-state';
import { UnifiedLibraryState } from './unified-library-state';
import { markdownChanges, MarkdownReviewDialog } from './markdown-review';

describe('Individual Markdown review', () => {
  it('shows removals, retains full long text and ignores equivalent line endings', () => {
    const common = 'unchanged '.repeat(60);
    const changes = markdownChanges({
      saved: { body: common + 'old' + common, quote: 'remove', summary: 'a\r\nb' },
      incoming: { body: common + 'new' + common, quote: '', summary: 'a\nb' },
    });
    expect(changes.map((c) => c.field)).toEqual(['quote', 'body']);
    expect(changes[0].incoming).toBe('');
    expect(changes[1].shortened).toBe(true);
    expect(changes[1].right).toContain('new');
    expect(changes[1].saved).toEqual(common + 'old' + common);
  });

  it('blocks comparison when pending edits cannot be saved', async () => {
    const api = { reviewMarkdown: vi.fn() };
    const entry = {
      key: 'one',
      card: 'one',
      draft: 'd',
      revision: 0,
      sources: [{ path: 'npc.md', capture: 'c', syncState: 'MARKDOWN_CHANGED' }],
    };
    const idle = signal(false);
    TestBed.configureTestingModule({
      providers: [
        { provide: WritingState, useValue: { flush: vi.fn().mockResolvedValue(false) } },
        { provide: CardLibraryControllerService, useValue: api },
        { provide: PreparationControllerService, useValue: {} },
        {
          provide: UnifiedLibraryState,
          useValue: {
            selectedEntry: signal(entry),
            entries: signal([entry]),
            campaign: signal('campaign'),
            refreshing: idle,
            loading: idle,
            assemblyRunning: idle,
            adding: idle,
            reading: idle,
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(MarkdownReviewDialog);
    fixture.detectChanges();
    const modal = fixture.nativeElement.querySelector('dialog');
    modal.showModal = vi.fn();
    await fixture.componentInstance.open();
    expect(fixture.componentInstance.error()).toContain('unsaved changes');
    expect(api.reviewMarkdown).not.toHaveBeenCalled();
  });
});
