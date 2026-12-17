# Verification evidence

Use this page for scoped formal assessments and remaining limits. Developer checks are recorded in the [implementation plan](implementation-plan.md). The [decision record](history/README.md) links to full prior results, including failed candidates and corrective re-verification.

## Documentation cleanup — formal assessment

**PASS within the approved documentation scope.** The cleanup changed Markdown under `docs/`. Full earlier decisions and evidence resolve at the pinned Git revision, and inbound links to moved sections resolve through the retained reference anchors. C9 planning, developer checks and formal evidence, and the two uncommitted enemy-catalogue path edits were preserved verbatim. The current roadmap, C9 acceptance status and later Share requirements remain distinguishable from historical records.

Read the linked records by task area. The three main entry points are about 85% shorter by word count. Actual agent resource use was not measured. Link checks found no new broken links. The older README snapshot still refers to an external Sea Witch assessment that is absent locally. Application checks were outside this documentation assessment. Owner acceptance remains open.

## Known limits and open acceptance

- The owner accepted C9, C10, C11, C12, C13 and C14.
- The existing Write Chromium journey fails at `frontend/e2e/writing.spec.ts:23` because the Markdown body has viewport ratio zero after document creation. At a taller viewport a developer rerun reached a later assertion expecting summary text on the physical front, which now shows title and optional quote. The formal baseline stopped at the viewport assertion.
- Selected Chromium tests use synthetic campaign data and emulated touch. They do not establish physical-tablet or Safari behavior, exhaustive accessibility, real campaign migration, or full concurrency/performance coverage. Owner acceptance remains separate from automated evidence.
- C9 logged image response errors also observed during C8. The request origin is unconfirmed. Existing production budget and CommonJS warnings are recorded in developer checks.

## C14 Full-card controls — formal assessment — 2026-12-17

**PASS within the focused UX-02–04 assessment.** The owner accepted C14 based on this formal assessment.

- Chromium measured the same 44 × 44 CSS-pixel Flip target on both faces and activated it repeatedly without moving the pointer or changing touch coordinates. Keyboard checks covered names, focus, tooltips and Details dismissal. The face kept its animation, including reduced-motion handling, and controls remained independent of selection, expansion and movement.
- Geometry checks covered narrow full cards and dense overflow. The bundled Archmage exercised the stats and disclosure paths. Temporary copies of the Lantern Eel Tavern and Tideheart Compass retained canonical front and back content and control clearance on dark and light test backgrounds. The separate renderer fixture passed all four checks against layouts emitted by the backend.
- Thirteen focused Chromium journeys passed after the session restart, including C12 browsing, C13 menus, player touch, Details images, disclosure, direct drag and Play pile alignment. All 158 frontend unit tests passed on the recovered workspace. The earlier formal backend run passed 83 tests in 12 suites, including geometry, Sharing, Gateway and architecture. The broader production Chromium run yielded partial evidence before the restart. Its final summary was unavailable.
- The focused rerun used the existing backend package and player bundle with the DM served from workspace source. Live OpenAPI matched the generated-client input. The sorted source and test digest was `f7995f5dd00962856f9187b62ad56f4355c8c4d519130db33cb9e58075ec67b4` before and after the rerun. The package and both build digests also matched across the rerun. The recovered generated files and player bundle had different hashes from the earlier production snapshot, so the two runs are recorded separately.

- The broad artwork retry journey initially timed out. A temporary copy of the test confirmed that the image began 11 px below the viewport after reload, outside its lazy-load window. The full journey passed on the recovered candidate after scrolling the card into view. The repository test was left as it was.

Touch was emulated in Chromium. Physical tablets and Safari remain unverified. The isolated backend and database were stopped and the database volume was retained.

## C13 Action menu dismissal — formal assessment — 2026-12-16

**PASS within C13 scope** for UX-01. The owner accepted C13 based on this formal assessment.

The candidate was the working tree over `1fc038f`. The digest of sorted paths and file hashes under `backend/src`, `frontend/src`, `frontend/e2e` and `frontend/player` matched before and after formal verification at `e3053d5aaa1848e101faecd7ff0ee318ac20c51ab43f247b3a4cab837955f892`. The packaged backend, generated-client OpenAPI input and both production frontend builds also matched. Chromium exercised those builds against the isolated backend, whose live OpenAPI matched the generated-client input byte for byte.

- Chromium exercised the Material Write, Prepare and Play menus, the native Play pile popovers, the DM Players action menus, and the shared DM Group and player My Cards pile menus. The focused journeys verified pointer and emulated touch dismissal, keyboard activation and navigation, Escape with trigger focus restoration, trigger toggle, closure on selection, and switching to another menu with one interaction. Escape closed the open menu inside the Players and Play dialogs while leaving the dialog open.
- The first outside interaction navigated to Write, opened the Play pile dialog or the Share filters, or started a Sharing drag, depending on the target. Closing a player or pile child dialog restored the menu trigger, and deleting a player returned focus to the Players dialog's close button.
- The C12 regressions passed for filters, browsing, destination totals, hidden-neighbor order, distribution defaults and confirmation, and player projection. Related Sharing checks covered onboarding, device deletion, copy updates, lifecycle and the approved drag, hold, scroll and cancel gestures. Prepare, Play and Write menu workflows passed the selected workspace regressions.
- All 30 formal Chromium journeys and 92 targeted backend tests in 11 suites passed. Emulated touch was covered in Chromium. Physical tablets and Safari remain unverified. The broader developer run reproduced the documented Write Markdown-body viewport failure at `frontend/e2e/writing.spec.ts:23`.

The isolated application and database were stopped. The database volume was retained.

## C12 Share workspace, filters and distribution — formal assessment — 2026-12-16

**PASS within C12 scope** for SHR-01 and SHR-04–10, including the revised SHR-07, SHARE-01–07 and SCP-R8.1–R8.2. The owner accepted C12 based on this formal assessment.

The candidate was the working tree over `1fc038f`. The digest of sorted paths and file hashes under `backend/src`, `frontend/src`, `frontend/e2e` and `frontend/player` matched before and after the formal run at `d22340826c11ce45c0978c8c03627c4791d98a19afce7e85983bd88dc5c568d7`. The packaged backend, generated-client OpenAPI input, player asset manifest and DM production build also matched. The isolated backend served the same OpenAPI used to generate the Angular client.

- Chromium verified the wider Share workspace at the existing card size, prepared title and type combinations, counts, clear and zero-match reset. It verified that distribution and administration preserve filters, and that session and collection changes reset their respective filters independently. The C11 checks retained scroll position, selection, compact LAN status and both administration launchers.
- Both collection interfaces combined title, type, mode and back disclosure across Unsorted and named piles and signaled active filters when collapsed. Filtered pile cycling and Show all kept browsing local. Reordering by visible card identity preserved the hidden neighbors and authoritative order. Player filtering used authorized front fields, mode and disclosure state, and the LAN listener denied the DM totals endpoint.
- Destination totals included both modes and all piles, independently of filters. Chromium checked changes after distribution, DM transfer and withdrawal, and claim and removal on a paired player device. Inactive recipients and New indicators were exercised. The backend fixture counted a legacy restored instance in destination totals and preserved its C9 and C10 exclusions.
- Distribution checks covered the explicit mode choice, Front only on new review, the conditional stats option, the selected collection and named drop defaults, and personal delivery into Unsorted. The source-change case required a fresh preview and confirmation. Other journeys confirmed exact permitted previews, independent Details, withheld content, duplicate-safe retry and distribution with LAN disabled.
- All 92 targeted backend tests in 11 suites and all 20 Chromium journeys passed. The assessment covered Sharing, Gateway, architecture and C9–C11 regressions, including device deletion and terminal removal. Chromium used synthetic campaigns and emulated touch. Physical tablets and Safari were outside this assessment.

The isolated application and database were stopped. The database volume was retained.

## C11 Share administration and terminal removal — formal assessment — 2026-12-16

**PASS within C11 scope** for SHR-01–03 and SHR-11–12, including the terminal lifecycle behavior in SCP-R7.1–R7.2. The owner accepted C11.

The candidate was the working tree over `1fc038f`. The digest of sorted paths and file hashes under `backend/src`, `frontend/src`, `frontend/e2e` and `frontend/player` matched before and after the checks at `e46ea3bedf2cfd3ac6637df259ecefdc17f6e23db699d68030875fc456ca0383`. The packaged backend, generated-client OpenAPI input and player asset manifest also matched before and after. The isolated backend served the same OpenAPI used to generate the client.

- **Administration and browsing.** Chromium exercised the Players and LAN settings launchers, initial focus, Escape and focus restoration. The compact LAN status stayed visible while scrolling, and the selected campaign, session, collection, title filter and scroll position survived dialog use. DM distribution succeeded while LAN sharing was disabled. The roster journeys exercised adding, renaming, deactivating, reactivating, pairing, managing devices and permanently deleting a player.
- **Device deletion.** Chromium checked player and device identity in confirmation, focus restoration on cancel, retained tablet access after cancel, and count and focus updates after deletion. Backend checks confirmed physical deletion, campaign and player scoping, continued access for a second device, hidden legacy revoked devices and fresh pairing. Deletion serialized behind an in-flight collection read and claim. Requests using the old credential were denied after deletion, and a last-seen write using the previous device record could not recreate it.
- **Terminal lifecycle.** Chromium confirmed player removal from My Cards and DM withdrawal from Group with the card, destination and irreversible consequence. The gesture regression also checked DM Inventory removal. Cancellation preserved the selected copy. Confirmed removal preserved a separate copy and allowed a fresh distribution. The backend retained terminal state and lifecycle history through restart and preserved the original delivery operation without reactivating its copy. Both retired routes returned 404 on the DM and player listeners and were absent from OpenAPI and the generated client. An already-restored fixture stayed visible and remained excluded from C9 counts and C10 updates.
- **Results.** All 204 backend tests in 41 suites and all 16 Sharing Chromium journeys passed. The run covered Gateway admission, the C9 and C10 regressions, and the module and dependency architecture checks. Chromium used synthetic campaigns and emulated touch. Physical tablets and Safari were outside this assessment.

The isolated test services were stopped and the database volume was retained.

## C10 explicit shared-copy updates — formal assessment — 2026-12-16

**PASS within C10 scope** for SHARE-03–07 and SCP-R6.1–R6.4. The owner subsequently accepted C10.

The candidate was the working tree over `1fc038f`. The digest across sorted paths and file hashes in backend/src, frontend/src, frontend/e2e and frontend/player matched before and after the checks at `e2127a4c11bb2be3f718f11878c4736bb3086e4f25031e36ca68dbc8fb95e9d7`. The packaged backend, generated-client API input, and tablet asset manifest also matched before and after. The isolated backend was started from that package and served the same OpenAPI used to generate the Angular client.

- The focused DM Chromium journey verified recipient-specific back disclosure, cancel without mutation, selective and bulk updates, stale confirmation after transfer, and retry after losing a completed response. The updated copies kept their original IDs. The DM also updated a copy from its collection after removing the original session membership.
- Backend verification covered stale saved content, disclosure change, removal and transfer away and back. A rejected selection preserved every snapshot. Concurrent confirmation retries completed safely. Updates preserved recipient, mode, pile, position and lifecycle history. A restored terminal copy and an unproven legacy association remained excluded. Original distribution retry still resolved to the same instance.
- Backend checks verified that updated player reads, layouts, claim and removal responses withheld hidden fields. Continuously revealed stats stayed revealed. Removing stats cleared stats disclosure, and reintroduced stats required an explicit reveal. Details remained readable for a front-only copy. Backend and Chromium checks confirmed independent image refresh, including a Details-only update that left the tablet's cached front artwork unchanged.
- All 60 targeted backend tests in five suites and 17 selected Chromium journeys passed. The wider developer backend run passed 200 of 204 tests. Its four enemy-catalogue failures came from resource packaging still reading `docs/Enemies` after the staged move to `Enemies`. A developer Prepare recovery test timed out when its card menu detached and passed on an unchanged rerun and in formal verification. The server logged image response errors of the kind seen in earlier assessments. The specific request origin was unconfirmed.
- The separate Write baseline passed two journeys and reproduced the known viewport ratio of zero at `frontend/e2e/writing.spec.ts:23`. Chromium used synthetic campaign data and emulated touch.

The test services were stopped and the isolated database volume was retained.

## C9 current Sharing handoff and active copy status — formal assessment — 2026-12-16

**PASS within C9 scope** for SHARE-01–02, the revised SHR-07 and SCP-R5.1–R5.3. The owner subsequently accepted C9.

The candidate was the working tree over `1fc038f`. The digest over sorted paths and file hashes in backend/src, frontend/src, frontend/e2e and frontend/player matched before and after the checks at `fd0ab4c3b88c6229b6f9e68cb159f2b138a23dd7bffd3c643100cfb69ba09014`. The packaged backend, generated-client API input and player manifest also matched before and after. Formal verification reused the isolated servers and builds. The developer checks on this candidate passed 203 backend tests, 158 frontend tests and 33 selected Chromium journeys.

- **Handoff and review.** Preparation checked membership and distribution readiness. The picker and review used the same saved Library projection, including the two image roles. Formal checks passed for incomplete and removed membership, changed image review, disclosure and retry of a completed operation. The picker count path reads only saved shareable fields, image hashes and retained Sharing evidence. The picker endpoint is DM-only.
- **Counts and comparison.** The formal Chromium journey inspected the same logical card from two sessions, confirmed Group and personal recipient quantities, and checked that edits to the document do not make copies outdated. A changed quote made both copies outdated while previously delivered content stayed frozen. Transfer reassigned the count, removal reduced it, and the final indicator disappeared. Backend checks independently changed each shareable field and both image roles and covered same-title cards, campaign isolation, restart and predecessor evidence. Confirmed legacy matches with missing image comparison evidence count with unknown status.
- **Results.** All 53 targeted backend tests in the architecture, session Library and Sharing suites passed with zero failures or skips. All 21 selected formal Chromium journeys passed, including authored and restored content, disclosure, retry, claim, transfer and removal. The server logged image response errors of the kind previously observed on C8. The request origin was unconfirmed. Chromium used synthetic campaign data and emulated touch.
- **Known Write baseline.** In a separate run, two Write journeys passed and the established `frontend/e2e/writing.spec.ts:23` assertion failed with viewport ratio zero for the Markdown body after document creation. That journey stopped before its later assertions.

The isolated application and database were stopped and the Compose test volume was retained. C9 uses the existing database schema. Copy updates are scheduled for C10.

## Earlier assessment checkpoints

| Increment | Result and follow-up |
| --- | --- |
| C8 | Scoped pass for live membership and approval retirement. 59/60 selected Chromium journeys passed; the known Write viewport assertion failed. |
| C7 | Scoped pass on repeat assessment after correcting the initial Play pile layout failure. Archive and V35 preservation checks used isolated synthetic data. |
| C6 | Scoped pass for confirmed deletion and consequential type changes. The broader Chromium run reproduced the Write baseline failure. |
| C1–C5 | Scoped assessments cover synchronization, individual and bulk updates and live Prepare and Play. C2 passed targeted re-verification after V-C2-01. |
| EN and PD1 | Scoped passes for enemy catalogue import, independent stats visibility and permanent player deletion. |
| Earlier card, Play and LAN Sharing increments | Consult the dated assessments for exact scope, candidate failures, corrections and browser or owner-acceptance limits. |

## Earlier references

- <a id="p4r--contextual-relationship-suggestions--2026-10-23"></a> [p4r  contextual relationship suggestions  2026 10 23](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#p4r--contextual-relationship-suggestions--2026-10-23)
- <a id="p5--playnotes-context-safety-and-archives--2026-10-24"></a> [P5 — PlayNotes, context safety and archives — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#p5--playnotes-context-safety-and-archives--2026-10-24)
- <a id="p6--cross-session-resource-and-scene-history--2026-10-24"></a> [P6 — Cross-session resource and Scene history — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#p6--cross-session-resource-and-scene-history--2026-10-24)
- <a id="p8--integrated-developer-handover--2026-10-24"></a> [P8 — Integrated developer handover — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#p8--integrated-developer-handover--2026-10-24)
- <a id="t1--backend-tabletop-placements-commands-and-archives--2026-10-24"></a> [T1 — Backend tabletop placements, commands and archives — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#t1--backend-tabletop-placements-commands-and-archives--2026-10-24)
- <a id="t2--integrated-tabletop-ui-and-runtime-save-lifecycle--2026-10-24"></a> [T2 — Integrated tabletop UI and runtime save lifecycle — 2026-10-24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#t2--integrated-tabletop-ui-and-runtime-save-lifecycle--2026-10-24)
- <a id="uw6--unified-workspace-integration-and-final-handover--2026-10-23"></a> [uw6  unified workspace integration and final handover  2026 10 23](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#uw6--unified-workspace-integration-and-final-handover--2026-10-23)
- <a id="ux-c6--legacy-direct-add-retirement--2026-10-24"></a> [ux c6  legacy direct add retirement  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#ux-c6--legacy-direct-add-retirement--2026-10-24)
- <a id="ux-c7--authored-link-identity-reconciliation--2026-10-24"></a> [ux c7  authored link identity reconciliation  2026 10 24](https://github.com/oldzkoolgamerz2901/campaign-workbench/blob/1fc038f90d2879090cc75c5733f97c5d49af34e6/docs/verification.md#ux-c7--authored-link-identity-reconciliation--2026-10-24)
