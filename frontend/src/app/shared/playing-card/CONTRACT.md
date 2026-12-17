# Full-card presentation

Scope: shared full-card presentation and temporary viewer state. Approved card communication requirements and accepted architecture/CD2 scope (2026-11-17) refine the earlier card-front requirements; this contract grants no phase authorization.

- **CFP-R2.1** — Each displayed full card shall start with visible front text. Hide text shall hide the entire front panel, retaining artwork, Show text, flip and supported document controls; it shall leave the back unchanged.
- **CFP-R2.2** — A visibility choice shall belong to that displayed card alone, survive flips and unrelated updates, and reset for a different card or reopened view. It shall never be persisted or synchronized.
- **CFP-R2.3** — Keyboard, pointer and touch visibility controls shall not select, expand, move or flip cards. Details shall show permitted back text/stats and an optional image after that text, without type, quote, summary or tags. Front summary is independent of back/stats disclosure. Hidden text shall not alter fit eligibility.

Sources owns canonical geometry and fit (CFP-R1.1 in its package contract). Rendering rejects incompatible profiles and unavailable fonts rather than substituting capacity. Thumbnails and catalogue rows are excluded.

Evidence: `playing-card.spec.ts` CF2 viewer-local tests assert independent instances, lifecycle, event isolation, literal reading and preserved document/back access. `card-layout-renderer.spec.ts` covers profile/font failures; backend `CardLayoutTest` covers fit and geometry. Browser journeys and remaining coverage limits are recorded in `docs/implementation-plan.md` and `docs/card-front-contract-evaluation.md`.

- **CFP-R3.1** — Physical fronts shall show title/optional quote and bounded optional summary, truncating summary without fit issues. Physical backs shall retain title/type, Flip and conditional Details, with no internal scrolling or content-driven font shrinking.
- **CFP-R3.2** — Deliberate back overflow shall show complete fitting lines and visible continuation. One Details window shall provide complete available information on overflow or layout failure, preserving literal text. A complete fitting card shall not offer a no-op Details action.
- **CFP-R3.3** — Details activation and interaction shall remain independent of selection, document access, flip and drag. Closing by an outside pointer gesture or Escape shall return focus to its opener when retained. Changed card content/context shall close stale Details.

Sources CFP-R1.1–R1.2 and CD2 layout/backend/browser checks provide the refined traceability; developer and formal evidence is recorded in the implementation plan and verification record. CD5 adds optional structured stats under CFP-R3.4 below. CD4 adds one optional Details image: it is uncropped in the same Details window and available regardless of back reveal, with explicit loading/failure/retry; equivalent image-loader identities preserve reading. CD3 adds disclosure: unrevealed cards remain flippable with title/type and “Back not revealed”; Details and layout requests must contain only permitted content. Server-side projection is the disclosure authority.

- **CFP-R3.4** — Optional stats shall appear on the back alongside independent back text using complete coherent groups and fixed typography. One Details window shall retain all permitted stat values and authored order. Withheld stats shall be absent from presentation and layout inputs. Stat-free cards shall retain their existing presentation.

CD5 traceability: `StructuredStatsLayoutTest`, `StructuredStatsIntegrationTest`, the stats-enhanced Sharing projection lifecycle test, `playing-card.spec.ts`, `writing-state.spec.ts`, `structured-stats.spec.ts` and canonical renderer fixtures. Formal evidence is recorded separately in `docs/verification.md`.

- **CFP-R4.1** — A full card shall keep one Flip target at its top-right edge across both faces and while other controls appear or disappear. Pointer and touch users shall be able to flip again at the same spot once the animation finishes. Keyboard activation shall retain focus on Flip.
- **CFP-R4.2** — Hide/Show text, Details and Flip shall use compact, high-contrast icons, 44 × 44 CSS-pixel targets, accessible action names and hover and keyboard-focus tooltips. Their positions shall preserve the canonical face, typography, and content capacity. They shall not activate document reading, card or pile selection, expansion, dragging or movement.

C14 implements UX-02–04 across full cards, including projected Play and Sharing actions where supported. Thumbnails and catalogue rows are outside this scope. C14 coverage extends `card-flip.spec.ts`, `card-geometry.spec.ts` and `sharing-gestures.spec.ts`. Conditional Details, layout and disclosure remain covered by CFP-R2 and CFP-R3 checks.

W1 (2026-12-17) supersedes earlier front-only-title/quote and complete-front fallback requirements. Summary remains fully stored/exported; Details is for complete permitted back content and its image. Outside dismissal requires both pointer start and end outside; inside interactions and inside-to-outside drags retain the modal and its parent.

- **CFP-R5.1** — In the Write preview, editing a card shall retain its last validated rendering during a replacement layout check without showing a checking message. The replacement shall only display after validation. A genuine failure shall show fit or rendering feedback. Autosave-only revisions shall not restart layout checks, and switching cards shall clear the previous rendering.

WRITE-12 traceability: `write-simplification.spec.ts` delays a layout response, checks the visible prior title, verifies replacement and request counts after autosave, switches cards with layout delayed, and exercises layout failure and recovery.
