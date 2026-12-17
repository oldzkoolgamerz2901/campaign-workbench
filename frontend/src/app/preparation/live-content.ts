import { CurrentSession, LinkCandidate, PreparedItemData, SessionData } from '../../api/generated';

export interface DisplayItem extends PreparedItemData {
  candidate?: LinkCandidate;
  workingDraft?: string;
  workingRevision?: number;
  contentWarning?: string;
}

// Overlay only display fields. Membership, local notes and order always belong to SessionState.
export function displaySession(session: SessionData, live: CurrentSession): SessionData {
  const members = new Map(live.members.map((member) => [member.id, member]));
  const items = session.items.map((item): DisplayItem => {
    const member = members.get(item.id);
    if (member?.state === 'UNRESOLVED')
      return { ...item, contentWarning: 'Library card unavailable. Showing retained content.' };
    if (member?.state === 'RETAINED') {
      const classification = item.capturedSource?.classification;
      const incomplete = classification?.issues?.some(
        (issue) => issue.code === 'session.incomplete',
      );
      const independent = !item.provenance.section || !!member.candidate;
      return {
        ...item,
        candidate: member.candidate ?? undefined,
        contentWarning: incomplete
          ? "Incomplete saved card. This session uses a saved copy. Library edits won't update it."
          : independent
            ? "This session uses a saved copy. Library edits won't update it."
            : undefined,
      };
    }
    if (!member?.card || member.state !== 'CURRENT') return item;
    const card = live.cards[member.card];
    const { body, path, stats, ...metadata } = card.fields;
    const title = metadata.title.trim() ? metadata.title : 'Untitled card';
    const issues = [
      ...card.issues,
      ...card.fitIssues.map((issue) => issue.field + ': ' + issue.code),
    ];
    return {
      id: item.id,
      notes: item.notes,
      title,
      markdown: body,
      anchors: card.anchors,
      workingDraft: card.draft,
      workingRevision: card.revision,
      contentWarning: card.ready
        ? undefined
        : 'Incomplete card. ' + (issues.join(' · ') || 'Review in Write.'),
      image: card.image,
      detailsImage: card.detailsImage,
      stats,
      provenance: {
        ...item.provenance,
        path,
        authored: null,
        kind: 'current',
        contentHash: card.draft + ':' + card.revision,
      },
      capturedSource: { classification: { metadata: { ...metadata, title, id: card.card } } },
    };
  });
  return { ...session, items };
}
