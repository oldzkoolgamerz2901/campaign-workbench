# Implementation plan

For approved behavior, start at the [product specification](product-specification.md). This page records accepted architecture, current scope and developer checks. Formal results are in [verification](verification.md). Execution approval is scoped to the current conversation.

## Current delivery

The approved card lifecycle roadmap is below. C1–C8 have delivery records. C9 passed formal verification and the owner accepted it. C10 passed formal verification and the owner accepted it. C11 passed formal verification and the owner accepted it. Review the [known Writing baseline](verification.md#known-limits-and-open-acceptance) when selecting affected verification.

The application baseline includes Library, Write, Prepare and Play; portable session and Writing recovery; the local Sharing gateway, pairing and collections; and card disclosure, enemy imports, and independent stats reveal. G3, P, PUX, FC, CD, PD and EN records retain their original scope and acceptance status in the [decision record](history/README.md).

## Documentation cleanup — developer checks

Shortened the three main entry points, updated the user guide and linked older records to a pinned Git revision. A local Markdown link and anchor comparison found no new broken links. All pinned targets resolve in Git, and all three replaced historical records match their pinned versions. C9 and the two in-progress enemy path edits were checked verbatim. Markdown fence balance and `git diff --check` passed. This increment changes documentation only.

## Architecture by area

| Area | Ownership and constraints |
| --- | --- |
| Runtime and module boundaries | Kotlin/Spring modular monolith, Angular clients, PostgreSQL and Flyway. Public module APIs carry specific data across owners. Keep domain rules in their owner, use application services for coordination and isolate adapters. Retain Modulith and ArchUnit checks. |
| Capture and cards | Sources captures and parses Markdown. Writing owns the current saved card, its logical identity, associations, text, media, stats and recovery. No automatic external file writes. Preparation owns ordered membership, notes and relationships; Playthroughs owns runtime placements and notes. Live and historical reads have different consistency needs. |
| Play | One location per session item; active Scene transitions and removal reconcile committed membership and placement without rewriting note history. Preserve separate content, membership and arrangement revisions, transaction and save guards, and stable identities across archive remapping. [Accepted tabletop reconciliation](#play-tabletop--accepted-architecture-reconciliation--2026-10-24) |
| Sharing and LAN | Gateway owns listener, admission and asset transport. Campaigns stays independent of Gateway and Sharing. Bind an admitted operation to its original campaign/activation; close and drain before changing campaigns. Sharing owns players, independent instances, collection state, disclosure and retry evidence. A public image identifier is never an authorization grant. [Gateway decision](#sharing-gateway--accepted-architecture-refinement--2026-10-26) · [Sharing reconciliation](#player-sharing--accepted-architecture-reconciliation--2026-10-26) |
| Card layout | Sources owns canonical layout and font metrics; the shared PlayingCard owns rendering, accessible controls and viewer-local state. Keep capacity and typography stable. Player layout inputs must be derived from the server-permitted projection. Keep content snapshots independent of render requests, with separate disclosure and Details image roles. [Card communication architecture](#card-communication-and-disclosure--accepted-architecture--2026-11-17) |
| Archives | Session Archives coordinates portable snapshots; module owners validate their data and remap references. Preserve supported historical payloads, complete image validation and atomic import. Writing recovery and Sharing are independent. |
| Capability contracts | Read the owning package contract for explicitly covered behavior. Use stable IDs and assertion-level evidence. The Save Draft pilot and card-front evaluations document gaps. [Writing pilot](sbce-p1-evaluation.md) · [Card-front trace](card-front-contract-evaluation.md) |

## Permanent player deletion — accepted architecture — 2026-12-15

- Sharing owns the DM-only `DELETE /api/campaigns/{campaign}/sharing/players/{player}` endpoint. SharingController delegates to SharingService, which validates campaign membership and coordinates one transaction under the existing campaign lock. SharingStore and JdbcSharingStore own database cleanup. The player gateway continues to validate credentials through Sharing.
- Select active and recoverable cards by campaign and current recipient. Delete their events, instances and unreferenced frozen content and artwork, personal piles, devices, invitations and the player. Preserve transferred instances and their history. Retain consumed distribution operation IDs through a migration so a delayed retry cannot recreate a deleted instance, including one originally sent to Group.
- Explicit transactional cleanup keeps ownership and retry rules visible. Soft deletion would retain data intended for permanent removal. Broad database cascades would complicate protection of retry records and shared references.
- Share uses the generated Angular client and existing roster menu and dialog conventions. Prevent duplicate submissions, switch to Group when deleting the selected player and refresh affected views. Keep deletion errors distinct from refresh errors after success.

### PD1 — approved increment — 2026-12-15

Deliver permanent player deletion end to end. Add the Sharing endpoint, transactional cleanup and distribution retry migration. Regenerate the Angular client, add confirmation and refresh behavior to Share, and update the user guide. Cover active and inactive players, credentials, cards and recovery, preserved transfers and campaign isolation, rollback, concurrent updates and retries in backend tests. Check cancellation, confirmation and reload in Chromium. Run affected backend tests, frontend tests, production builds and sharing journeys. Completion requires the accepted deletion criteria and passing developer checks with existing sharing behavior preserved.

### PD1 implementation and developer evidence — 2026-12-15

Implemented the DM deletion endpoint and Share confirmation under the existing campaign lock. V32 permits a null card reference on consumed distributions, retaining the original operation and request parameters to reject retries after deletion. The roster response immediately updates the selected collection, and the workspace ignores older pending roster reads. Updated the user guide.

Developer checks passed on the working tree with its existing changes. All 65 Sharing and Gateway backend tests passed, including PD1 rollback, concurrent activation, claimed Group delivery retry, transferred cards and access checks. Built the backend jar, regenerated the Angular client from live Spring and checked version agreement. All 149 frontend tests and 15 Chromium sharing journeys passed, including cancellation, deletion, Group selection and reload. Both production builds passed with DM size and CommonJS warnings. Formal verification remains separate.

## Card communication and disclosure — accepted architecture — 2026-11-17

**Status: ACCEPTED by the owner in conversation, including the DDD/hexagonal review refinements.** Requirements are in the product specification's card communication and disclosure section. Planning is the current phase; this record grants no implementation permission.

### Ownership and dependencies

- Writing owns optional typed, revisioned stats and one additional image, with existing save, conflict, durability and unsaved-work guarantees. Stats contain fixed optional fields and ordered authored sections, not arbitrary HTML, calculated mechanics or a configurable template engine.
- Preparation freezes the exact approved content, including stats and additional-image references, independently of captured Markdown metadata. Explicit replacement remains atomic. Prepared reading does not depend on live Drafts.
- Sharing owns distributed instances and their permanent back-reveal state. Reveal is an idempotent domain transition that preserves frozen content, identity, recipient and placement. Shared reading does not depend on live Preparation records.
- Separate frozen content snapshots from Sources' layout request model. Each owning module exposes its own public content boundary and translates explicitly; do not use CardLayoutInput as persisted business content or introduce a universal cross-module card aggregate. Avoid wholesale DTO duplication unrelated to this distinction.
- Sources retains the isolated pure card-layout calculator for this feature. It consumes presentation data, without knowledge of Draft revisions, player permissions or image storage. Its established location avoids an unproven module extraction; do not extend the campaign Markdown stats schema. Platform retains generic image/font processing.
- Application services coordinate authorization, loading and transactions through existing ports; domain operations enforce relevant invariants; adapters implement persistence and transport. Keep dependency direction inward and use named module APIs.

### Presentation and disclosure

- A new canonical layout profile retains 243:420 geometry and fixed typography. Distinguish deliberate back overflow, which yields complete fitting groups/lines and an explicit continuation indicator, from font/measurement/rendering failure. Back length must not invalidate otherwise fitting front content. Strict front fit and explicit failure feedback remain.
- Shared PlayingCard owns temporary orientation/visibility and one Details surface. Fronts show title/quote only; backs retain title/type and follow approved compact-content priorities. Details shows complete permitted content and the additional image at its preserved aspect ratio; DM full-source reading stays separate.
- Sharing retains full frozen content privately and produces one consistent permitted-content projection for every player read and command response, including collections, claim/remove/organization responses and calculated layouts. Hidden back text/stats must not cross the player boundary. Front artwork and the optional additional Details image remain available independently of back reveal.
- Distribution review fingerprints cover complete frozen content, stats, both images and relevant permissions/command parameters through the existing review/retry mechanisms. Preserve the separate meaning of historical Markdown hashes rather than redefining them as whole-card hashes.

### Persistence and alternatives

- Reuse immutable image processing/storage with separate front/additional-image references. Extend snapshot validation, pruning, approval and archive paths consistently; evolve strict archive formats explicitly and preserve historical Markdown bytes/hashes. Markdown export must disclose omission of Writer-only content.
- Use additive schema changes. Existing Sharing card records may be discarded in a separately scoped implementation cleanup; Drafts, prepared sessions, players, pairings and campaign files are outside that cleanup. No design-time data deletion is authorized.
- Rejected for this feature: browser-only canonical fit, arbitrary JSON/HTML stats authoring, a generic attachment framework, a new card module without demonstrated need, and live cross-module lookups replacing frozen snapshots.
- The originally unavailable reference is now supplied as `docs/statblock_cards.html`. CD5 below resolves detailed representation and layout with the owner-approved DDD/hexagonal refinements.

## Enemy library and independent statistics visibility — approved architecture — 2026-12-14

Scope and acceptance criteria [EN-01 through EN-12](product-specification.md#enemy-library-and-independent-statistics-visibility--approved-2026-12-14). These decisions supersede CD5's coupling of stats disclosure to back disclosure.

### Writing

- **EN-A1** Writing owns the shared read-only catalogue as authoring material. Keep it outside campaign capture, source associations, player APIs and player assets. No separate business module or catalogue database.
- **EN-A2** Gradle packages enemy Markdown from `../Enemies` as backend resources, excluding the index and scans. A Writing adapter uses existing CommonMark and table support to construct an immutable catalogue once. This avoids runtime repository paths and a separate generation pipeline. Updates require rebuilding. Validate the whole catalogue in tests. Report catalogue failures without disabling ordinary Writing.
- **EN-A3** Each definition has a deterministic unique identifier derived from group and heading, a name and valid `DraftStats`. Preserve authored mechanics and section order. Use complete named plain text when dedicated spellcasting fields would lose instructions. Reject ambiguous mechanical content. Copies retain no catalogue link.
- **EN-A4** Extend existing draft creation with optional enemy selection. Resolve and validate an NPC selection before storing the populated initial draft in one transaction. Retain campaign and draft limits. A failed operation leaves no blank draft.
- **EN-A5** For an existing NPC, retrieve the selected stats and apply one local stats-only edit after any required confirmation. Guard against stale responses and newer edits. Keep ordinary revisioned save and conflict handling.
- **EN-A6** Both entry points use one name-only picker in Write. Filter names locally. The workspace owns the action. Use DM-only list and lookup operations and the generated Angular client.

### Sharing

- **EN-A7** Sharing owns three ordered per-instance states, front only, back revealed and stats revealed. Validate initial distribution against frozen content and include disclosure in retry identity. Later reveals advance one step, are idempotent on repetition and never regress. Require stats for the final state. DM controls show applicable choices and current state.
- **EN-A8** Map the domain state to existing `back_revealed` and a new `stats_revealed` flag defaulting to false. A Flyway constraint requires a revealed back for revealed stats. Retain disclosure on the same instance across lifecycle operations. No historical content conversion.
- **EN-A9** Centralize player filtering in Sharing before both serialization and layout. Withhold stats and any indication of their presence until explicitly revealed. Keep full disclosure information DM-only. Preserve existing Details image access.
- **EN-A10** Reuse existing draft stats, preparation snapshots, card rendering, recovery and campaign Markdown representations. Keep full frozen content independent of the disclosure state of each shared copy.

## Share and card usability — accepted architecture, 2026-12-15

Scope follows SHR-01–12 and UX-01–04 in the product specification. Increment planning remains open.

- ShareWorkspace coordinates campaign/session, collection, refresh and commands. Extract player management with pairing, LAN settings, prepared browsing and distribution review into focused Angular components with local interaction state. Keep signals, generated clients, existing disclosure and confirmation checks. DM distribution remains independent of LAN availability.
- Sharing derives a DM-only overview of active copies grouped by current recipient, plus per-item counts by exact frozen origin and revision. Use an aggregate query over existing data and a lightweight batch of current identities via Preparation's public API. Avoid persisted counters, loading every collection or fetching images. Earlier revisions still contribute to collection totals. Refresh with existing two-second polling and after successful mutations. Keep provenance out of player responses.
- Filter prepared cards locally. Share collection filters and SharedCardTray across DM and player clients using each viewer's authorized projection. Separate visible matches and filtered cycling from full membership, stored order and identity-based move commands to preserve hidden cards.
- Sharing physically deletes a selected device scoped to campaign and player. Separate creation from update-only last-seen writes so concurrent activity cannot recreate credentials. Historical revoked records remain inaccessible and hidden. Retain transaction and authorization boundaries.
- Remove restoration and recovery listing across UI, generated clients, API and application services. Discarded and withdrawn states remain terminal. Retain history and operation identity for safe retries. Fresh distribution creates a separate instance.
- Use an opt-in Angular action-menu directive and application-scoped coordinator for outside dismissal, focus and exclusivity. Preserve compliant native/Material controls and ordinary disclosures.
- PlayingCard owns compact accessible controls with a fixed top-right Flip anchor. Validate placement against dense canonical layouts and touch targets, allowing edge placement if needed. Preserve renderer geometry, typography and viewer state. Extend the presentation contract and tests with the relevant increment.

No new frameworks, synchronization infrastructure or tables are anticipated. Existing DM and player API boundaries remain in force.

## Combined card lifecycle and Share — accepted architecture, 2026-12-15

The owner approved A1–A16 with eight refinements. This section governs the combined Card lifecycle, Markdown synchronization and Share requirements and the preceding Share and card usability requirements. It replaces conflicting earlier decisions on approval, session freezing, revision-specific distribution tracking, immutable shared content, Preparation-only content access and schema scope. Retain the preceding Share architecture for unaffected behaviour. Implementation increments require separate approval.

### Ownership and dependencies

- **A1–A3, refinements 1–3 and 7.** Writing is the Cards bounded context. Keep the physical package, existing working record IDs, logical campaign card IDs and optimistic save revisions. Present cards/documents without status management, approval or routine technical revisions. Preserve compatible Markdown metadata, manual export, retained history and recovery. No second Library owner or wholesale rename.
- Sources owns external capture, parsing and encoding. Writing owns the current card, artwork, statistics, source association and imports. Preparation owns ordered membership, notes and Scene relationships. Playthroughs owns runtime placements and notes. Sharing owns independent instances, content, disclosure and ownership. Session Archives coordinates portable snapshots.
- Keep independent business representations for captured document, current card, session member and distributed copy. Use focused immutable public module data. Move deterministic comparison, membership and disclosure rules into their owning domains. In affected models remove dependencies on serialization or API-specific types, including statistics. Keep orchestration in application services, persistence and HTTP in adapters. Retain Modulith and ArchUnit checks. Avoid generic repositories, a common domain model and new framework layers.

### Markdown synchronization and saving

- **A4–A5.** Refresh captures files and updates discovery without overwriting existing cards. Writing compares the current external and application values with two independently acknowledged, versioned fingerprints of Markdown-managed content. Normalize equivalent representations, preserve meaningful body formatting, removals, additional metadata and original evidence. Exclude application-only media and stats. Identity conflicts, missing files and new documents are discovery concerns. Equal content and recognized exports need no update. Keep my card acknowledges both current values independently.
- Writing owns safe review, document-level conflict decisions and bulk results. Revalidate campaign, association, capture, working identity, revision and review state at mutation time. Commit each selected card and its baseline atomically, preserving IDs, images, stats and unrelated edits. Report individual failures. Preserve save-draft rules for incomplete content, concurrency, retries and pending local work. No filesystem watcher, external writes or automatic merge.

### Live sessions and consequential changes

- **A6–A9, refinements 2, 4 and 6.** A live session member stores stable session item identity and logical card reference, position and notes. Preparation resolves current cards in batches through Writing's public API. Play consumes the composed session. Preserve session item IDs across content changes. Avoid autosave fan-out, ordinary approval, retained revisions and media copying on Add. Resolve current links for live reading and preserve historical evidence independently.
- Keep content revisions separate from membership/notes and Play arrangement revisions. Refresh affected views after mutations and on navigation/focus. Use lightweight checks for active workspaces that must see concurrent changes, sharing existing polling where appropriate. Preserve selection, readers, notes and arrangement. Avoid duplicate timers and messaging infrastructure.
- Derive readiness from current content. Incomplete saves remain readable with issues and fallback in live sessions. Keep new membership and distribution eligibility checks separate. Never substitute stale prepared content for an incomplete live card.
- Limit cross-module coordination to deletion and destructive type changes, including imports. Preview dependencies and active Scene effects, revalidate and commit confirmed changes in a campaign transaction. Writing and Preparation mutate their own data. Reuse PlayWorkspace reconciliation for runtime placement. Keep dependencies acyclic with a narrow coordinator above the owners where required. No general lifecycle service or direct mutation bypass.

### Independent distribution

- **A10–A12, refinements 5 and 6.** Preparation establishes membership for new distribution. Sharing reads current shareable content directly through Writing's public API and owns permitted projections. Existing copies can update independently of original session membership. Missing or ambiguous origins leave copies independently usable without unsafe updates.
- The DM overview aggregates all active copies of the campaign card across sessions by current recipient, including outdated counts. Compare meaningful shareable fields and both image identities using Sharing-owned comparison rules. Exclude document-only edits, revision churn and session data. Preserve historical retry fingerprints. Avoid reading image binaries or every collection during polling.
- Review one, selected or all eligible copies with exact permitted previews. Atomically recheck the selected set, source content, recipients, lifecycle and disclosure. Material changes require renewed review. Replace the content snapshot in place, preserving instance ID, ownership, mode, placement, history and permissions. Keep updates retry-safe. Prefer existing identity and state checks to another revision counter unless needed to detect conflicting changes. Terminal copies remain excluded.
- Preserve the server-side player projection on every read, layout and mutation. Newly introduced or reintroduced stats require explicit reveal. Hidden stats leave no player-visible evidence. Keep Details image access independent. Use content-aware artwork keys for DM and player views. Keep initial distribution separate from explicit updates.

### Presentation, migration and compatibility

- **A13 and A16, refinement 6.** Retain the preceding Share component boundaries, device deletion, terminal removal, filters, menu directive and PlayingCard controls. Add focused Markdown review and selection to Library and a separate shared-copy update dialog. Reuse preview and filter controls where behaviour agrees. Use existing Angular signals, generated clients, HTTP, Kotlin/Spring, PostgreSQL and Flyway. No global state framework or per-control service layer.
- **A14–A15, refinement 8.** Use additive migrations for synchronization baselines, membership and distribution identity/content evidence as needed. Derive legacy baselines only from trustworthy evidence. Otherwise require review. Convert unambiguous whole-card associations to live membership while retaining original evidence and preserving placement. Keep unmatched, ambiguous, section and independent archive content readable and identify unresolved links. Never guess by title or filename. Preserve independent shared content and permissions.
- Materialize self-contained current content at session export, including images, quotes, stats and link evidence. Preserve compatible historical readers, Writing recovery, Play history and retained exports. Imported content stays readable until safely associated. Retire obsolete production paths as their replacements land. Keep compatibility readers separate from ordinary live workflows.
- Align the affected Writing, Preparation, Sharing, Session Archives and PlayingCard contracts and assertion coverage during their authorized increments. In particular PCP-R1.1–R1.2 previously assumed frozen live quotes and SCP-R1–R4 require explicit update and retry semantics. Existing unrelated guarantees continue.

## Combined card lifecycle and Share — approved roadmap, 2026-12-15

| Stage | Increment | Completion |
|---|---|---|
| Markdown | C1 | Persist synchronization evidence, distinguish external, local and conflicting changes and expose comparison state. |
| | C2 | Review differences and update one existing card or keep it, protecting local fields and rejecting stale reviews. |
| | C3 | Unify refresh, summarize changes, filter issues and confirm safe bulk imports with individual results. |
| Live sessions | C4 | Resolve current content in batches through stable member identities with independent revisions and retained legacy support. |
| | C5 | Refresh Prepare and Play in place, including incomplete content fallback and arrangement preservation. |
| | C6 | Confirm deletion and destructive type changes across affected sessions. Protect references before enabling ordinary live use. |
| Compatibility | C7 | Migrate unambiguous membership, retain unmatched content and prove self-contained archives and recovery. |
| | C8 | Retire obsolete approval, replacement, copying and status workflows while preserving historical readers. |
| Distribution | C9 | Count active copies across sessions, show recipients and detect meaningful outdated content. |
| | C10 | Review and update copies in place under existing permissions with stale-state protection and image refresh. |
| Share UX | C11 | Move administration into dialogs, delete devices safely and retire shared restoration. |
| | C12 | Expand workspace and deliver search, filters, counts and distribution controls for applicable viewers. |
| General UX | C13 | Dismiss action menus consistently with pointer, touch and keyboard while preserving disclosures. |
| | C14 | Fix Flip position and compact controls across full cards while preserving layout and accessibility. |

### C1–C8 delivery summary

| Increment | Durable implementation detail |
| --- | --- |
| C1–C3 | Writing compares two independently acknowledged versioned fingerprints. Refresh captures and classifies. Individual and bulk review recheck current capture, card, association and revision. Each successful import preserves application-only content and commits its own baseline. |
| C4–C5 | Prepare and Play resolve current saved cards while preserving stable member IDs, notes, relationships and arrangement. Readiness is projected separately from content. |
| C6 | Confirm deletion and consequential type changes against fresh dependencies. Use campaign transactions and owner-specific mutations. Keep independent sharing, external Markdown and historical records. |
| C7 | Preserve independent historical items and allow reviewed linking. Keep supported archive formats and make current snapshots self-contained. Corrective work restored compact pile alignment. |
| C8 | Retire ordinary approval/replacement and passive status controls. Keep compatible metadata and historical readers. V36 permits reference-only membership alongside predecessor source and authored items. |

### C9 — current Sharing handoff and active copy status

C8 was accepted. C9 delivers SHARE-01–02 and the revised SHR-07. Preparation checks session membership and identifies live Library references and retained compatibility sources. Writing supplies saved shareable fields and image identities in batches. Sharing uses a common content projection for the picker and review, checks readiness and reviewed content for new delivery, and preserves completed retry behavior.

Sharing reads active copies across sessions by campaign and logical card identity. The DM can inspect totals and outdated quantities by current recipient, plus each copy's status. Compare title, type, summary, quote, tags, back text, stats and both image roles. Ignore revisions and document-only changes. Read existing provenance and review evidence without loading image bytes or rendering Markdown for counts. Keep trustworthy associations when comparison evidence is insufficient and show status as unknown. Leave unproven associations unlinked. Use the existing database model. C10 owns updating copies. Broader Prepare and Play reads are separate.

Start with one Chromium journey through a Library card in two sessions, Group and personal distributions, document-only and shareable edits, frozen copies, transfer or claim and removal. Focused checks cover all comparison fields and image roles, legacy and isolated identities, restart, exact preview, readiness and missing membership, stale confirmation, duplicate-safe retry and disclosure. On a stable candidate run backend and architecture tests, generated-client compilation, frontend unit tests, both builds and selected Sharing, live Library, archive and recovery Chromium regressions. Reuse unchanged isolated infrastructure and artifacts. Review summaries before diagnosing full logs. Assess the stable candidate formally under the owner's separate authorization. Track the existing Write viewport failure independently and revisit it if C9 affects that behavior.

### C9 — implementation and developer checks, 2026-12-16

The DM picker now uses Sharing's session projection. Preparation checks membership and existing readiness for new distributions. Writing projects only saved shareable fields and stored image derivative hashes for picker reads. Sharing compares them with frozen content and existing review evidence, then groups active copies by their current recipients. The count path reads no image bytes and renders no Markdown. The provenance JSON records explicit live membership identity on new copies. Predecessor authored copies can match through corroborating saved Draft identity. When image comparison evidence is missing, a matched copy remains in the total with unknown status. Existing review fingerprints, retry behavior, player disclosure and database schema are preserved.

The focused C9 Chromium journey passed against the final candidate. All 203 backend tests in 41 suites, 158 frontend tests in 19 files, both production builds, version agreement and whitespace checks passed. The live OpenAPI matched the generated-client input. All 33 selected developer Chromium journeys passed, including live content, disclosure, retry, lifecycle and claim, artwork, Sharing gestures, onboarding, archive and recovery. The DM build retained budget and CommonJS warnings. The known Write viewport failure is tracked in formal verification.

### C10 — approved increment

Extend C9's active-copy status with a separate DM dialog for reviewing one, selected or all eligible outdated copies. Also open review from existing shared copies so it remains accessible after the original session membership is removed. Cancel without changing copies. Resolve saved content through Writing's public API and reuse Sharing's comparison and player projection. Keep back disclosure and permit already disclosed stats to stay visible while stats remain present. When stats are introduced or reintroduced, withhold them until the DM explicitly reveals them. Keep Details independently available.

Bind confirmation to the selected instances, saved shareable content and image identities, provenance, recipient, lifecycle and disclosure. Confirm all selections in the campaign transaction and require fresh review after material changes. Replace snapshots while preserving identity, recipient, mode, placement and lifecycle history. Record completion for safe retries and refresh front and Details independently by visible content identity. The owner approved excluding any discarded or withdrawn instance from copy counts and updates permanently, including instances restored through the existing recovery path. Retirement of restoration remains in C11.

Extend the Sharing contract and verify the review flow in Chromium. Exercise selective and bulk updates, cancel, stale review, retry, placement, image identity, disclosure and legacy eligibility in the applicable automated checks. Keep the known Write viewport result separate. Record developer and formal evidence separately and stop for owner acceptance.

### C10 — implementation and developer checks, 2026-12-16

Sharing now reviews permitted content by recipient and updates each selected instance's snapshot reference in one campaign transaction. Confirmation checks the reviewed source, copy snapshots, lifecycle events, recipients and permissions before writing. V37 persists update receipts and snapshot comparison evidence and backfills separate image identities. The DM can start review from copy status or an existing shared card in a collection. The tablet refreshes front artwork and Details independently using keys derived from the displayed images.

The focused C10 backend test and Chromium journey passed. The full backend run passed 200 of 204 tests across 41 suites, including the architecture and C10 checks. The four failures were in enemy-catalogue coverage. Resource packaging still reads `docs/Enemies` while the staged move places the files under `Enemies`. A rolled-back PostgreSQL probe verified V37's image key backfill against pre-existing image rows and an image-free copy.

All 158 frontend tests in 19 files, both production builds, version agreement and whitespace checks passed. The DM build retained existing bundle and CommonJS warnings. The final live OpenAPI matched the generated-client input. The first Chromium regression run passed 24 of 25 journeys. Preparation reload in Play timed out when its card menu detached and passed on an isolated rerun against the same candidate.

### Enemy catalogue packaging follow-up — developer checks

Gradle now packages catalogue Markdown from the top-level `Enemies` directory. All six focused tests and all 204 backend tests passed. The boot JAR contained exactly the 52 expected catalogue Markdown files.

### C11 — approved increment

Implement SHR-01–03 and SHR-11–12 within the C11 boundary. Use separate Players and LAN settings dialogs with one-action launchers and compact LAN status. Keep the existing browsing state and DM distribution, including when the LAN listener is disabled. Preserve player administration and pairing.

Delete one campaign/player-scoped device after identity-specific confirmation. Keep historical revoked devices hidden and separate pairing inserts from update-only last-seen writes. Retire shared-card restoration and its listing across clients, routes and services. Confirm DM removal or withdrawal and personal Inventory removal with the card, destination and irreversible consequence. Retain lifecycle history and consumed operation IDs. A new distribution creates a separate copy.

The owner confirmed that already-restored cards stay visible in their existing collections and remain excluded from C9 counts and C10 updates. Keep the broader workspace layout, search, collection filters, destination counts and distribution controls in C12. C13–C14 and Writing, session and backup recovery are outside C11.

### C11 — implementation and developer checks, 2026-12-16

The owner accepted C11 after [formal verification](verification.md#c11-share-administration-and-terminal-removal--formal-assessment--2026-12-16).

Share now keeps a compact LAN status and both administration launchers above the card workspace. The Players and LAN settings dialogs leave the current browsing state in place. Device deletion uses a campaign/player/device-scoped delete, with an update-only last-seen write and a separate pairing insert. Shared-card recovery and restoration were removed from both interfaces, OpenAPI and generated Angular clients, and Sharing's application service. Retained lifecycle and operation records preserve terminal state and safe retries.

All 89 tests in 10 focused backend suites passed, including credential deletion during a read and a claim, replay of stale device activity, legacy revoked records, and C9 and C10 regressions. All 158 frontend unit tests passed, both production builds succeeded, and version agreement and whitespace checks passed. The DM build retained existing budget and CommonJS warnings. The generated client was rebuilt from live OpenAPI.

Chromium passed the focused C9, C10, onboarding, device, player deletion, and terminal removal journeys after correcting native button focus and removing a redundant collection reload from the withdrawal test. The tests cover retained scroll, filter and collection, LAN-disabled distribution, cancellation, credential loss, exact-copy withdrawal, preservation of a separate copy, and retired routes.

### C12 — approved increment

Widen Share browsing while retaining card sizes, campaign and session selection, compact LAN status and both administration dialogs. Keep prepared title and type filters in the prepared browser and collection filters in the shared tray. Reset prepared filters on session change and collection filters on collection identity change. Match against the viewer's existing projection. Keep full membership and identity anchors for organization, with temporary cover browsing while filtered.

Sharing supplies DM-only destination totals through a campaign-scoped aggregate over active instances and the existing poll. Include legacy restored instances in the new totals. Preserve their exclusion from C9 logical-card counts and C10 updates. Refresh after mutations and retain current recipient eligibility and New indicators.

Keep distribution review in its own dialog. Require a direct mode choice, default every new review to Front only, and separate Group from its pile selection. Keep the existing confirmation, preview, Details, stale-source and retry semantics. C13–C14 and Writing, session and backup recovery stay outside C12.

Verify with focused Chromium coverage for the DM and player interfaces and regressions for Sharing, Gateway and C9–C11. Record developer checks before formal verification of the same candidate.

### C12 — implementation and developer checks, 2026-12-16

The Share workspace now uses the available width. Prepared browsing and distribution review have focused Angular components, and both collection interfaces use the filter controls in SharedCardTray. Presentation filters keep full membership for move anchors, arrivals and stored covers. The DM-only Sharing overview aggregates current destination totals using the existing active-card index. No schema migration was needed. C9 and C10 continue to use logical origin and terminal history.

All 204 backend tests in 41 suites passed, including the legacy restored fixture, Gateway, Sharing, and architecture checks. The Angular client was regenerated from live OpenAPI. All 158 frontend unit tests passed, both production builds succeeded, and version and whitespace checks passed. The DM build retained existing budget and CommonJS warnings.

Nineteen Chromium regression journeys passed. The expanded C12 journey initially matched the cards' layout status as well as the prepared count. After narrowing that assertion, the C12 journey passed on the candidate used for formal verification. It covered width and card dimensions, combined filters and independent resets, filter persistence through Share and administration, a move anchored to a visible card with hidden neighbors, drop and selected-recipient defaults, stale-source review, and player projection boundaries. The lifecycle regression checked destination totals after a paired device claimed and removed a card.

### C13 — approved increment

Apply UX-01 to the Write toolbar, Prepare workspace and View menus, Play tabletop and pile-tray card actions, Share Players row actions, and the shared pile actions in DM Group and player My Cards. Use an opt-in Angular directive and one coordinator per running Angular application. Keep Material menu behavior and remove intercepting backdrops at the participating triggers. Keep the native Play tray popovers and their existing action focus behavior.

Close Share action menus before launching their child dialogs. Return focus to the row or pile menu trigger when the child dialog closes, using the existing fallback if the trigger is gone. Preserve C12 filters and browsing, distribution, lifecycle, permission checks, and Sharing gestures. Dialogs, content disclosures, readers, persistent panels, and C14 card controls stay outside the increment.

Verify pointer, touch, keyboard, Escape focus restoration, exclusivity and first-interaction behavior with focused Chromium checks. Regress affected workspaces and C12 on the same candidate and record the formal assessment separately.

### C13 — implementation and developer checks, 2026-12-16

The shared coordinator tracks the open menu within each Angular app. The opt-in directives connect the existing Material menus, the native Play tray popovers, and the Share action disclosures. Outside pointer and click events continue to their intended targets. Share actions close before running existing commands, allowing the existing dialog focus handling to return to the menu trigger and fall back when a player row is removed.

All 158 frontend unit tests and 92 targeted backend tests in 11 suites passed. Version and whitespace checks passed. Both production builds passed, with existing DM budget and CommonJS warnings. The isolated backend's live OpenAPI matched the existing generated-client input byte for byte.

Of 57 developer Chromium journeys, 55 passed in the broad run. The player-deletion cancellation journey initially asserted focus on the closed menu item. It passed on rerun after the test was updated to check trigger focus and reopen the menu before confirming deletion. The Write baseline reproduced the known Markdown-body viewport failure at `frontend/e2e/writing.spec.ts:23`. Focused checks covered pointer, touch, keyboard, Escape in a dialog, trigger and selection closure, menu handoff, first-click navigation, first-tap filters, and a first drag with a menu open. The C12 filter and destination-total journey, other Sharing journeys, Prepare, Play, and the remaining Write journeys passed.

### C14 — approved increment

Place the built-in PlayingCard controls in a stationary row above the canonical face. Keep Flip at the right edge, use 44 × 44 CSS-pixel targets with compact icons, and animate the face below. Keep the projected Play menu at the left of the row and place projected Sharing reveal and copy-review actions below the face. Preserve the renderer, fit, document action, viewer-local state, disclosure, C12 browsing, C13 menus, and Sharing gestures and commands.

Verify the same candidate in Chromium for stationary Flip and repeated pointer, keyboard and touch use, accessible names and tooltips, fitting and dense canonical layouts, conditional Details, disclosure and gesture isolation. Run relevant geometry, renderer, workspace and Sharing regressions and report formal evidence separately.

### C14 — implementation and developer checks, 2026-12-16

PlayingCard now keeps Flip, text visibility and conditional Details in the top-edge row while only the canonical face animates. The controls retain their action names, keyboard focus, hover and focus tooltips, and isolated pointer and touch events. Play keeps its projected menu and reserves the same control-row space in empty and filled piles. Share keeps projected actions below the face. The renderer and layout engine were unchanged.

All 158 frontend unit tests passed, including 12 focused PlayingCard and renderer tests. All 83 targeted backend tests in 12 suites and four Chromium renderer fixture tests passed. Version and whitespace checks passed. Both production builds passed with the existing DM budget and CommonJS warnings. The isolated backend's live OpenAPI matched the generated-client input byte for byte.

The four focused Chromium journeys passed for fixed coordinates, repeated activation, keyboard and tooltips, narrow geometry, and the bundled Archmage. Read-only copies of the Lantern Eel Tavern and Tideheart Compass passed physical-face and control-clearance checks with dark and light test backgrounds. The wider developer run passed 42 of 47 journeys. Follow-up checks corrected SVG locators and waited for the DM card to render before switching to the tablet page. Empty Play piles now reserve the control-row height, and the drag tests bring the actual drop zone into view before releasing. All six follow-up Sharing and Play journeys passed after those changes. The flip journey uses the current saved card in live Prepare and Play and still checks detached recovery separately.

## Earlier references

- <a id="g31--accepted-bounded-increment-roster-and-tablet-onboarding"></a> [G3.1 — accepted bounded increment: roster and tablet onboarding](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#g31--accepted-bounded-increment-roster-and-tablet-onboarding)
- <a id="implementation-plan-reading-map"></a> [Implementation plan reading map](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#implementation-plan-reading-map)
- <a id="increment-3--accepted-typed-card-architecture"></a> [increment 3  accepted typed card architecture](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#increment-3--accepted-typed-card-architecture)
- <a id="increment-3--proposed-bounded-implementation-increments"></a> [increment 3  proposed bounded implementation increments](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#increment-3--proposed-bounded-implementation-increments)
- <a id="p3--scene-and-ordered-focus-state-including-archives--developer-evidence--2026-10-22"></a> [p3  scene and ordered focus state including archives  developer evidence  2026 10 22](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p3--scene-and-ordered-focus-state-including-archives--developer-evidence--2026-10-22)
- <a id="p5--bounded-implementation-plan--2026-10-24"></a> [p5  bounded implementation plan  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p5--bounded-implementation-plan--2026-10-24)
- <a id="p5--implementation-and-developer-handover--2026-10-24"></a> [p5  implementation and developer handover  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p5--implementation-and-developer-handover--2026-10-24)
- <a id="p6--bounded-implementation-plan--2026-10-24"></a> [p6  bounded implementation plan  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p6--bounded-implementation-plan--2026-10-24)
- <a id="p6--implementation-and-developer-handover--2026-10-24"></a> [p6  implementation and developer handover  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p6--implementation-and-developer-handover--2026-10-24)
- <a id="p8--accepted-bounded-implementation-plan--2026-10-24"></a> [P8 — accepted bounded implementation plan — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#p8--accepted-bounded-implementation-plan--2026-10-24)
- <a id="play-tabletop--accepted-architecture-reconciliation--2026-10-24"></a> [Play tabletop — accepted architecture reconciliation — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#play-tabletop--accepted-architecture-reconciliation--2026-10-24)
- <a id="play-tabletop--proposed-implementation-sequence--2026-10-24"></a> [play tabletop  proposed implementation sequence  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#play-tabletop--proposed-implementation-sequence--2026-10-24)
- <a id="player-sharing--accepted-architecture-reconciliation--2026-10-26"></a> [Player sharing — accepted architecture reconciliation — 2026-10-26](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#player-sharing--accepted-architecture-reconciliation--2026-10-26)
- <a id="sharing-gateway--accepted-architecture-refinement--2026-10-26"></a> [Sharing gateway — accepted architecture refinement — 2026-10-26](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#sharing-gateway--accepted-architecture-refinement--2026-10-26)
- <a id="t2--implementation-and-developer-handover--2026-10-24"></a> [t2  implementation and developer handover  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#t2--implementation-and-developer-handover--2026-10-24)
- <a id="unified-library--write--prepare--play--accepted-architecture-reconciliation--2026-10-23"></a> [Unified Library / Write / Prepare / Play — accepted architecture reconciliation — 2026-10-23](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#unified-library--write--prepare--play--accepted-architecture-reconciliation--2026-10-23)
- <a id="uw6--accepted-integration-and-final-handover"></a> [uw6  accepted integration and final handover](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/implementation-plan.md#uw6--accepted-integration-and-final-handover)
