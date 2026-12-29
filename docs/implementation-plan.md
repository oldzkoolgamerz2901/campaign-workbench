# Implementation plan

For approved behavior, start at the [product specification](product-specification.md). This page records accepted architecture, current scope and developer checks. Formal results are in [verification](verification.md). Execution approval is scoped to the current conversation.

## Dynamic Play workspace — accepted architecture — 2026-12-29

**Status: ACCEPTED.** Implements the intent of PLAY-01–10 in the [product specification](product-specification.md#dynamic-play-workspace--approved-requirements--2026-12-29); supersedes the fixed two-pile and permanently allocated Play support-panel representation. This is an architectural decision, not an implementation approval.

- **Ownership and representation.** Playthroughs retains the session-owned workspace aggregate and revision. Replace the two fixed runtime piles with an ordered list of piles identified by stable IDs; names and positions are presentation/ordering data, not identity. Each named pile owns an ordered list of prepared-item IDs and an optional cover referencing one member. Retain the single-location invariant and the dedicated active Scene transition. Preparation remains the authority for membership and Scene associations; Sharing and player collections retain independent ownership. No Play card instances or card duplication.
- **Commands and consistency.** Represent ordinary locations with a kind (Session Cards, Used or Pile) and the pile ID for a Pile destination. Keep the existing revision-checked workspace commands, transaction, authoritative reconciliation and failure/retry protections; add creation, deletion and pile ordering and generalize rename, movement, reorder, cover and Scene customization to identified piles. Deleting a populated pile is one confirmed atomic mutation returning its ordered members to the front of Session Cards. Reorder and cover selection remain independent; Scene stays reserved. Reject unknown/stale destinations and invalid references without partial changes.
- **Persistence and migration.** Retain the PostgreSQL workspace row and JSON state; separate pile tables and Sharing's collection persistence add unnecessary coupling. A one-time upgrade converts old fixed-pile rows to the new structure, returns both legacy piles' cards to Session Cards in pile/member order, and starts with no runtime piles. Preserve Active Scene, Used, session membership and notes/history; no database reset. Do not retain two active workspace representations.
- **Archives.** Session Archives remains the composition boundary and uses public Preparation and Playthroughs contracts. Declare the workspace format independently from the existing preparation-content version; validate each supported wire shape strictly, normalize legacy fixed-pile layouts into empty dynamic piles with their cards returned to Session Cards, and write the new shape only. Remap imported prepared-item references and covers; preserve pile identity within the restored workspace, order, names, contents and full session/notes content. Retain prior content-version validation and existing archive size safeguards. Reject malformed or inconsistent archive layouts before imports. Preserve all supported prior content formats, without preserving their old pile arrangements.
- **Play presentation.** Keep Active Scene fixed alongside a horizontally scrollable pile region on desktop, with Scene above the region on narrower screens. Keep the New pile action visible and bring newly created piles into view. Retain the existing physical cards, cover cycling, Show all, expanded cards, card menu/explicit Move to and local-only drag reorder. Use established Sharing-style pile management actions without reusing the Sharing domain or SharedCardTray. Reuse PlayingCard, the workspace state and existing Angular/CDK mechanisms. No dependency additions.
- **Drawer.** Move the existing Notes/Document panel into a non-modal overlay in Play only, with independent scrolling and Play-specific visibility state. Closed on entry; explicit Notes or document activation opens the appropriate mode. Keep existing panel content mounted to retain drafts/document and preserve focus, association, recovery, history and navigation guards. No notes persistence or Prepare presentation changes.

### PLAY-P1 — approved implementation increment

Implement PLAY-01–10 in Playthroughs, the workspace JSON migration, Session Archives and the Angular Play state, tabletop and mounted drawer. Regenerate the client from live OpenAPI. Preserve Prepare, Sharing, note storage and unique placement. Verify legacy data retention, strict import and remapping, revision conflicts, session isolation, pile and Scene commands, draft recovery and card interactions. Check zero, one, three and five piles at 1280×800, 1440×900 and narrow widths. Record formal evidence separately.

### PLAY-P1 focus and retry corrections — implementation and developer checks

The approved correction covers focus after cancelling creation or deleting a pile, successful create retry, and the history and tabletop gesture journeys affected by the drawer. Play workspace state reports acknowledged pile creation and deletion to the mounted tabletop. The tabletop restores focus after rendering and uses the returned pile ID to reveal and focus the created pile. The history journey opens the drawer after reload, and the gesture journey closes it before operating the covered Used cards button.

The new keyboard regression failed on the original candidate after Cancel. With the correction, all four focused Chromium journeys passed, including the five-pile layout matrix. All 168 frontend unit tests passed and the DM production build succeeded with size-budget and CommonJS warnings. Formal results are recorded in [verification](verification.md).

## Aquatic enemy catalogue addition — 2026-12-23

Scope: add Merfolk Skirmisher and Wavebender (printed p. 209), and Sahuagin Warrior, Priest and Baron (printed pp. 264–265) from the supplied Monster Manual PDF. Preserve complete mechanics using the existing family-folder Markdown format, deterministic identifiers and build-time packaging. Catalogue grows from 181 entries in 52 files to 186 in 54 files. No parser, API, schema or dependency changes are needed.

Update the enemy index, current EN-01 count requirements and backend/browser count assertions. Developer checks cover all packaged definitions, PDF-specific aquatic mechanics and DM API lookup/import; focused Chromium coverage checks both new families through the existing picker. Review transcriptions against rendered source pages. Formal evidence is recorded separately in verification.md.

Developer checks passed: all seven tests in EnemyCatalogueTest and WritingIntegrationTest, backend bootJar, both focused enemy-library Chromium journeys, source inventory (186 unique blocks in 54 files) and whitespace checks. The first API attempt could not start because Docker was stopped; after starting Docker Desktop the unchanged suites passed. Visual PDF comparison covered all five stat blocks, including saves, spell limits, reactions and conditional text. Checks used the installed JBR 25.0.5.1 and Node 26.12.0; the documented JBR baseline remains 25.0.3. No runtime configuration was changed.

## Current delivery

The approved card lifecycle roadmap is below. C1–C8 have delivery records. C9 passed formal verification and the owner accepted it. C10 passed formal verification and the owner accepted it. C11 passed formal verification and the owner accepted it. Review the [known Writing baseline](verification.md#known-limits-and-open-acceptance) when selecting affected verification.

The application baseline includes Library, Write, Prepare and Play; portable session and Writing recovery; the local Sharing gateway, pairing and collections; and card disclosure, enemy imports, and independent stats reveal. G3, P, PUX, FC, CD, PD and EN records retain their original scope and acceptance status in the [decision record](history/README.md).

Write simplification W1 is implemented and passed scoped formal assessment after authorized corrections. Owner acceptance remains open; see its evidence in `docs/verification.md`.

## Prepare UI clarity — approved architecture — 2026-12-17

The owner approved this architecture for PREP-UI-01–09. Keep existing component and persistence boundaries; this is a frontend refinement without a backend, API, database or dependency change.

- **Session editing:** Workspace's existing session chooser presents the current session's title/objective alongside creation. SessionState remains the owner of edits, autosave, conflict/failure recovery and guarded switching. Closing the chooser retains edits. Use current-session fields directly, keeping new-session form values separate. A new session-management component or independent edit/save model would add coordination without a demonstrated need.
- **Prepare presentation:** Workspace owns one transient `document | card | planning` mode in place of cardOpen/planning booleans. Default to Document on ordinary selection/session changes and choose Document for related-card inspection. Return to the inspected Scene restores planning and its scroll position. Derive mode availability from current displayed content; fall back to Document if live updates invalidate Card or Scene planning. Existing Play panel selection and runtime state remain separate.
- **Reader controls:** MarkdownView passes an opt-in menuControls input to the existing shared ReaderControls. Prepare Document mode opts in; other consumers keep their existing defaults. Reuse shared outline, expansion, section navigation, menu dismissal and focus behavior rather than adding another reader toolbar implementation.
- **Retained content:** live-content remains responsible for projecting independent, unresolved and incomplete states and candidate evidence. Workspace presents the saved-copy explanation and a clearly labelled Review Library link disclosure, including candidate and consequences. SessionState retains explicit confirmation, pinned revisions and guarded linking. Do not infer identity from titles or make provenance removal a data deletion.
- **Contents and layout:** SessionContents retains local filtering, preparation order, selection and list scrolling. Adopt compact search/type grouping locally rather than coupling it to LibraryFiltersControl's campaign query state and server-search semantics. Keep the existing responsive workspace and independently scrolling panels. Remove obsolete Prepare shortcuts and disclosure UI; trace shared consumers before deleting handlers/styles.
- **Prepare/Play boundary:** Scope Prepare's selector, reader-menu opt-in, Notes-button removal and metadata/back-disclosure removal to Prepare. The shared chooser hosts session editing; remove its old notes-panel editing location. Preserve Play-specific reachable menus, Notes/Document panel controls, read-only preparation references, tabletop and navigation behavior. Cleanup must not delete shared state solely because a Prepare entry point disappears.

## Prepare UI clarity — P1 approved implementation increment — 2026-12-17

Status: owner approved P1 and authorized implementation and formal verification in this conversation. Deliver PREP-UI-01–09 together because the selector, reader controls and cleanup overlap in the same workspace. Preserve unrelated work already present in the working tree. No commit, publication, campaign-content edits or infrastructure changes are included.

### Scope and expected files

1. **Chooser and navigation (PREP-UI-01, 06, 07):** update `frontend/src/app/preparation/workspace.html`, `.ts` and `.css` to relocate current-session editing, remove the approved Prepare controls and retain Add material, session-title access, View/notes tabs, campaign management and export. Preserve guarded selection, import/export, no-session entry and delayed Add destination safety. Remove duplicate session-details state only where no reachable consumer remains.
2. **Presentation (PREP-UI-02):** replace overlapping booleans with the single Prepare mode and update every selection, captured-link, scene-inspection, route-change and card-open-document transition in Workspace. Keep ScenePlanning as association editor and PlayingCard as renderer. Keep Document as the safe fallback during live type/metadata changes.
3. **Reader and disclosures (PREP-UI-03, 04):** add opt-in forwarding in `preparation/markdown-view.ts`; use existing `shared/reader/reader-controls.ts` without changing its defaults. Remove only Prepare's provenance and duplicate back-text display. Retain warnings, captured-link navigation, full permitted back reading through Card/Details and shared reader consumers.
4. **Saved-copy explanation (PREP-UI-05):** refine `preparation/live-content.ts` and Workspace presentation so independent content is explained consistently with and without a candidate. Preserve distinct unresolved/incomplete warnings. Keep linking through the existing SessionState command and explicit confirmation; change command copy only if necessary for consistent terminology.
5. **Contents and responsive layout (PREP-UI-06, 08):** update `preparation/session-contents.html`, `.ts` and `.css` for compact local search/type controls and removed shortcuts. Retain matching/order behavior, selected-item visibility, no-match reset, narrow layout and independent scroll bounds. Inventory the reported right-hand Library shortcut against the current tree; remove a matching redundant Prepare control if present, without removing supported contextual browsing in Add material or global navigation.
6. **Cleanup and records (PREP-UI-09):** trace and remove unused inputs/outputs, handlers, state, imports and CSS within these owners. Update affected browser assertions to supported interactions while retaining their substantive checks. Update `docs/user-guide.md` if its Prepare instructions change, record developer checks here and formal assessment separately in `docs/verification.md`. Do not rewrite unrelated existing changes.

### Acceptance and checks

Start with focused unit checks for effective mode/fallback transitions and any changed retained-content projection. Reuse existing SessionState tests for serialized autosave, failure/conflict recovery, originating-session safety, Scene commands and linking; add coverage only for a newly exposed gap. Existing Workspace recovery checks remain relevant because Prepare and Play share the component.

Use a focused Prepare Chromium journey with synthetic content to demonstrate chooser editing and reload persistence; closing without discard; failed-save retention/retry and guarded switching; Document/Card/eligible Scene planning; related-card inspection and return; invalidated-mode fallback after a live content change; reader outline, Expand all, section focus and keyboard/outside dismissal; absence of removed Prepare controls; retained notes access; card back/Details reading; independent copies with/without candidates, cancellation and confirmed linking; and distinct incomplete/missing-card warnings. Check the three Prepare panels at desktop/tablet widths and a narrow viewport, including compact filters, selected-item reveal and independent scrolling.

Adapt and run affected existing journeys in `preparation.spec.ts`, `authored-preparation.spec.ts`, `reader.spec.ts`, `card-back.spec.ts`, `uw5.spec.ts`, `unified-workflow.spec.ts` and `preparation-recovery.spec.ts`, selecting relevant cases rather than repeating every journey. Preserve checks for portable recovery, scene associations, delayed operations, Add destination, Play notes/tabletop and Library reader defaults. Assertions currently targeting Read, the old independent-copy caption, notes-panel title fields or the removed Prepare back disclosure must use the replacement interactions, not lose their behavioral coverage.

On a stable candidate run frontend unit tests, DM production build, runtime version agreement and whitespace checks, followed by selected Library reader, Prepare/Play continuity and recovery browser regressions. Use the README's operating instructions and an existing isolated harness where suitable; keep sources stable during each run. Backend tests and player builds are not routine requirements for this frontend-only increment; broaden only if implementation or failures demonstrate impact. Do not change backend/player code to complete this increment without returning for scope approval.

Completion requires PREP-UI-01–09 behavior, preserved guards and Play behavior, no obsolete in-scope refactor paths, and recorded evidence with known limits. Finish developer checks, then formally verify the same candidate under this increment's implementation approval. Chromium and emulated touch do not establish physical-tablet or Safari results. Present the formal assessment for owner acceptance; authorization does not extend to another increment.

### P1 — implementation and developer checks

Implemented PREP-UI-01–09 in the existing frontend owners: current-session title/objective editing in the chooser; one conditional Document/Card/Scene planning selector; opt-in shared reader menu; removed Prepare metadata/back disclosures and redundant shortcuts; compact local filters; and explicit saved-copy explanation with reviewed linking. Preserve Play's separate controls and direct reader expansion. No separate right-hand Library shortcut was present in the current Prepare template. Removed unused SessionContents shortcut outputs, old presentation booleans and notes-panel session-details styles. Shared session-details state remains reachable in Play. Updated the user guide and affected browser interactions.

A focused browser check found cancelled session switching could close a newly reopened chooser. Workspace now closes it only after successful navigation. Added regression checks for cancelled switching, invalidated presentation modes, Scene return/captured links and retained-content explanations.

All 168 frontend unit tests passed, as did the DM production build, version agreement and whitespace checks. The build retains size-budget and CommonJS warnings. Developer Chromium evidence covers all 26 selected journeys across a 22-pass broad run and passing focused corrections: four initial failures were test assumptions about asynchronous chooser readiness, overlay dismissal and Play's unchanged direct expansion. The menu correction also closes the existing campaign-management modal before reopening the toolbar menu. No application changes were needed for those test corrections. The earlier focused development run caught the chooser race and incorrect short-back/collapsed-document fixture assumptions before this stable candidate.

The 26 journeys cover the new Prepare behavior, Library readers and Add destination safety, live/independent content, explicit linking, Scene associations, Prepare/Play continuity, portable sessions, failed-save recovery and independent scrolling at desktop/tablet/narrow widths. Browser fixtures use isolated PostgreSQL/backend services, pinned JBR 25.0.3 and synthetic campaign directories. Backend/player code is unchanged by P1; their separate suites/builds were not rerun. Formal assessment is recorded separately in `docs/verification.md`: 24/26 passed in the full run, and the two failures each passed twice unchanged. The intermittent recovery finding remains documented; owner acceptance remains open.

## Write page simplification — approved architecture — 2026-12-17

Status: architecture approved by the owner on 2026-12-17 for WRITE-01–10 and the recovery/export decisions in the product specification, with the additional WRITE-11 cleanup requirement. Summary is front content with no back/stats disclosure guard. Preserve the existing viewer-local Hide/Show front-text behavior.

### Responsibilities and representation

- **Writing workspace:** retain the left card chooser, Document/Card authoring tabs, WritingState and existing save/navigation guards. Replace the optional support modes with one always-present PlayingCard preview. Keep quote, back text, summary and stats under Card, and body editing under Document. Use the existing grid with explicit chooser/editor/preview areas: three columns above the narrow-screen breakpoint, deliberate stacking on phones, and independent scrolling without hidden-panel column rules. Compact the preview wrapper and remove both sets of mode selectors. The preview disables its full-document action; document reading in other workspaces remains available.
- **Navigation and export:** retain WritingExportPanel as the owner of export inspection, download and retained history. One top-right Export to campaign action opens it; retain existing checks, warnings and manual placement semantics. Rename the recovery entry without changing its route or archive service. Remove Write-only physical-fit inspection, reference-panel bindings and unreachable preview/reference actions. ResearchContext has a second consumer in UnifiedLibrary, so remove only obsolete support/preview state and references after tracing consumers; preserve any still-reachable return-to-writing behavior and unsaved-work protections. No general Library navigation redesign.
- **Sources layout:** retain CardLayouts as the pure canonical composer and the existing CardLayoutInput.summary value. Compose title and quote using their current strict-fit rules, then place summary in the remaining front-panel area using the existing body font and complete fitting lines. Indicate truncated text with an ellipsis where a line fits; omit summary geometry if no line fits. A full summary never displaces title or quote, and summary length never creates a fit issue or invalidates front admission. Measure only the bounded visible portion rather than laying out the entire discarded tail. Preserve ordinary working-field limits and font/measurement failure handling; these are distinct from summary-length feedback. No changes to saved summary values or Markdown encoding.
- **Layout compatibility:** advance the canonical layout profile from physical-card-4 to physical-card-5 and update the shared renderer's accepted profile in the same delivery. This makes the changed composition explicit without changing the existing layout DTO shape, dimensions, fonts or persisted business snapshots. Older clients reject the profile rather than displaying mismatched geometry; deployments must serve matching DM/player bundles. The SVG renderer remains a geometry renderer, not a second summary wrapping implementation.
- **Sharing projection:** add frozen summary to the front-only server projection in PlayerContent.forPlayer and remove back-reveal gating for summary in PlayingCard's layout input. Retain the single server projection for reads, layouts and command responses. Keep tags, back text and stats under their existing permissions. Existing frozen summaries become front-visible under WRITE-09; neither source edits nor this rendering change replace distributed snapshots. Keep current content/review fingerprints and historical retry identities, because the stored summary already participates in copy content. Reuse existing APIs and archive formats; no migration is expected.
- **Shared Details:** change PlayingCard once for every integrating workspace. Keep its native modal dialog, title, permitted back text, permitted stats and then the uncropped additional image. Remove type/quote/summary/tags and the close button. Determine outside dismissal from pointer start/end outside the dialog bounds, following existing expanded-dialog behavior, so a drag from inside does not dismiss it. Stop propagation to the enclosing zoom/pile/selection handlers; closing Details must leave its parent view open. Preserve native Escape, focus restoration, changed-content closure and conditional availability. Do not treat front-summary truncation as back overflow or create a summary Details action.
- **Zoom:** remove the extra expanded-title heading from SharedCardTray, which serves player collections and DM shared-card inspection. DM Play's expanded template already has no separate card-title heading and needs only regression coverage for this requirement. Keep accessible dialog names, the title rendered on the card, and pile/move/Details titles.

### Alternatives, contracts and consequences

Prefer shared composition and Details changes over Write-specific rendering forks, which would diverge across DM/player previews and disclosure. Prefer bounded server-composed summary lines over CSS clipping layered onto canonical SVG text, which would give admission checks and displayed text separate layout rules. Reuse the current signals, components and native dialogs; no new module, service layer, dependency or schema is justified.

The approved requirements supersede Sources CFP-R1.1's title/quote-only rule, PlayingCard CFP-R2.3's full-front fallback and CFP-R3.1/3.3's front-content/close-button rules, and Sharing SCP-R2.2's current front-field list. Align these capability contracts and their assertion-level traceability during authorized implementation. Save Draft and Writing portability obligations remain intact. Do not rewrite historical requirements or evidence to imply this change has already shipped.

Primary risks are disclosure consistency across all player responses, summary truncation accidentally affecting fit or hiding valid title/quote content, nested-modal dismissal/focus behavior, and Write scroll/viewport regressions. Planning should cover Sources layout tests, Sharing projection/lifecycle assertions, PlayingCard and renderer unit checks, and focused Write/DM Play/player Chromium journeys. The existing Write viewport failure is recorded in verification; removal of obsolete assertions must be distinguished from proof that the new authoring layout works. No application checks were run for this architecture-only proposal.

## Write page simplification — approved increment W1 — 2026-12-17

Status: owner-approved scope, including the codebase-review amendments below. Deliver WRITE-01–11 and the approved recovery/export decisions together, because summary composition, player projection and the renderer profile must agree. Execution authorization remains in the conversation.

Codebase-review amendments: preserve DraftReader.menuControls, Library preparation diagnostics and shared campaign registration; include Return to Group in summary/withheld-content response checks; replace obsolete Write reference/preview steps in unified-workflow.spec.ts with supported Library navigation while retaining session/recovery coverage; preserve updated zoom/movement/focus behavior and test pointer start/end dismissal in nested Details; confirm matching generated clients retain preparationIssues and returnableCardIds. No architecture change is needed.

### Work and expected files

1. Simplify `frontend/src/app/writing/writing-workspace.{html,ts,css}`: permanent compact card preview, stable grid areas, Card-only quote/back/summary/stats, no rendered document/reference/fit selectors, and one export-menu entry. Keep Document body editing, card selection, enemy actions, existing export panel and save/departure guards. Rename recovery entry and visible recovery heading consistently in `recovery-workspace.ts`.
2. Update Sources `CardLayouts.kt`, shared `card-layout-renderer.ts` and profile fixtures together. Implement bounded summary lines after title/quote, preserving title/quote eligibility, fixed geometry/fonts and normal field limits. Summary overflow must not yield fit issues or set the back-overflow flag. Update `PlayerContent.kt` and `playing-card.ts` so front-only summary reaches layout and rendering without back/stats gating. Audit all player read/layout/mutation paths for projection consistency; preserve snapshot identity, review/retry evidence and withholding of tags/back/stats.
3. Update `playing-card.{html,ts,css}` for the approved Details contents/order and outside-pointer dismissal, retaining native Escape, focus restoration and event isolation. Remove the duplicate zoom heading and its styles from `shared-card-tray.ts`; inspect DM Play without introducing an unnecessary markup change.
4. Trace all consumers before deleting obsolete code. Remove Write's support/preview/fit state, handlers, component imports, stale hints and unused CSS. Delete `card-fit-preview.ts` if the final reference search confirms no remaining consumer. Retain `DraftReader` for recovery/Library and `LibraryReferences` for Prepare. Trace ResearchContext and UnifiedLibrary return navigation: remove unreachable Write reference-entry machinery and any resulting dead return UI/state across those owners, while retaining reachable behavior and editor-tab state. Remove obsolete tests/assertions for deleted behavior and replace relevant user-journey coverage; do not delete checks merely because they fail. Avoid unrelated cleanup, prototypes, dependencies, database changes or campaign content edits.
5. Align Sources, Sharing and PlayingCard capability contracts with the approved behavior; retain stable requirement IDs and update their assertion-level traceability. Update affected Write/recovery/card instructions in `docs/user-guide.md`. Record developer checks here and formal evidence separately in `docs/verification.md`.

### Contract and coverage gaps

Existing Sources CFP-R1.1 and PlayingCard CFP-R3.1 still exclude summary from the front. PlayingCard CFP-R2.3 assumes complete fallback front reading, and CFP-R3.3 mentions button dismissal. Sharing SCP-R2.2 omits front summary. Their current tests cannot establish the new requirements unchanged. Save Draft and portability contracts require regression preservation rather than new persistence behavior.

Add meaningful coverage to `CardLayoutTest` for empty/short/long/newline/unbroken summaries, unchanged title/quote fit and full input preservation; renderer fixtures for the new profile; and `playing-card.spec.ts` for front-only summary input, Details order/omissions, outside versus inside interactions and focus. Extend existing Sharing/Gateway assertions to prove summary visibility on front-only reads, calculated layouts and mutation responses while hidden back/stats remain absent. Existing tests explicitly expecting hidden summary must change to this approved behavior.

Update Write Chromium coverage to verify immediate preview, correct tab ownership, editing/save/reload, export/history access and retained Library/enemy entry points. Cover compact desktop/tablet/phone layouts and the known Markdown-body viewport failure with observable usability assertions. Exercise long-summary preview and admission, full summary persistence/export, Details with long back text/stats/image-only content, outside dismissal and Escape inside a zoom dialog, and duplicate-title absence in DM Play/player zoom. Preserve relevant full-document, flip, selection, movement and disclosure regressions. Use synthetic data; physical tablets and Safari require separate evidence and must not be claimed from Chromium emulation.

### Completion and verification

Start with focused layout/projection/component checks. On a stable candidate, run affected backend integration suites and architecture checks, frontend unit tests, DM/player production builds, version agreement and whitespace checks, plus focused Chromium writing, card geometry/flip, Details image, structured stats, tabletop and Sharing journeys. Reuse an existing isolated harness when suitable; read its operating instructions before running it. Broaden checks only for demonstrated impact or unresolved failures.

Completion requires all acceptance behavior above, no remaining obsolete refactor paths or summary disclosure guard, preserved full saved/exported summary and hidden-information guarantees, matching profile/bundles, and recorded results with known limits. Finish developer checks before formal verification of the same stable candidate; present formal pass/fail evidence for owner acceptance. Preserve unrelated work already present in the workspace. Do not commit or publish as part of W1 unless separately instructed.

### W1 — implementation and developer checks

Write now has a permanent compact card preview, Card-only summary/quote/back/stats editing, one export entry with retained history, and the renamed backup/restore entry. Removed obsolete preview/reference/fit UI, the unreferenced CardFitPreview component and ResearchContext return flow. Shared DraftReader menu controls, Prepare reference readers, registration and preparation diagnostics remain. Sources composes bounded summary lines under profile physical-card-5; player projection includes front summary without exposing hidden back/tags/stats. Details uses the approved content/order and outside-pointer/Escape dismissal. Shared zoom omits its duplicate heading.

Developer checks passed: all 206 backend tests in 41 suites, all 160 Angular unit tests, both production builds, version agreement and whitespace checks. All 18 focused Chromium journeys passed across Write, responsive layout, session/recovery continuity, card backs/flips, Details images, enemy imports and structured stats. The known Write Markdown-body viewport assertion now passes in the updated layout. Regenerated the Angular client from isolated live OpenAPI; the input matches the live schema and retains preparationIssues and returnableCardIds.

An initial nested-modal test caught a real pointer-up click-through defect; dismissal now consumes the matching click before closing Details. Touch outside dismissal and Escape leave player zoom open and restore focus. Initial test failures also exposed retired reference/preview/close-button assumptions, folded YAML whitespace and a fixture exceeding the existing 1,000-character Markdown summary limit; corrected the fixtures/assertions while preserving normal field limits and save/disclosure checks. Removed two race tests specific to the deleted Write reference-entry flow; supported navigation and save protection remain covered.

DM builds retain size and CommonJS warnings (SharedCardTray stylesheet approximately 4.35 kB). Browser evidence uses synthetic campaigns and Chromium/emulated touch, not physical tablets or Safari. No campaign files, schema, dependencies, commits or publication changed as part of W1. Formal assessment follows on the stable candidate.

### W1 — approved assessment corrections and developer checks

The first formal browser run found added display whitespace around the back-text interpolation and an obsolete browser assertion that withheld front summary. After owner authorization, replaced interpolation with textContent binding and changed that assertion to require front summary while retaining private-back/document exclusions. A unit assertion now checks exact back-text content. All 160 frontend unit tests, both production builds and the three focused illustrated-sharing, front-only-disclosure and Write journeys passed. The pinned JBR 25.0.3 run passed all 206 backend tests in 41 suites and rebuilt the backend. The corrected browser candidate uses that pinned runtime; earlier developer/browser runs used the shell's JBR 25.0.5.1. Formal evidence retains the interrupted first assessment separately.

The subsequent 66-journey assessment passed 64 journeys and found two coordinate-based gesture tests still targeting the removed Close details button. After separate owner authorization, updated only those mouse/touch targets to outside Details, retaining selection/scrolling, no-drag, focus and unchanged-workspace assertions. Both developer journeys passed. Application-only SHA-256 stayed `a598319e328a11553798d5d36bfc147987774d3feecb2d5141d1416540f4f3f1`; no application code or build changed for this test correction. Formal re-verification of those two journeys follows without repeating the 64 unaffected passes.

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

## Hybrid card movement — approved increment — 2026-12-17

Use local-only reorder gestures without edge scrolling. Keep Play placement in the tabletop and its workspace state. Reuse its move and reorder commands and reveal the existing Document panel from card activation. Remove Read from both Play card menus. Keep sharing organization in SharedCardTray and retain the DM and player command handlers for ownership changes, removal and distribution. The expanded viewer supplies the action menu and conditional player Claim control. Use the existing identity-based organization command for placement in filtered collections. No API or storage changes are needed.

Verify local reorder, cancellation, hidden-neighbor ordering, menu dismissal, keyboard and touch, Play document visibility, distribution, same-instance transfer, player claim and removal. Check desktop and narrow layouts.

### Hybrid card movement — implementation and developer checks

Play uses a destination and position picker and reorders within each list through the existing arrangement command, preserving the cover. The card surface and Open full document reveal and focus the selected Markdown reader even when initially hidden. DM Share and the player app use the shared expanded viewer and existing organization, distribution and lifecycle commands. A drag belongs to the rendered source card so a separate cover of the same card cannot cancel it.

Angular template checks, the version check, all 158 frontend unit tests and both builds passed. The DM build reported existing bundle-budget and CommonJS warnings. The developer browser run exposed a filtered pile-cover drag cancellation and a focus-return issue in the Play picker. Focused Chromium reruns passed for the corrected picker focus, filtered reorder and the narrow Play reader with its panel initially closed.

### Card movement and expansion follow-up — accepted architecture — 2026-12-17

Play owns its expanded-card dialog and keeps Show all mounted below it. Reuse PlayingCard and its action slot, route full-document activation through the existing workspace reader, and return focus to the originating card or pile tray. Keep the Share and player controls in SharedCardTray, where they can reuse the same action markup across card surfaces. The existing DM and player handlers retain command ownership. Explicit moves use the existing placement defaults and drag commands retain responsibility for ordering.

Sharing owns a dedicated player return command exposed through the player Gateway. Check the authenticated current owner and their latest ownership event under the existing campaign transaction lock. Use the existing lifecycle transition to preserve the instance, repair its old pile, and place the card in Group Unsorted. Expose return eligibility in the player collections response and regenerate the frontend client. This keeps ownership history server-side and requires no schema migration. Reusing the DM transfer endpoint would introduce player-specific authorization into a DM operation. A shared Play and Sharing expansion component would couple the Play reader to Sharing lifecycle controls. Both workflows reuse the renderer and action slot while keeping their own dialogs.

### Inventory return eligibility — accepted architecture — 2026-12-17

Sharing retains ownership of player return eligibility. Broaden SharedCardStore.returnableCardIds to select active Inventory currently owned by the authenticated player in the selected campaign, without requiring a particular acquisition event. CollectionService and CardLifecycleService already consume this query, so the visible action and command enforcement remain aligned. This supersedes the personally-claimed/latest-ownership-event restriction in the earlier return architecture.

Reuse the authenticated player Gateway endpoint, transaction and lifecycle transition. Returning preserves instance identity, content and disclosure, repairs the departing pile and places the instance in Group Unsorted. Keep authentication, campaign isolation and stale/concurrent ownership protections. No API shape, schema, generated-client or frontend behavior changes are required. Extending the DM transfer endpoint would mix player authorization into a DM operation without benefit.

### Inventory return eligibility — approved implementation increment

Deliver the approved expanded eligibility in one increment:

- Simplify JdbcSharedCardStore.returnableCardIds by removing the ownership-event join while retaining campaign, current recipient, ACTIVE state and INVENTORY mode predicates. Preserve the existing application service, endpoint, transaction and UI integration unless an in-scope defect requires correction.
- Update SharingDistributionIntegrationTest to cover claimed, directly distributed and DM-transferred Inventory, including collection eligibility and successful return. Verify instance identity, content/disclosure preservation, Group Unsorted placement, departure-pile repair and reclaim. Retain or add rejection coverage for Handouts, removed cards, other owners, campaign/credential mismatch, repeated returns and stale requests after transfer; exercise competing return/transfer to check ownership consistency.
- Extend the existing Sharing browser journeys (sharing-gestures.spec.ts and, if appropriate, sharing-lifecycle.spec.ts) to return a direct gift and a transferred card through the existing menu, remain in My Cards with confirmation, and observe the same instances in Group Unsorted. Preserve existing claim/return/reclaim coverage.
- Update the user guide's claimed-only wording and remove the product specification's implementation-pending note when delivered. Record developer checks here and formal assessment separately in docs/verification.md.

Run the focused SharingDistributionIntegrationTest and GatewayIntegrationTest suites, relevant Sharing gesture/lifecycle Chromium journeys, the frontend unit suite and player production build. Check the final diff for unrelated edits and whitespace. No OpenAPI regeneration is planned because the contract shape is unchanged. Formal verification follows completed implementation under the increment's implementation authorization, checks the approved acceptance criteria on the stable candidate, and reports remaining limits for owner acceptance.

Completion requires eligible cards to appear in returnableCardIds and return successfully through the existing player action, excluded/stale requests to remain rejected without mutation, and the scoped checks to pass. The main risk is broadening eligibility beyond current ownership through an incorrect query; the negative and competing-command checks address it. Preserve all pre-existing working-tree changes.

### Inventory return eligibility — implementation and developer checks

Removed the acquisition-event restriction from the shared eligibility query. Player collection projection and the authenticated return command now permit every active Inventory instance currently owned by the player. The existing transition, endpoint and UI remain unchanged. Updated the user guide and requirements status, expanded backend eligibility/preservation/rejection coverage, added five competing return/transfer trials and a tablet browser journey for direct gifts and transfers.

Before the query change, the new backend checks failed at direct-gift return and eligibility as expected. After the change, all 44 tests in SharingDistributionIntegrationTest and GatewayIntegrationTest passed under JBR 25.0.3. All 168 frontend unit tests, the player production build, runtime/dependency version agreement and whitespace checks passed. All six Sharing gesture/lifecycle Chromium journeys passed, including gift/transfer return, claimed-card return/reclaim, pile handling, removal, reconnect and competing claim. An initial browser run could not enable the isolated gateway because the development app owned port 8081; reran successfully with the isolated gateway on 18081 and frontend on 4201. The development app was left running. Formal assessment follows on the stable candidate.

### Card movement and expansion follow-up — approved increment

Implement expansion over Play Show all and destination-only moves in the tabletop. Add inline card actions and a touch-friendly move dialog in SharedCardTray. Implement and expose the authenticated return command, regenerate the client, and refresh player collections after a return. Update the Play and Sharing user guide and the affected browser journeys.

Check return eligibility, same-instance reclaim, stale and competing commands, disclosure, drag ordering, modal focus and dismissal, and desktop and narrow layouts. Run focused backend and browser checks, frontend unit tests, and both production builds. Record developer and formal evidence separately.

### Card movement and expansion follow-up — implementation and developer checks

Implemented inline Sharing controls and Claim, destination-only moves, the responsive player move dialog, Play expansion over Show all, and the authenticated return command with server-derived claim eligibility. Updated the user guide and affected browser journeys. The generated client was rebuilt from the isolated backend's live OpenAPI.

All 42 tests in SharingDistributionIntegrationTest and GatewayIntegrationTest passed. All 158 frontend unit tests, both production builds, version agreement and whitespace checks passed. Browser checks caught omitted projected controls, two ambiguous test locators and a delayed Play close-event race. After the corrections, 26 journeys passed together and the corrected immediate keyboard reopen/move journey passed five consecutive runs. Formal verification assesses the final candidate separately. The DM build reports budget and CommonJS warnings, including SharedCardTray at 4.39 kB against its 4 kB component stylesheet budget.

## Library UI clarity — accepted architecture — 2026-12-17

Implements LIB-UI-01–06 in the product specification. The Library workspace owns its layout and controls. The existing route-backed navigation context remains the source of campaign and session selection. The document action opens the existing session chooser when there is no selected session. Selecting or creating a session and adding a document remain separate actions.

- **Markdown review.** Unified Library state owns the review indicator and uses the same change and issue classification as the review dialog. Derive attention from the unfiltered campaign catalogue after refresh and recheck after review actions that can resolve items. Scope results to the relevant campaign and capture. The existing catalogue supports this without file watching or a new endpoint.
- **Preparation diagnostics.** Writing continues to own preparation eligibility. Expose the blocking reasons from the existing readiness assessment on the read-only Library entry projection, including the session Library projection that wraps it. The Library displays those reasons with the existing relevant actions and source inspection. This avoids reproducing eligibility rules in the UI and requires no data migration or change to preparation commands.
- **Reader controls.** Add a Library-only presentation option to the shared reader controls and pass it through the saved-document reader. Reuse the app's action-menu behavior and the existing outline, section focus and expand operations. The option keeps the shared reader's current presentation as the default for Write and Prepare.
- **Campaign management.** Use a registration dialog in the shared campaign controls across Library, Write and Prepare. Library state continues to own registration and guarded campaign selection. Distinguish registration from the subsequent selection and refresh outcomes so the UI can report recoverable follow-up failures without attempting to create the campaign twice.

### Library UI clarity — approved increment

Deliver LIB-UI-01–06 together. Extend Writing's Library entry diagnostics and regenerate the Angular client. Update the Library toolbar, review indicator, reader actions, warnings and shared campaign registration controls. Remove unused Library UI code and update the Library section of the user guide.

Run the Card Library, Session Library and Markdown synchronization backend suites, Angular unit tests and build, and the affected Chromium journeys. Check filtered review attention, blocked feedback and source inspection, session switching, desktop and narrow layouts, keyboard reader actions, registration failure recovery, and existing Write and Prepare reader controls.

### Library UI clarity — implementation and developer checks

The Library entry response exposes `preparationIssues` from the existing readiness checks. The Angular client was regenerated against the isolated backend. Library uses the projection in the warning and retains source inspection for conflicts. Review changes shows Pending after a successful check of the unfiltered campaign. The document menu and campaign registration dialog reuse shared UI behavior.

Developer checks passed for the backend build, 40 targeted backend and architecture tests, 159 Angular unit tests, the runtime version check and the Angular production build. The build reported bundle, stylesheet and CommonJS warnings. A Write browser journey stopped at the known Markdown editor viewport assertion, which reproduced with the pre-increment frontend against the same isolated backend.

## Campaign management and steady Write preview — approved increment — 2026-12-17

Deliver the revised LIB-UI-06 and WRITE-12. Put the existing registration and source-rule flows in one shared campaign-management dialog across Library, Write and Prepare. Preserve the registration retry and guarded campaign selection. In Write, keep the current layout visible while validating a replacement using the shared card renderer. Key the preview by card identity and its layout inputs so autosave-only revisions do not restart validation. Keep the existing fit, font and profile checks and preserve the behavior of other card readers. Verify dialog entry points, keyboard dismissal, inline errors and refresh recovery. Exercise delayed layout requests, displayed geometry during edits, autosave, failed validation and switching cards. Separate requirements and architecture phases were skipped because the requested behavior and existing component ownership were established.

Developer checks passed on the pinned backend runtime: three focused Chromium journeys, 160 Angular unit tests, the backend build, and the DM and player production builds. The DM build reported size and CommonJS warnings. The layout staging option is enabled only for the Write preview. It keeps the old render visible until the shared renderer validates the new frame for the displayed face.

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
