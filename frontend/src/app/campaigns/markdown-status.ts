import { LibraryEntry, MarkdownSelection } from '../../api/generated';

export function markdownStatus(entry: LibraryEntry) {
  if (entry.conflicts?.length || (entry.sources?.length ?? 0) > 1) return 'Conflict';
  switch (entry.sources?.[0]?.syncState) {
    case 'MARKDOWN_CHANGED':
      return 'Markdown changed';
    case 'BOTH_CHANGED':
      return 'Both changed';
    case 'NEW':
      return 'New';
    case 'FILE_MISSING':
      return 'File missing';
    case 'CONFLICT':
      return 'Conflict';
    case 'REVIEW_REQUIRED':
      return 'Needs review';
    default:
      return '';
  }
}

export function markdownIssue(entry: LibraryEntry) {
  const status = markdownStatus(entry);
  return (
    status === 'Both changed' ||
    status === 'Conflict' ||
    status === 'File missing' ||
    status === 'Needs review' ||
    (status === 'Markdown changed' && !entry.sources?.[0]?.safeUpdate) ||
    !!entry.classification?.issues?.length
  );
}

export function markdownSummary(entries: LibraryEntry[]) {
  const counts = new Map<string, number>();
  for (const entry of entries) {
    const label = markdownStatus(entry);
    if (label) counts.set(label, (counts.get(label) ?? 0) + 1);
  }
  return (
    [...counts].map(([label, count]) => count + ' ' + label.toLowerCase()).join(' · ') ||
    'No Markdown changes'
  );
}

export function markdownSelection(entry: LibraryEntry): MarkdownSelection | null {
  const source = entry.sources?.[0];
  if (
    !entry.draft ||
    !entry.card ||
    entry.revision == null ||
    !source?.capture ||
    !source.path ||
    entry.conflicts?.length ||
    entry.sources?.length !== 1
  )
    return null;
  return {
    card: entry.card,
    draft: entry.draft,
    revision: entry.revision,
    capture: source.capture,
    path: source.path,
    syncState: source.syncState,
  };
}

export function safeSelection(entry: LibraryEntry) {
  return entry.sources?.[0]?.safeUpdate && markdownStatus(entry) === 'Markdown changed'
    ? markdownSelection(entry)
    : null;
}
