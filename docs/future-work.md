# Future work and unresolved choices

For the approved C10–C14 sequence, see the [implementation roadmap](implementation-plan.md#combined-card-lifecycle-and-share--approved-roadmap-2026-12-15). Each increment needs its own approval.

## Accepted direction with open decisions

| Area | Work to resolve |
| --- | --- |
| Creative co-author and source authority | Confirm a representative evaluation session, designated authorities and actual playthrough state with the owner. Preserve campaign conversations, explicit source overrides, approved guidance, retained conflicts, exact request context and distinct provenance. Metadata status and filename recency do not settle canon. [Requirements](product-specification.md#creative-co-author--accepted-requirements--2026-10-19) · [Architecture and open choices](history/implementation-plan-2026-10-24.md#creative-co-author--accepted-architectural-direction-and-open-choices--2026-10-19) · [Sea Witch register](sea-witch-manual-review.md) |
| AI provider and spending | Investigate subscription-first access, usable models, data handling, allowances and OS credential storage at execution time. Separately billed API use requires explicit enablement and a budget. [Requirements](product-specification.md#ai-access-and-spending) |
| Session-use operations | Define release packaging and startup expectations for regular laptop use. The development launcher and player bundle cover narrower needs. [Local-operation requirements](product-specification.md#r12--local-laptop-operation-and-offline-play) |

## Proposals and deferred ideas

- A complete Workbench backup/restore would span application state, PostgreSQL, assets, Sharing and device credentials. Define consistency, secure credential handling, restore failure behavior and the boundary with external campaign files. Session exports and Writing recovery serve separate purposes.
- General source history, note-to-resource promotion, multiple primary note associations and recent-Scene shortcuts remain deferred. Ship accounting, interactive maps and comprehensive consistency audits remain exploratory. See the [original exclusions](product-specification.md#initial-exclusions) and [concept](../concept.md).
- Physical device/browser acceptance, accessibility, large datasets and forced-termination recovery may warrant separately scoped work. See the [verification limits](verification.md#known-limits-and-open-acceptance).

## Architecture-health roadmap — proposed, not approved for implementation

The review recommends retaining the modular monolith. AH1–AH5 are proposals. Verify the dated examples against current code before relying on them.

| Increment | Proposed scope | Completion criteria |
| --- | --- | --- |
| AH1 — Domain language and identity | Agree canonical logical-card, Source document/capture, Draft, prepared-item, Scene-association, Play-workspace and PlayNote definitions. Use existing domain documents and a concise glossary only when approved. | Vocabulary agrees with behavior; imported copies, revisions, sections and removed originals are unambiguous. Record mismatches without behavior changes. |
| AH2 — Explicit consistency contracts | Trace campaign locking, Library association reconciliation and other read-triggered writes; make effects explicit while initially preserving transaction boundaries. | Callers can identify locking and persistence. Atomic Add, retries, archive rollback and identity guarantees remain protected. Reduce lock scope only with evidence. |
| AH3 — Frontend session coordination | Define a focused owner for departure, coordinated saves and workspace transitions; remove Library access through Preparation's Play state. | Explicit coordination contract; domain-specific states retain ownership; save ordering, cancelled departure, uncertain delivery and originating-session safety remain intact. |
| AH4 — Cohesive domain transitions | Consolidate pure PlayWorkspace movement/Scene invariants and rejection rules in domain operations. Keep loading, transactions and persistence in application services. | Pure tests cover accepted/rejected transitions; orchestration does not duplicate domain rules; runtime/archive behavior stays stable. |
| AH5 — Boundary enforcement and integration | Tighten architecture checks to the approved dependencies; separate domain and HTTP-schema concepts where the earlier increments demonstrate value. | Rules enforce intended boundaries; integration checks pass; remaining exceptions have documented rationale. |

Recommended order: AH1 → AH2 → AH3 → AH4 → AH5. Each needs a bounded design/plan and phase authorization; approvals can cover multiple phases together. Developer test starts do not need individual approval. Protect frozen identity, atomic Add, campaign isolation, archive recovery, placement preservation and unsaved-work guards.

Review evidence to revisit: `SessionState` and the shared Prepare/Play workspace coordinate multiple lifecycles; Library calls `preparation.play.flush()` and inspects preparation revision state. `PlayWorkspace.move()` relies on application-level membership/Scene/bounds checks. `Campaigns.configuration()` acquires a pessimistic write lock; Library snapshot composition can persist Source associations. Public API objects also carry Jackson/OpenAPI concerns. These are maintainability risks and consistency tradeoffs, not proof of functional failure or a reason for blanket abstractions.

Exclude microservices, event infrastructure, generic repository layers, wholesale DTO duplication, blanket UUID wrappers and a frontend state-management rewrite. Preserve existing ports, ownership and tested consistency. Domain definitions and naming changes remain proposals until resolved with the owner.
