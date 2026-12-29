# Campaign Workbench product specification

The DM works locally on one registered campaign at a time. Independent campaign directories own external Markdown. Workbench never rewrites those files automatically. PostgreSQL owns application state. Campaign structure is configurable and Sea Witch is an evaluation example.

Start with the applicable section. Later explicitly accepted requirements supersede conflicting earlier decisions. Capability-local contracts govern their stated behavior under this specification and accepted architecture. See the [implementation plan](implementation-plan.md) for delivery status, [future work](future-work.md) for open decisions and the [decision record](history/README.md) for the full text of older decisions.

| Area | Approved requirements |
| --- | --- |
| Current Library, Write, Prepare, Play and Sharing behavior | [Card lifecycle and Markdown](#card-lifecycle-markdown-synchronization-and-share--approved-2026-12-15) |
| Share workflow and card UI changes | [Share and card usability](#share-and-card-usability--approved-2026-12-15), read with the later lifecycle refinement |
| Presentation and disclosure | [Card communication](#card-communication-and-disclosure-refinement--requirements-captured-2026-11-17) and [independent stats visibility](#enemy-library-and-independent-statistics-visibility--approved-2026-12-14) |
| Play placement, Scene and notes | [Tabletop requirements](#play-tabletop--accepted-requirements-reconciliation--2026-10-24), [interaction refinements](#play-tabletop--approved-ux-refinement--2026-10-25) and [dynamic Play workspace](#dynamic-play-workspace--approved-requirements--2026-12-29) |
| Future authoring assistance | [Creative co-author](#creative-co-author--accepted-requirements--2026-10-19) and [AI access and spending](#ai-access-and-spending) |

## Write page simplification — approved requirements — 2026-12-17

Status: approved by the owner on 2026-12-17, including the recovery rename and export-menu consolidation below. These requirements supersede conflicting earlier presentation requirements, including the exclusion of summary from the front. Delivery status and architecture are recorded in the implementation plan.

### Requested behavior

- **WRITE-01** Remove the Show/Hide supporting panel control and its optional-panel interaction. Show the card preview by default whenever a card is selected, using less surrounding space and no preview-mode toolbar. Changing editing tabs must not unexpectedly move the preview below the editor on desktop/tablet; narrow screens may stack content deliberately.
- **WRITE-02** Move Export to campaign into the existing top-right actions menu. Preserve reviewed Markdown download and manual placement in the campaign folder; this action must not write campaign files directly.
- **WRITE-03** Remove Check physical card fit from Write. This removes the obsolete inspection UI, not the shared card geometry, automatic layout feedback or existing front-fit eligibility rules.
- **WRITE-04** Remove the rendered Document preview and its Card/Document selector from Write. Keep the Document authoring tab and Markdown body editing. Retained document-reading access elsewhere is outside this removal.
- **WRITE-05** Remove only the reference Library access from the right-hand preview area. Keep the left-hand card chooser, global Library navigation and enemy-library actions.
- **WRITE-06** Put quote, card back text and optional structured stats in the Card authoring tab only. Each has one editing surface; Document authoring must not repeat these controls. Preserve independent fields, autosave, conflict handling, media and portability guarantees.
- **WRITE-07** Across all card readers, including DM and player views, Details omits type, quote, summary and tags. Reading order: card title for identification, complete permitted back text, permitted structured stats, then the optional Details image at the bottom.
- **WRITE-08** Dismiss Details when clicking/tapping outside its panel; interactions inside keep it open. Remove the Close details button. Preserve Escape dismissal and return focus to the opener. Keep hidden back text/stats protected and the additional image independently accessible.
- **WRITE-09** Display the existing optional summary in the card front's text panel alongside title and optional quote, consistently across full-card representations. Omit an empty summary. Cut off summary text that exceeds the available area without scrolling, shrinking fonts or increasing card dimensions. Retain the full authored value when saving and exporting. The preview itself provides feedback: do not show summary-fit warnings or block saving, session use or sharing because the summary is too long. Existing unrelated title/quote eligibility rules remain. Summary is front content and therefore available to players independently of back/stats reveal. Preserve independent summary editing under Card and do not merge it with quote or back text.
- **WRITE-10** In the DM Play and player card zoom panels, omit any separate visible card-title heading outside the rendered card. Keep the title rendered on the card and preserve accessible dialog naming, zoom controls and dismissal. This does not remove the identification title in Details or pile/move-dialog headings.
- **WRITE-11** Remove code made unused by these refactors, including obsolete controls, state, handlers, imports, styles and components without remaining consumers. Preserve shared readers, navigation and save protections that still serve supported flows. Summary must have no back/stats disclosure guard after the refactor; the viewer-local Hide/Show text control continues to govern the front text panel as a whole.
- **WRITE-12** Keep the current card’s last validated preview visible while checking edits. Display the replacement after validation and show feedback for a genuine fit or rendering failure. Omit transient checking messages. Autosave-only revisions must leave the preview steady. Switching cards must never display the previous card’s layout.

### Recovery and export decisions

- **Writing recovery** currently downloads a portable backup of saved cards, retained approved revisions, exports and source evidence. Restore creates a separate recovered workspace; a recovered current card can subsequently be copied into an explicitly chosen campaign. Sessions and unsaved edits are excluded. Retain the feature and rename its entry to **Writing backup and restore**.
- **Export history** retains original Markdown exports, including their bytes, path, checks and saved revision, and supports downloading them again. Both existing export entry points currently open the same combined export/history panel. Use one **Export to campaign** menu entry, with history inside that flow, removing the duplicate menu entry while retaining historical downloads.
- **Card summary** edits existing summary metadata separately from quote and back text. The owner selected front-panel display with truncation (WRITE-09), replacing its previous omission from the physical front. Preserve stored/searchable summaries and Markdown compatibility.

### Acceptance

Acceptance should demonstrate that selecting a card immediately shows its preview; the removed controls are absent; export is reachable from the actions menu; quote/back text/stats are editable only under Card and survive save/reload; Document body editing still works; Details uses the agreed content/order and dismisses by outside pointer interaction or Escape with focus restoration. Check desktop, tablet and narrow layouts, including long back text, dense stats, image-only Details and unrevealed player content. Check empty, short and long front summaries: long summaries truncate without fit warnings or admission failures and retain the complete saved/exported value; players can see front summaries before back reveal. DM Play and player zoom panels show no duplicate title outside the card, while accessible names remain available.

Current code inspection found a separate title in the shared player zoom panel; the DM Play expanded-card template already omits a separate heading. WRITE-10 applies consistently to both. No new tests or formal verification are claimed by this requirements record.

## Workspace baseline

- Library combines campaign captures and saved cards. Search and read complete Markdown even when content cannot be added. Opening compatible linked Markdown should resolve the associated card and heading, with explicit recovery for unsafe or ambiguous targets. Inspection changes no membership or arrangement.
- Write supports manual authoring, autosave, independent document and card content, reviewed Markdown download and separate recovery. Save and departure protections retain local work on failure. Session selection carries across workspaces within the selected campaign. Add uses the originating destination and protects pending saves.
- Prepare owns order, preparation notes and explicit Scene associations. Play owns placement, active Scene, notes and history. Latest saved card content is used for linked members under the lifecycle requirements below. Retained independent items and historical reads preserve their content.
- Canonical full cards use a shared 243:420 portrait shape with artwork, a title and optional quote on the front, and type, back text and optional statistics on the back. Known front fit gates remain at the relevant admission points. Details supports overflow and the independent image. Viewer-local flipping and Hide/Show text do not move, select or persist the card state.
- Session archives are self-contained and distinct from Writing recovery and operational backup. Keep supported historical readers and explicitly review uncertain associations.

## Sharing baseline

- DM backend and database stay private. The trusted home LAN player listener starts disabled and operates only for the selected campaign. Switching campaigns closes admission and drains admitted operations before selection changes. On drainage or cleanup failure, leave admission closed and keep the selection unchanged.
- Campaign players use DM-managed identity, short-lived one-use invitations and revocable device credentials. Store server-side secrets as hashes. Pairing removes the temporary token from the URL fragment before exchange. Player credentials are origin- and campaign-scoped. Player requests recheck scope, activity and access. A changed LAN address may require re-pairing.
- DM confirmation previews actual permitted data. Stale review requires confirmation again and retry is duplicate-safe. Players see authorized Group and personal collections only. Connections of unknown status retain stale in-memory reading while disabling writes. Authoritative denial hides content. Reconnect must refresh authoritative state.
- Sharing owns independent instances, one collection per active instance and one placement in that collection. Personal delivery and Claim enter Unsorted. Claim transfers the same eligible Group Inventory instance with one winner. A DM transfer preserves instance identity. Authenticated players can move cards within existing Group piles and Unsorted. The DM manages Group piles and their default covers. Group viewer browsing is local, and players organize their own personal collections. Removal and restoration follow the staged Share changes below.
- Player galleries expose permitted card fields and images only. Keep full documents, private provenance and withheld back or stats out of server responses and layout requests. Reveal is permanent on the instance and Details image access is independent.

For detailed accepted sharing interactions, read the [player UX](player-card-sharing-ux-design.md) with the later [gesture and pile refinement](#sharing-gesture-and-pile-follow-up--accepted-requirements--2026-10-27). For earlier Library and Write decisions, consult [unified workspace UX](unified-workspace-ux-design.md) alongside the live lifecycle requirements.

### Permanent player deletion — accepted requirements — 2026-12-15

The DM can choose **Delete player** from the Share roster menu for any active or inactive player, even with cards or paired devices. Confirmation names the player and warns that deleting their cards and piles is permanent and paired devices will lose access. Cancel changes nothing.

Confirmation permanently removes the campaign player, personal piles, all inventory and handouts currently assigned to them (including claimed Group inventory), their recoverable cards, paired devices and outstanding invitations. Existing credentials and invitations fail on the next server interaction. Group cards, cards transferred away, other players' collections and original campaign material remain unchanged.

Deletion is atomic. On failure, show an error and retain all data. On success, refresh affected Share views. Deleted data stays absent after reload and cannot be restored. There is no automatic redistribution or bulk deletion. Deactivation remains unchanged.

### Sharing gesture and pile follow-up — accepted requirements — 2026-10-27

The owner approved the following follow-up. It supersedes conflicting earlier Sharing menu, keyboard-alternative and expanded-reader action requirements; the owner explicitly accepts the consequences of removing these alternatives. Play behavior remains unchanged.

- Remove Card actions menus from every Sharing card surface for DM and player, including Show all and expanded readers. Existing gesture commands, permission rules and confirmation requirements remain.
- Player pile headers have no Show all button; activating a populated cover opens Show all. Retain the DM Show all button. Name, pencil (when permitted), card count and overflow menu (when permitted) occupy one row; long names truncate as in Play.
- Pile overflow actions use words, including Move pile later. Replace Empty pile text with a card-sized empty surface following Play's layout.
- Clearly highlight the held card and reveal permitted destinations when the hold delay completes, before movement. Release without dragging cancels cleanly; ordinary swipe scrolling remains available. Preserve cancellation on navigation, lost access/connectivity, changed source, Escape and touch cancellation.
- Active, authenticated players may move and reorder both Inventory and Handouts between existing Group piles and Group Unsorted. Cards remain in Group; Claim remains the separate Inventory-only action into My Cards Unsorted. Group pile creation, rename, pile ordering and deletion remain DM-only. Players' Group cover browsing remains local rather than granting control of saved default covers. This supersedes the earlier DM-only Group card organization restriction; personal collection access boundaries remain unchanged.
- Player identity and compact connection status move into the header row: collection title left, Playing as [name] and a text-labelled status indicator in the middle, collection navigation right. Use clear typography and a status dot accompanied by text. Truncate long names to retain one row; display longer connection errors below the header so they remain readable. Authentication and connection behavior remain unchanged.

## Play tabletop — accepted requirements reconciliation — 2026-10-24

**Status: ACCEPTED.** The owner approved reconciliation of the [reviewed tabletop UX](play-tabletop-ux-design.md) with Q10f–Q10x and the remaining P5–P8 requirements. The later live lifecycle rules supersede frozen content for linked members.

### Placement, Scene transitions and inspection

- Exactly one runtime location per prepared item: ordered Session Cards, Pile 1, Pile 2, Used, or the reserved active Scene slot. The two named runtime piles have ordered unique membership and a displayed cover. This replaces the overlapping Active/Used plus three-independent-focus presentation in Q10f.
- Only Activate/Change Scene or Deactivate Scene changes the reserved slot. An active Scene cannot be dragged, marked Used or displaced by ordinary movement. Preparation remains authoritative for membership: removing the prepared Scene clears the slot.
- Scene activation/change offers Keep current piles or explicit customization of existing and incoming related cards. Confirmation applies the Scene change and selected movements atomically; cancellation changes nothing. Keep current piles removes the incoming Scene from its former location if necessary and discloses that exception. No automatic pile population or clearing. The previous Scene returns to the front of Session Cards.
- Related cards come exclusively from Preparation-owned session Scene associations, in preparation order. Inspection does not edit associations or add membership; normal Markdown links remain reader navigation.
- Cards returned from piles or Used go to the front of Session Cards; newly prepared cards also enter at the front. Initial Session Cards follow preparation order. Closed-pile drops append; open piles support precise reorder. When a cover leaves, choose the next surviving ordered card, wrapping to the first; an empty pile has no cover.
- Read opens the existing frozen Markdown reader in the right Notes/Document panel. Reading, choosing a pile cover and switching panel modes never move cards, activate a Scene or change a note's primary association. Pile Show all uses a separate temporary overlay. These replace Q10i's fourth-card/focus-replacement interaction and Q10s's expanded-focus treatment.
- Search/type filters narrow Session Cards and Used, retaining the selected document. Tabletop covers and opened pile contents remain visible and unfiltered, allowing precise pile movement/reorder. No additional global inventory duplicates assigned cards.
- Every drag operation has an accessible menu/button equivalent. Invalid/cancelled drops do not mutate state. Retain the shared 243:420 renderer, frozen artwork, heading-aware reader and usable independently scrolling layouts at 1280×800, 1440×900 and narrow widths.

### Continuity, notes and remaining capabilities

- Reopening restores active Scene, unique placements, pile order, optional names and covers; Play → Prepare → Play preserves committed tabletop state. Temporary overlays, drag state, panel mode and document selection need not persist. This supersedes Q10r/Q10w's focused-card restoration. Removal prunes only the removed item's placement, clears a removed active Scene and advances an affected cover without disturbing other placements or historical notes (Q10x).
- Notes is the default panel mode on Play entry. Before P5, it exposes existing Preparation notes read-only. P5 adds independent PlayNotes capture/history; Preparation notes remain distinct contextual references. Switching Notes/Document or interacting with the tabletop preserves unsubmitted note text and association context.
- P5 retains independent note revisions, immutable creation chronology, pinning, one optional explicit primary resource, server-captured Scene/resource evidence, expected-Scene checks, idempotent creation and originating-session safety. Scene changes do not rewrite existing notes; creating under changed Scene context requires explicit conflict recovery with text retained.
- Revised P7 reuses unified Library inspection and the supported atomic whole-card Add. Inspection alone changes no placement or Scene. Successful explicit Add targets the originating session and reconciles new membership into Session Cards without altering piles or Scene. Already-prepared entries retain their placement. Unavailable historical Markdown targets never silently become current Library content. The old P4R unprepared-suggestion completion dependency is superseded because contextual Scene associations only target already-prepared items.
- P6 retains separate campaign-scoped primary-resource and captured-Scene history queries, stable identity and chronology, with no duplicated note storage or title/path-based merging. P8 assesses the reconciled placement/Scene/panel behavior alongside Library access, notes/history and existing integration requirements.
- Every increment introducing persisted state includes complete current-format archive validation, reference remapping and round trips. Preserve independent revisions, save failure/retry/discard/navigation guards, campaign isolation and frozen content. Historical artifacts remain disposable under the existing policy; no reset is authorized here.

Exclusions remain unchanged: no combat automation, extra piles, card backs, freeform canvas, discovery/world-state engine, authored Scene relationship editing in Play, automatic source changes, mandatory review or new AI behavior.

**Delivery priority approved in the reconciliation:** tabletop foundation and UI, then P5, revised P7, P6 and P8. This is ordering direction, not an accepted detailed increment plan or implementation authorization.

## Play tabletop — approved UX refinement — 2026-10-25

The owner approved the interaction and presentation refinements detailed in [Play tabletop UX design](play-tabletop-ux-design.md#owner-approved-play-interaction-refinement--2026-10-25). These requirements override older conflicting drag-handle, Show all and Play Notes presentation requirements **only**; previous scene, identity, placement, ordering, read, save, versioning and archive semantics remain authoritative.

- **Direct manipulation:** Press-and-drag movable card surfaces rather than separate Move/Reorder buttons; preserve click-to-read, flip, card actions, keyboard move/reorder alternatives, and cancelled/invalid-drop safety.
- **Focus piles:** Header-level small rename and Show all controls, card count, decorative stack for multi-card piles, and Previous/Next arrows on the sides of the displayed card. Retain the same basic Scene/pile footprint and canonical 243:420 card ratio.
- **Show all:** A bounded responsive grid targeting two rows of four to five cards, with clearly labeled **Other pile / Session Cards / Used cards** drop targets on the **same header row as Close**. No overlay card count, renaming, Display cover, Earlier/Later, Move card selector or Reorder card button. Clicking reads/selects; dragging moves/reorders. Reordering alone preserves the displayed cover.
- **Notes:** Preserve Notes/Document switching and establish **Live notes / Preparation / History** subviews inside Notes. Live notes prioritizes capture and recent notes; Preparation exposes existing read-only Session/Selected Item notes; History contains chronology, pinned notes, historical context, edit and recovery operations. Switching views preserves unsaved note/draft/resource/scene association and reader selection; the PlayNotes and Preparation persistence models remain distinct.
- **Acceptance:** Existing behavior and save/conflict protections must be regressed alongside browser-verified card gestures, wrapped-grid ordering, overlay drop targets, responsive layout, keyboard access, and draft retention. UI approval is still pending.

No new pile types, card copies, changes to Scene activation, or note schema are authorized by this refinement.

## Hybrid card movement — approved 2026-12-17

These requirements supersede cross-location drag, drag-only Sharing commands and the earlier Play card-menu Read entry.

- In Play, DM Share and player collections, dragging reorders cards within the same visible list or open pile. Show the insertion position and keep the viewport still during the gesture. Releasing outside the list or cancelling leaves the order intact. Explicit placement supports longer moves and keyboard and touch access. Filtered placement preserves authoritative order and hidden neighbors.
- Play uses its existing card menu to move a card, change its position, mark it Used or return it to Session Cards as applicable. Preserve default placement, covers, Scene rules and notes. Activating a card, including from Show all, reveals its Markdown in the existing Document panel. The separate Read menu entry is removed; card activation and Open full document remain available.
- DM Share uses the existing prepared-card Share review. The expanded shared-card viewer offers applicable move, transfer, remove and withdraw actions in one menu. Preserve reveal and copy review, recipient and pile eligibility, confirmations and copy identity.
- The player viewer offers move and remove actions where permitted. Eligible Group Inventory exposes Claim to My Cards in the expanded viewer. Claim lands in My Cards Unsorted while the player stays in Group. Moving within Group preserves Group ownership. Keep browsing and reading available according to connection and access state. Menu dismissal and keyboard focus follow the existing action-menu rules.

### Card movement and expansion follow-up — approved 2026-12-17

These requirements supersede the hybrid movement rules for action placement, position selection and Play card activation from Show all.

- In DM Share and player collections, show applicable card actions on standalone cards, on individual cards in Show all and in the expanded viewer. Put the overflow trigger in the same card-control position as Play. Show Claim to My Cards directly wherever the player can claim that card. Remove the expanded viewer's Close card button. Tapping the card face or outside the viewer, or pressing Escape, closes it and returns focus to the originating card. Card controls leave the viewer open unless the action moves the card away.
- In Play, selecting a card in Show all opens the expanded card over the tray. Dismissing it restores the tray at the same scroll position. Flip, Details and card actions work in the expanded view. Open full document reveals the Document panel.
- Move to offers eligible destinations across Play, DM Share and player collections. A move uses the destination's existing default placement. Remove the position field and Play's separate Change position command. Use the existing drag gestures to reorder within a list or open pile.
- Players can return any active Inventory card they currently own, whether personally claimed, given directly by the DM, or transferred. Return to Group moves the same instance into Group Unsorted, preserving its content and reveal state, where it can be claimed again. The player stays in My Cards and sees confirmation. Handouts, removed cards and cards owned by someone else are ineligible. Existing authentication, campaign isolation and concurrent ownership protections remain enforced. This supersedes the earlier restriction to personally claimed Inventory.
- The player move panel shows the card title, a clearly selected destination, and Move and Cancel controls. It fits narrow screens, handles long pile names and supports touch and keyboard use.

## Dynamic Play workspace — approved requirements — 2026-12-29

**Status: ACCEPTED.** Supersedes the fixed two-pile restriction, extra-pile exclusion and permanently allocated Notes/Document panel in the earlier Play tabletop decisions. Preserve the existing unique-placement invariant, reserved active Scene, Session Cards, Used, live card lifecycle, notes/history, and later hybrid card movement and expansion rules. The DM organizes each session independently.

- **PLAY-01–03** A session starts with no runtime piles. Create any number of named piles without a predefined slot count; rename, order and delete them. Persist pile order, contents and displayed covers across navigation and restarts. Confirm deletion of a populated pile and return its cards to Session Cards, preserving their relative order; empty piles can be deleted without confirmation. Cancel changes nothing.
- **PLAY-04–06** Preserve the physical card and pile presentation, card counts, cover cycling and repair, Show all, expanded-card interactions, local drag reordering, explicit Move to destinations and existing placement defaults. All eligible dynamic piles appear as destinations even when off screen. Scene activation/change remains explicit and atomic, offers Keep current piles or customization across all piles, and never implicitly populates or clears them. Each prepared item still occupies exactly one runtime location; Active Scene, Session Cards and Used retain their distinct roles.
- **PLAY-07–08** In Play only, the existing Notes/Document supporting panel becomes a non-modal drawer, closed on Play entry. Notes opens the notes view; card document activation opens the document view. Close/reopen, view changes and tabletop interactions retain unsaved PlayNote text, association context, selected document and existing save/discard, failure, history and navigation protections. Preparation references remain read-only in Play. Do not change the notes persistence or saving model.
- **PLAY-09** Existing persisted and archived two-pile arrangements may be discarded if this simplifies compatibility. Return their cards to Session Cards rather than losing membership; preserve session content, active Scene, Used, notes and history. Named and populated legacy piles may instead be retained if straightforward. New dynamic pile arrangements must be fully persistent and round-trip through supported session archives, including order, card references and covers. No database reset or loss of session content is authorized.
- **PLAY-10** Use the established Workbench visual language and physical card geometry. Keep the tabletop clean and usable with zero, one or many piles; card dimensions must remain readable and off-screen piles accessible. Follow established pile management interactions where appropriate. Preserve keyboard access, focus recovery, save/retry protections and desktop/narrow layout behavior.

Acceptance: create and manage at least five piles, reorder and rename without changing membership or covers, delete populated and empty piles (including cancellation), move/reorder individual cards with the existing gestures and explicit destinations, change Scene with keep/customize, close/reopen the drawer with an unfinished note and open the document from a hidden drawer, switch sessions and restart with arrangements retained, import a supported legacy archive without losing session content, and export/reimport new dynamic piles with complete arrangement restoration.

Exclusions: card duplication or instance-specific battle administration, HP/conditions/initiative, pile templates, automatic population, colors/categories, collapsible piles, changes to Library/Write/Prepare/Sharing behavior, and new notes schemas. The layout and persistence representation are architecture decisions, not prescribed by these requirements.

## Card front visibility, quote and summary — accepted requirements — 2026-11-15

**Status: ACCEPTED.** The owner approved these requirements and authorized recording them and architecture design. Implementation and formal verification require separate authorization. These requirements supersede earlier front-panel requirements only where they conflict.

- Each viewer independently controls Show text / Hide text for each displayed full card. The control is available in every DM tab displaying full cards, including previews, contextual references, recovery and expanded views, and in player collection and expanded views. Thumbnails and catalogue rows retain their existing presentation.
- Hide text hides the entire parchment front panel, including title, type, quote and summary, revealing the artwork beneath. Card controls remain available, including Show text and flip; existing full-document access remains available where supported. Visibility changes do not select, expand, move, flip or mutate a card, or affect another viewer.
- Front text starts visible. Remember the choice for that displayed card while its view remains open; it is not a synchronized preference or durable application setting.
- Remove tags from the front panel, retaining stored tags and existing search/filter behaviour.
- Add a new optional, separately authored plain-text quote field and a distinct summary area using the existing summary field. Omit an empty quote or summary area. Existing cards have an empty quote and retain their summaries.
- Quote is card content and must survive save/reload, Markdown export/capture, preparation freezing and explicit replacement, supported session archives, Writing recovery and frozen sharing. Existing frozen content is not automatically rewritten.
- Preserve canonical card dimensions, scroll-free sides, explicit fit feedback and complete external reading when content cannot fit. Hiding text does not bypass session-addition or replacement fit requirements. Complete front reading includes the quote and summary; retained tags remain accessible through the existing complete front-text fallback.
- Acceptance covers independent DM/player visibility, every full-card location, keyboard and touch controls, empty fields, existing cards, quote durability and complete overflow reading. Existing flip, selection, expansion, drag and document actions remain independently operable.

The owner also approved a bounded extension of the SBCE-P1 approach for changed capabilities: capability-local behavioral contracts, stable requirement IDs and assertion-level traceability. Assess concrete discoveries, useful coverage, overhead and rework during implementation; record uncertainty and avoid claiming causal productivity gains without a comparison. This is feature-scoped adoption, not a blanket contract rollout.

## Card communication and disclosure refinement — requirements captured 2026-11-17

**Status: owner-approved requirements, including the refinements below (2026-11-17).** CD1–CD5 have scoped delivery/verification evidence in the implementation plan and verification record, including optional structured stats. This feature extends the delivered front/back cards and frozen player sharing. It supersedes earlier card presentation and both-side-fit rules only where explicitly noted. Later increments require their own phase approvals. **Complete Backup & Restore is a separate feature**, not part of this feature.

### Purpose and mental model

Cards are the primary unit for presenting and sharing material with players. **Front = impression and atmosphere; back = information; Details = complete available information.** Flipping is always possible, independently of whether back information has been revealed. A revealed back is a player-disclosure event, not a card-orientation change.

### Front and back presentation

- Retain the existing 243:420 geometry, artwork treatment, frozen artwork/revision model and independent Show text / Hide text control. Front text is visible by default; hiding its entire panel reveals the unobstructed illustration. This is temporary per-view presentation, not a visibility permission.
- The front displays **title and optional atmospheric/characteristic quote only**, over the illustration. No card type, summary, tags, mechanics or descriptive fields on the physical front. Preserve existing summary/tags as stored/searchable content for compatibility and other reader uses; do not delete them solely because the front no longer renders them.
- The back always displays **title** and **card type**, including when the remaining information has not been revealed to the player. Preferred arrangement is title top-left, type top-right; reserve a stable footer for Flip and conditional Details controls.
- Back information is authored plain text, optionally accompanied by a structured stat block. The physical back remains **scroll-free**. Display as much ordinary text as fits, truncating visibly at safe word/line boundaries, never silently clipping, shrinking fonts or showing partial stat rows. Stats occupy complete coherent groups; overflow is read in Details.
- **One Details window** is the complete accessible card reading surface for overflow text, full stat blocks and any included additional image. It can scroll; do not add separate text-overflow, stat-block or image dialogs. Show Details when there is something further to read or view, and do not make a no-op Details action. Keep Flip independent of Details. Retain existing DM full-source-document access as a different, private operation, not part of player Details.
- Support at most **one optional additional image** per card, distinct from its front illustration. It is accessed through Details; do not introduce arbitrary attachment types, PDFs, link viewers or image galleries in this feature.

### Stats authoring and layout

- Statistics are **optional**, not required for NPCs, enemies or any other type. Reuse the **visual groups and data conventions** of the owner-provided `statblock_cards(1).html` sample, transposed from its former front/stat arrangement onto the Workbench back: identity/subtitle, AC/HP/speed/initiative/CR, six ability scores with modifiers/saves, skills/defenses/gear/senses/languages, sections with named traits/actions/bonus actions/reactions and optional spellcasting.
- Reuse the reference's structured groups and concise styling where feasible, **not its auto-shrinking text-to-fit algorithm**, its HTML authoring or its printing UI. Do not implement arbitrary HTML support, a general-purpose layout engine, combat automation, calculated rules, or a character builder. Values are authored data.
- Preserve section integrity in compact rendering; use the single Details window for the full representation. Exact compact stat-group priorities and successful fit/layout checks are architecture/UX work, not assumed complete by this requirements record.

### Write, Markdown and source autofill

- **Stats are authored and edited in Write only**, as optional revisioned Draft data; **do not extend the campaign Markdown schema with structured stats**. Use the existing Write Document/Card experience, introducing a collapsible optional Stats authoring section rather than a separate writer. The entire card (including stats) must preview with the shared renderer.
- Keep the existing canonical campaign Markdown and its existing `workbench.quote` and `workbench.backText` extraction, plus title/type/tags/summary conventions. Source capture/autofill maps **explicit, recognized metadata deterministically**, without fabricating facts or overwriting user-authored changes. Potential extraction from freeform prose, if pursued, must be an explicit reviewable suggestion, not silent import.
- Preserve **backText** as the existing authored information field; avoid a second maintained excerpt. Derive what fits on the physical back from the complete text and structured stats. Update current session-addition/replacement **back-fit gate** to allow deliberate overflow with full Details access; retain strict front fit, error reporting and frozen historical preservation.
- Stats and the additional image, as application-owned Draft content, must survive save/reload, revisioning, preparation and explicit replacement, frozen sharing, and supported Writing/session recovery. Markdown export alone may not round-trip Writer-only stats/images; clearly disclose that limitation. Complete application backup/restore is a separate feature to address complete preservation and disaster recovery.
- Preserve independent source authority and campaign directories. No automatic campaign Markdown rewrite, automatic prepared update or implicit sharing.

### Sharing and revelation

- DM can distribute a frozen instance **front-only** or with its back already revealed. **Every shared card remains flippable**. The player-facing back always contains its title, type and Flip action, even before reveal. When unrevealed, it shows no back information or stats, and the player API must **not send** unrevealed content. Distinguish an unrevealed back from a genuinely empty back without disclosing hidden text.
- DM can explicitly **Reveal back** on a previously shared instance. This permanently changes that same instance's permitted content without duplicating or moving it. No unreveal action is required. Existing transfer, collection, pile, claim and recovery semantics are retained. An existing prepared revision update must never silently reveal information.
- The optional additional image is always available through Details on a shared card, including while back text/stats remain unrevealed. There is no separate image visibility choice or Reveal image action. Reveal back controls only back text and stats; image access must not leak either.
- Review and confirmation must show exactly what the player will receive. Frozen payloads and retries must preserve recipient, content, permissions, artwork and reveal state. DM-only source bodies, notes and provenance must remain inaccessible to player APIs.

### Acceptance scenarios and preservation

1. Front-only location card: player sees illustration, title, quote and can hide/show the front panel; flips to title/type with no leaked information; when it has an additional map image, Details opens that image without back text.
2. DM permanently reveals the same shared card's back; player sees the information after refresh/reconnect without duplicate card, changed location or implicit share of source notes.
3. Simple item without stats or extra image: short back is readable on the card and does not show a pointless Details action.
4. Dense NPC/enemy: structured stats and long back text render with legible typography; compact back keeps complete groups, signals overflow and the single Details surface provides complete permitted information.
5. Write preserves optional stats and additional image across draft save/reload, revisions, frozen preparation, explicit replacement and recovery; legacy Sources/Drafts with no stats or new image remain valid.
6. Existing Markdown quote/back text autofill remains deterministic; Markdown-only export clearly distinguishes its preserved fields from Writer-only data.
7. Reader and Sharing interactions remain keyboard/touch accessible; Flip, Hide text, Details, drag and card selection remain distinct. Access denial prevents hidden content delivery, including through API/side-reading.

### Owner-approved refinements — 2026-11-17

- Existing shared cards may be discarded; preserving their disclosure state is not required. This does not authorize deletion of Drafts, prepared sessions, campaign sources or other application state, or execution of a data cleanup during design.
- New distributions default to front-only; the DM explicitly chooses whether the back is already revealed. Review and confirmation preview the resulting permitted content. The front illustration and any additional Details image are available regardless of back reveal state.
- Compact backs always retain title/type. Give core stats priority, followed by ordinary back text and then remaining stat groups in authored order. Keep coherent stat groups complete; show only complete fitting text lines, with a visible ellipsis when text continues. Details contains the complete permitted text and stats.
- Distinguish withheld information with “Back not revealed” from a revealed, empty back with “No back information”. Offer Details for permitted overflow or an additional image; an image-only Details view contains no withheld text or stats.
- No later insertion or replacement of an additional image on an existing frozen shared instance is required; changed content requires a new explicit distribution.

### Resolved architecture/UX decisions — CD4/CD5

- Resolved for CD5: `docs/statblock_cards.html` supplies the reference. Optional stats use authored string values, separate defenses, six score/modifier/save rows, ordered custom sections with named/unnamed plain-text entries and in-section spellcasting. Core is subtitle/key stats/complete ability grid; its grouping is presentation policy. Fixed existing typography, no auto-shrink or inline markup. See accepted CD5 architecture and plan.
- Additional-image ownership/import/export and codec choices are resolved by CD4's accepted plan and delivery record. CD5 resolves stats snapshot/recovery representation using owner-specific immutable values, explicit mappings and versioned formats; Markdown export remains incomplete.

### Explicit non-goals

No generic rich-text/HTML editor, user-configurable stat template engine, additional attachments beyond one image, automated mechanics, player knowledge/discovery engine, new sharing collection model, separate reader per content kind, or database restore changes under this feature.

## Enemy library and independent statistics visibility — approved 2026-12-14

These requirements supersede the earlier rule that revealing a back also reveals stats. Existing card presentation, authoring, sharing and recovery rules otherwise continue to apply.

### Enemy selection and NPC drafts

- Write offers one read-only enemy library across campaigns, sourced from `../Enemies`. List each of the 186 stat blocks individually by name in alphabetical order. Support case-insensitive partial name search. Show names only, with direct selection and no inspection step or advanced filters.
- **New NPC from enemy library** appears alongside card creation. Selection creates an editable NPC draft in the active campaign with the enemy name as title and its complete stats. Quote, back text, artwork, Details image, document body and tags start empty.
- **Load from enemy library** appears in optional Stats on existing NPC cards. Change only stats, preserving even an empty title. Require explicit confirmation before replacing existing stats in full. Cancellation leaves the draft unchanged. Report failed imports without partial changes. Preserve ordinary save, conflict and unsaved-work protections.
- Each import is an independent editable copy. Library changes never alter existing cards. Import creature subtitle, AC, HP, initiative, speed, CR, six scores with modifiers and saves, skills, senses, immunities, resistances, vulnerabilities, gear, languages, traits, actions, bonus actions, reactions, legendary actions and spellcasting where present. Preserve dice expressions, conditional effects, recharge rules and spell limits without calculation.
- Exclude lore, habitat, treasure, flavour tables, lair descriptions, source references and scans. Keep fixed card dimensions and typography, core stats priority, complete overflow groups in Details and existing front eligibility. Never silently truncate mechanics.

### Sharing

- For every card type and both manual and imported stats, the DM can share front only (default), front and back, or front and back with stats. Cards without stats retain existing behaviour. Details image access is unchanged.
- Show the DM the current state. Later reveals are permanent on the same instance and progress from front to back to stats. Stats require a revealed back. Never transmit withheld stats or indicate their existence to players. A revealed back with hidden stats appears identical to one without stats.
- No historical visibility conversion is required because the owner confirmed no cards have been shared.

### Acceptance criteria

| ID | Observable result |
|---|---|
| EN-01 | All 186 enemies are individually selectable and convert to valid card stats. |
| EN-02 | Partial name search matches regardless of case. |
| EN-03 | A new NPC has the selected name, NPC type, complete stats and specified empty fields. |
| EN-04 | Loading stats preserves every other existing NPC field. |
| EN-05 | Cancelling selection or replacement leaves content unchanged. |
| EN-06 | Copies remain independently editable and survive save, reload, preparation and recovery. |
| EN-07 | Details retains complete mechanics for dense enemies including the Archmage and Ancient Red Dragon. |
| EN-08 | Revealing the back discloses no hidden stats through player responses or presentation. |
| EN-09 | Explicit stats reveal makes them accessible on the same shared instance. |
| EN-10 | Visibility survives transfers, collection and pile operations, and same-instance recovery. |
| EN-11 | Manual stats continue to work under the new disclosure rules. Cards without stats behave as before. |
| EN-12 | Failed imports report the error and leave existing content intact. |

Library editing, automatic synchronization, encounter building, combat automation, stat calculation, campaign Markdown schema changes and physical card redesign are outside scope.

## Share and card usability — approved 2026-12-15

These requirements supersede earlier sidebar, device revocation/history and shared-card restoration requirements, including the recovery portions of G3.3 and EN-10. They describe approved behaviour pending delivery.

### Share workspace and devices

- **SHR-01** Give prepared cards and collections the available width without a permanent administration sidebar. Preserve campaign/session selection and card dimensions. Show compact LAN status at all times. Players (with player count) and settings each open in one action. Opening and closing administration preserves collection, filters and browsing position. The DM can distribute while LAN sharing is disabled.
- **SHR-02** A Players dialog retains add, rename, deactivate/reactivate, pair, manage devices and delete player. Distinguish inactive players.
- **SHR-03** Replace revocation with permanent individual device deletion. Confirm with player and device identity. Cancel changes nothing. On deletion invalidate the old credential immediately, remove the device and update the paired count. Other devices, players, cards and piles remain unchanged. Allow fresh pairing. Hide previously revoked devices.

### Finding and tracking cards

- **SHR-04** Prepared cards support immediate, combined case-insensitive partial title search and single type selection from the session, defaulting to all types. Show matching and total counts, Clear and a reset action for no matches. Preserve order and filters when sharing. Reset on session change.
- **SHR-05** DM and player collections offer compact collapsible filters for partial title, available type, Handout/Inventory and hidden/revealed back, using only information available to that viewer. Combine filters across Unsorted and named piles. Indicate active filters even when collapsed. Preserve membership, order, ownership and disclosure. Switching collections resets collection filters independently of prepared filters.
- **SHR-06** Show active card totals for Group and each player on DM destinations, including both modes and all piles regardless of filters. Distinguish inactive players and preserve New indicators. Update after distribution, claim, transfer, removal and withdrawal, including player actions.
- **SHR-07** On each prepared card with active copies, show a DM-only copy count and let the DM inspect current recipients and quantities. Match the exact prepared origin and revision. Identical titles and older revisions do not count. Reflect claims and transfers, exclude removed/withdrawn copies and hide the indicator after the last copy leaves. Preserve results across restart and allow intentional duplicates.

### Distribution and removal

- **SHR-08** Present Handout (information to read) and Inventory (items that can be claimed or transferred) as two visible, directly selectable choices with an apparent selection. Require an explicit choice each time.
- **SHR-09** Present Front only (default for every new distribution), Front and back, and Front, back and stats (only with stats) consistently. Preserve exact permitted preview, independent Details image access, withheld content protection, permanent reveals, explicit confirmation, changed-source review and duplicate-safe retry.
- **SHR-10** Mark inactive recipients consistently and preserve eligibility. Default to the selected collection or the explicit drop destination. Label Group separately from its pile selection. Deliver personal shares to Unsorted.
- **SHR-11** Remove Removed cards, all shared-card recovery actions, application restoration operations and recovery promises. Previously removed instances remain unrestorable. Internal history may remain.
- **SHR-12** Confirm DM removal/withdrawal and player removal of personal Inventory with card, destination and irreversible consequence. Update counts and indicators. Preserve other copies and allow a fresh distribution from the prepared card.

### Application-wide interactions

- **UX-01** In both interfaces, dismiss action menus on outside click/tap, Escape (restore trigger focus), trigger toggle, action selection or opening another menu. Allow one independent menu at a time. Outside actions work on the first interaction. Preserve keyboard and touch operation. Exclude dialogs, content disclosures, readers and persistent panels.
- **UX-02** Keep Flip fixed at the same top-right position on both faces regardless of other controls. Repeated activation requires no pointer movement. Preserve animation and disclosure.
- **UX-03** Compact icon controls for Hide/Show text, Details and Flip have accessible names, tooltips, usable tablet targets and contrast over light and dark art. Reduce visible artwork obstruction and avoid covering titles, quotes, back text or stats. Preserve conditional Details, independent viewer state, event isolation from selection, expansion, dragging and movement, canonical geometry, typography and capacity. Check placement on real cards.
- **UX-04** Apply to all full cards across Library, Write, Prepare, Play, Share, previews, player collections and expanded views. Leave thumbnails and catalogue rows unchanged.

Excluded are enhanced success notifications, device naming/activity redesign, bulk sharing, changes to ownership or player permissions, physical card redesign, campaign source edits and changes to Writing, session or backup recovery.

## Card lifecycle, Markdown synchronization and Share — approved 2026-12-15

Read together with Share and card usability above. These requirements supersede conflicting earlier rules for frozen whole-card sessions, manual replacement, Draft/status presentation, immutable distributed content and SHR-07 exact-revision counting. All other SHR and UX requirements continue. Updating existing copies is distinct from bulk new distribution, which stays excluded. See the implementation plan for increment delivery and the verification record for assessment.

### One card per identity

- **CARD-01** A persistent campaign card identity survives edits, renames and reimport across sessions. Different narrative versions require separate cards. Preserve existing associations. Equal titles never establish identity.
- **CARD-02** Use card/document, Create, Save, Delete, Edit and In session in ordinary workflows. Remove Draft terminology, approval and replacement actions and routine revision numbers. Technical information may remain in advanced Details.
- **CARD-03** Remove Draft, Current and Superseded status choices and workflow effects. Preserve compatible existing Markdown metadata on import/export. No canon management, archiving or user-managed version history.

### Markdown as primary authoring environment

- **MD-01–03** One primary Refresh Markdown action reads configured files and refreshes the Library. Retain the last good capture on failure and explain errors. Discover new documents without overwriting existing cards. Summarize counts and provide Review changes, searchable Markdown changes and Issues views with New, Markdown changed, Both changed, File missing and Conflict indicators. Leave unchanged cards uncluttered.
- **MD-04–06** Update from Markdown in place without deletion. Compare changed fields visibly, including removals and long text. Show preserved data and affected sessions. Apply title, compatible type, summary, quote, tags, body and back text. Preserve additional metadata safeguards, identity, artwork, Details image, structured stats, membership, notes, arrangements and existing shared copies. Record accepted synchronization state.
- **MD-07–08** Compare Markdown-managed fields on each side against the last accepted state. Application-only changes stay local. Offer direct import for external-only changes and recognize agreement. Divergent concurrent changes require document-level Use Markdown, Keep my card or Cancel. Keeping acknowledges the current file, preserves local content and detects subsequent changes without repeating the acknowledged difference.
- **MD-09** Explicit multi-selection and Select all safe updates exclude unresolved conflicts from automatic selection. Confirm affected cards and session count. Report individual results. Each failed update leaves its card unchanged. Never silently skip or overwrite conflicting work.
- **MD-10–11** Missing files leave cards usable. Recognize moves by unambiguous stable identity. Surface ambiguous identities for resolution. Never infer identity from names or titles. Preserve explicit export, recognize matching exports and never write campaign files during refresh or import.

### Saving and live membership

- **SAVE-01–03** Keep automatic saving with Saving, Saved and Save failed feedback. Preserve stale-write, campaign, upload, delayed-response and unsaved-edit protections. Safely finish pending edits or require resolution before comparison. Changed capture or saved card invalidates review. No manual publication step.
- **SESSION-01–03** Each associated session, including active Play, uses the latest saved Library content automatically after saves and imports. Include document, metadata, back, artwork, Details and stats. Preserve membership, order, preparation notes, valid Scene links and active Scene, tabletop, Used, piles, Play notes and historical records.
- **SESSION-04–06** Remove revision and approval management from Prepare. Adding an existing member offers navigation without duplication or movement. Removing membership affects only that session, with existing relationship and note safeguards.
- **SESSION-07–08** Save incomplete content and show the latest saved data with clear issues and readable fallback. Never silently show an older revision. Block ineligible new sharing. Identify affected sessions and relationships and require confirmation before destructive type changes.

### Independent shared copies

- **SHARE-01–02** Distribute current Library content via the session. Subsequent edits never propagate automatically to copies. SHR-07 counts all active copies of the logical card across sessions by current recipient. Show outdated quantities and individual states based on meaningful shareable content. Ignore revision churn and document-only changes.
- **SHARE-03–04** Let the DM review and explicitly update one, selected or all eligible outdated copies, or cancel. Preserve instance identity, recipient, ownership, mode, pile, order, permissions and lifecycle history. Never duplicate, reclaim or redistribute during update.
- **SHARE-05–07** Preview the exact permitted content for each recipient. Preserve existing disclosure and independent Details image access. Never expose withheld or newly introduced stats without explicit reveal. Require new review after material concurrent changes including transfer or removal. Exclude terminal copies from counts and updates permanently.

### Deletion, history and portability

- **DELETE-01** Show dependencies and confirm Library deletion before removing associated memberships. Retain independent shared copies, external files and historical records. Remaining Markdown is discoverable for reimport.
- **REC-01–03** Preserve historical notes, exports, backups and existing recovery archives. Export self-contained session content independent of live files. Link unambiguous existing whole-card associations to live cards. Preserve unmatched or ambiguous content and flag it for resolution. Imported archives retain their content until safe association. Never silently match by name or lose existing content in transition. Older same-campaign copies without reliable import evidence remain independent even when identities match. Offer explicit linking after review.

Acceptance journeys include reviewing and importing multiple files once across all sessions, editing during Play without changing placement, explicitly correcting selected player copies under existing permissions, and using a separate card for a narrative variant. Automatic file watching, external writes, automatic overwrites, automatic conflict merging and automatic shared updates are excluded.

## Library UI clarity — approved 2026-12-17

These requirements supersede the Library reader's inline destination caption, separate session-switch action and generic Details disclosure. Existing campaign isolation, preparation eligibility and explicit Markdown synchronization rules still apply.

- **LIB-UI-01** Use a compact search field grouped with the type filter. Visually distinguish the search controls from Refresh Markdown and Review changes. Keep both groups usable on narrow screens.
- **LIB-UI-02** After a successful refresh, highlight Review changes with a visible cue that does not rely on color when the selected campaign has entries in either Markdown changes or Issues. Evaluate the campaign independently of the current search and filters. Opening the review alone does not clear the cue. Clear it when a later successful check finds neither changes nor issues, or when switching campaigns.
- **LIB-UI-03** Remove the Destination caption and Choose another session action. Switch sessions through Current session in the header without losing the open document or search. With no session selected, keep Add to session… as the entry point to select or create a session, then add explicitly.
- **LIB-UI-04** Show a distinct Preparation blocked warning alongside the disabled Add action, explaining the reason and exposing the relevant action. Remove the generic Details disclosure. Keep actionable validation messages and inspection of conflicting source files available from the warning.
- **LIB-UI-05** Put Document outline and Expand all in a top-right overflow menu in Library Document mode for captured Markdown and saved documents. Preserve outline navigation, section focus and keyboard access. Write and Prepare keep their existing document controls.
- **LIB-UI-06** Open Manage campaign as one dialog in Library, Write and Prepare. Show Source rules and Register a campaign within that dialog. Stack display name and folder path fields, provide Cancel and Register actions, and show failures inline while retaining field values. Return to campaign management after successful registration and show the selected campaign.

This increment includes cleanup of code made unused by these changes. External file watching, changes to preparation eligibility, and changes to registration or synchronization semantics are outside scope.

## Prepare UI clarity — approved requirements — 2026-12-17

The owner approved these requirements and authorized architecture design. They supersede conflicting Prepare presentation requirements, including LIB-UI-05's preservation of Prepare's inline document controls. Existing session persistence, live Library content, recovery, Scene associations and Play behavior remain authoritative.

- **PREP-UI-01** Move editing of the current session title and objective from the notes panel into the session chooser alongside session creation. Preserve saved values, autosave, failure recovery and guarded session switching. Notes contains session and selected-item notes only.
- **PREP-UI-02** Use one Document / Card / Scene planning presentation selector in Prepare. Offer Scene planning only for eligible Scenes and Card only when card content is available. Replace the overlapping Read and Card/Document controls. Preserve related-card inspection and return to Scene planning.
- **PREP-UI-03** In Prepare Document mode, put Document outline and Expand all in the reader's top-right overflow menu, matching Library. Preserve section controls, outline navigation, focus and keyboard access.
- **PREP-UI-04** Remove Prepare's expandable provenance/metadata block and separate Card back text disclosure above the reader. Preserve underlying provenance, stored content, actionable incomplete/missing-card warnings, and complete back text on the card and in Details.
- **PREP-UI-05** Explain independent retained content as a saved session copy that does not receive Library edits. When a possible match exists, offer Review Library link with the candidate and consequences before explicit confirmation. Explain that linking follows saved Library edits and that deleting the linked Library card removes the session item and its notes. Keep missing-card and incomplete-content warnings distinct; never silently associate content.
- **PREP-UI-06** Remove the Prepare toolbar Notes button, the left-column Library and Session notes shortcuts, and any remaining right-hand contextual Library shortcut. Retain the top-level Add material entry, global Library navigation, View access to session notes and Session/Selected item note tabs.
- **PREP-UI-07** Remove the main overflow menu's Sessions / New session and Session details entries and the redundant details display. Keep the session-title chooser as the session-management entry point, plus campaign management and session export.
- **PREP-UI-08** Carry Library's compact search/type grouping and independently usable scrolling into Prepare, including narrow layouts. Preserve current Prepare filtering, preparation order and selection semantics. Markdown refresh/review remains a Library responsibility.
- **PREP-UI-09** Remove code made unused by these changes after tracing shared consumers. Preserve reachable Play controls, shared readers, save/navigation guards, recovery, import/export and session admission safeguards. No backend/schema change, new dependency or campaign-content edit is required by these requirements.

Acceptance must demonstrate session editing from the chooser and persistence after reload; the conditional single presentation selector; related-card inspection and return; reader-menu navigation, expansion and keyboard dismissal; absence of removed controls; retained note access; explicit independent-copy linking and distinct failure warnings; usable desktop/tablet/narrow scrolling and filters; and preservation of Play, recovery and guarded navigation. Implementation and formal verification require the workflow's subsequent phase approvals.

## AI access and spending

### R13 — Permitted context and private exclusions

Assisted creation may send relevant campaign passages, DM instructions, and selected session notes to an external AI provider. The DM can exclude private notes; excluded notes must remain outside AI requests.

Acceptance:

- Excluded notes are absent from outgoing AI context.
- Assistance uses the applicable campaign and session context without treating all stored notes as implicitly shareable.

The creative co-author initially targets OpenAI ChatGPT plan access as specified below. Model availability, account eligibility, and associated data handling terms remain to be verified before live integration; separately billed API access is not enabled by that choice.

### R14 — Explicit generation and spending controls

Each generation requires an explicit action. There is no background generation. Usage is visible where available, and a configurable spending limit constrains generation. Reaching the limit or losing AI access leaves existing preparation and play usable.

Acceptance:

- No generation starts solely because content is opened, edited, or refreshed.
- Generation is blocked when the configured spending limit is reached.
- Usage display distinguishes available usage information from estimates or unavailable information.
- AI failure or spending limits do not remove access to existing material or manual recording.

Provider accounting capabilities, limit enforcement semantics, and the actual budget require resolution before this requirement can be finalized for implementation.

For the accepted subscription-first co-author, distinguish plan allowance from separately billed API spending. Use existing ChatGPT Plus allowance where supported, with no automatic paid fallback or app-initiated credit purchase. If access or allowance is unavailable, preserve manual work and explain the limitation. A paid API path requires explicit owner enablement and a configured budget before use; API cost estimates must not be represented as subscription-allowance measurements.

### R15 — Campaign registration and isolation

The DM can register multiple independent campaign directories and switch the selected campaign. Selection does not merge sources, drafts, sessions, classifications, or playthrough records. A campaign does not require Sea Witch's folder structure or terminology.

Acceptance:

- Register two differently structured campaign directories and switch between them.
- Each campaign retains its own sources, authority assignments, prepared sessions, drafts, and journal records.
- Search and AI context are scoped to the selected campaign; campaign switching cannot silently apply an outstanding save or generation result to another campaign.
- Selecting or reopening a campaign does not rewrite its Markdown.

Supporting multiple concurrent groups or playthroughs of one campaign is not established by this requirement and remains deferred.

## Creative co-author — accepted requirements — 2026-10-19

Status: The owner approved these requirements and authorized architecture work in the current conversation. This records product decisions, not authorization to plan or implement. Architecture proposals belong in `implementation-plan.md` and require separate approval.

### Goal and scope

Build first for the owner's campaigns. Provide an ongoing creative collaboration grounded in campaign material, rather than only single-request session gap filling. Measure usefulness through preparation effort, creative continuity, repeated explanation, correction effort, and usability of the prepared result. No numerical time-saving target has been established.

Initial topic guidance covers world/lore, characters/factions, and scenes/adventures. Retain the existing small content-type vocabulary, optional templates, ordinary Markdown links, and per-prepared-item notes before introducing structured relationships. Enemies need not become a separate type from NPCs, nor weapons a separate type from items merely to support this scope.

### Observable requirements

- **CW1 — Saved conversations:** Save and resume campaign-scoped topic conversations across application restart. Campaign switching and late generation/save results must not mix conversations, sources, decisions, drafts, or guidance between campaigns.
- **CW2 — Approved topic guidance:** Apply approved guidance appropriate to the creative topic. AI-proposed guidance changes have no effect until explicitly approved. Keep creative instructions distinct from facts about the campaign.
- **CW3 — Explicit decisions:** The DM can explicitly accept, edit, and supersede campaign decisions independently of document completion. Accepted decisions become available to subsequent relevant conversations before Markdown export. Suggestions and unaccepted brainstorms do not acquire authority through inclusion in conversation history.
- **CW4 — Visible authority conflicts:** Distinguish source material, accepted decisions, drafts, and proposals. Show identified contradictions without automatically choosing a winner. The DM may explicitly approve a decision overriding an identified source passage for future assistance, pending manual repository incorporation. Preserve the original source and resolution; do not infer that an entire document is overridden. Automated detection does not guarantee exhaustive consistency.
- **CW5 — Inspectable context:** Show the sources, decisions, drafts, and topic guidance selected for a request and allow adjustment. Excluded material must remain outside outgoing requests, including automatically selected derived context. Expose context limitations rather than silently representing partial context as complete campaign knowledge. Existing R13 privacy constraints apply.
- **CW6 — Reviewable drafts:** Create, manually edit, and explicitly request AI revision of Markdown drafts. Distinguish invented additions from source-supported claims and retain references to supporting material. Export selected finished content for manual incorporation into the campaign repository; no campaign-file writes are included.
- **CW7 — Separate approvals:** Session approval, campaign-decision acceptance, guidance approval, and finished-document export are distinct actions. None automatically performs another or establishes whole-draft canon authority.
- **CW8 — Preparation integration:** Add a session-approved draft version as a frozen prepared item before export. Later draft edits do not silently change the prepared copy. Retain the existing prepared-item notes and session behavior.
- **CW9 — Revision traceability:** Preserve superseded decisions and their origins. Make conversation and supporting-material origins inspectable for decisions and drafts. Flag potentially affected drafts for review without automatically rewriting them or claiming exhaustive impact detection.
- **CW10 — Persistence and failures:** Preserve saved conversations, decisions, guidance, and drafts across restart and generation failure. Existing preparation and manual work remain usable when AI is unavailable. Generation requires an explicit action; R14 usage visibility and spending constraints remain mandatory.
- **CW11 — Creative-work recovery:** Include a portable Writing archive and tested restoration covering conversations, decisions, guidance, drafts, and retained source evidence. Validate before import and restore to a separate recovered workspace without overwriting or merging existing work. Preserve internal relationships and historical approvals; recovered material influences new conversations only after explicit selection. Source-folder attachment and sign-in are separate actions. Exclude credentials; restoration must not reset spending records. This is distinct from finished-document export and existing prepared-session archives.

Accepted access/export refinements: prioritize minimal additional spending by using the owner's existing ChatGPT Plus allowance where supported. This supersedes the earlier API-credentials-first choice. Separately billed API use remains disabled unless explicitly enabled. Ordinary document export downloads one selected finished draft as Markdown, preserving authored text and warning about nonportable links. Existing ChatGPT conversations are not presumed available through sign-in.

Acceptance is assessed against these observable behaviors; a source reference establishes traceability, not proof that a generated claim is correct.

### Sea Witch pilot acceptance scenario

Use one real Sea Witch preparation task, with its exact subject selected before pilot execution:

1. Resume a creative conversation with selected campaign material and approved topic guidance.
2. Brainstorm, refine, and explicitly accept a campaign decision.
3. Open a related conversation and demonstrate that the accepted decision can inform it.
4. Revise the decision, preserve its history, and expose potentially affected drafts for review. Exercise explicit resolution of a conflict with a selected source passage.
5. Produce and manually edit a Markdown draft with inspectable context and traceable references.
6. Approve the draft version for session use and add a frozen prepared copy before export. Demonstrate that subsequent draft edits leave that copy intact.
7. Export the finished draft for manual repository incorporation. Export does not change sources or silently accept decisions.
8. Confirm persistence after restart, exclusion of private context, campaign isolation, and preservation of work after failed generation.

Evaluate the creative result with the owner. Campaign independence also needs a differently structured fixture; Sea Witch terminology must not become application behavior. This pilot does not require the broader Agelus/playthrough scenario below or complete journal functionality.

### Exclusions and unresolved decisions

The first co-author scope excludes direct campaign-file editing, images/image generation, spatial card layouts, structured inventories, battle simulation, autonomous campaign-wide editing, and networked player sharing. Direct Markdown source authoring remains a longer-term direction, separately designed and authorized. Existing non-AI preparation and reading remain supported.

OpenAI subscription access is selected subject to eligibility and integration verification. Manual writing/cards take priority; subscription feasibility remains a prerequisite before building the full AI workflow, not the next development increment. Verify sign-in, model availability, and additional-credit controls before co-author implementation; return to the owner if this route cannot meet the spending constraint. Model choice, acceptable data handling, precise allowance/usage behavior, detailed context selection, archive format/validation details, and the exact pilot task remain unresolved before affected implementation. No numerical paid budget has been approved. No existing discovery records or comprehensive source-authority system may be presumed implemented. Full conversation/decision recovery belongs to the accepted Writing archive scope and is not supplied by existing prepared-session archives.

## SBCE-P1 — capability-contract harness pilot — approved 2026-11-13

This section records approved **development-method requirements**, not new Campaign Workbench application functionality. Scope: the existing Writing Save Draft operation only. Preserve all existing behaviour and previous accepted decisions.

- **CC1:** Identify one coherent business capability and responsibility per contract.
- **CC2:** Specify observable behaviour, errors and invariants, not implementation mechanics.
- **CC3:** A contract governs approved current behaviour within its explicit scope, subordinate to accepted product intent and architecture.
- **CC4:** Use stable behaviour identifiers traceable to verification evidence.
- **CC5:** Preserve accepted requirements and their provenance when extracting a contract.
- **CC6:** Identify conflicting documentation, contracts, code or tests; do not silently reconcile contradictions.
- **CC7:** Discover a contract from the owning capability without reconstructing historical plans.
- **CC8:** Preserve the six development phases and human approval gates.
- **CC9:** Reuse existing stack, testing tools and architectural conventions.
- **CC10:** Prefer deterministic contract completeness and test-trace checks where practical.
- **CC11:** Keep contracts concise; avoid duplicating implementation and architectural history.

In scope: revisioned Save Draft, campaign isolation and durability, incomplete content and limits, artwork actions, failure/retry/navigation and delayed-save handling, and mapping to existing tests. Excluded: new product behaviour, draft create/delete/export/approval, application refactors, dependency and framework changes, or roll-out to other capabilities. Approved architecture is recorded in `docs/implementation-plan.md`; pilot evaluation in `docs/sbce-p1-evaluation.md`.

## Earlier references

- <a id="increment-3--typed-cards-campaign-organization-and-reading"></a> [Increment 3 — Typed cards, campaign organization, and reading](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/product-specification.md#increment-3--typed-cards-campaign-organization-and-reading)
- <a id="initial-exclusions"></a> [Initial exclusions](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/product-specification.md#initial-exclusions)
- <a id="play-workspace-discovery--accepted-owner-decisions--2026-10-22"></a> [Play workspace discovery — accepted owner decisions — 2026-10-22](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/product-specification.md#play-workspace-discovery--accepted-owner-decisions--2026-10-22)
- <a id="r12--local-laptop-operation-and-offline-play"></a> [R12 — Local laptop operation and offline play](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/product-specification.md#r12--local-laptop-operation-and-offline-play)
