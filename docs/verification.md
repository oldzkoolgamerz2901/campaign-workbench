# Verification evidence

Use this page for scoped formal assessments and remaining limits. Developer checks are recorded in the [implementation plan](implementation-plan.md). The [decision record](history/README.md) links to full prior results, including failed candidates and corrective re-verification.

## Documentation cleanup — formal assessment

**PASS within the approved documentation scope.** The cleanup changed Markdown under `docs/`. Full earlier decisions and evidence resolve at the pinned Git revision, and inbound links to moved sections resolve through the retained reference anchors. C9 planning, developer checks and formal evidence, and the two uncommitted enemy-catalogue path edits were preserved verbatim. The current roadmap, C9 acceptance status and later Share requirements remain distinguishable from historical records.

Read the linked records by task area. The three main entry points are about 85% shorter by word count. Actual agent resource use was not measured. Link checks found no new broken links. The older README snapshot still refers to an external Sea Witch assessment that is absent locally. Application checks were outside this documentation assessment. Owner acceptance remains open.

## Prepare UI clarity P1 — formal assessment — 2026-12-17

**Scoped functional acceptance checks pass, with intermittent recovery evidence retained; owner acceptance remains open.** Assessment covers PREP-UI-01–09. The full formal Chromium run passed 24 of 26 journeys. Two failed: the cancel-departure recovery journey lost the expected table-retry action after a held reload, and the portable preparation journey timed out during Add after an unusually long 12.9-minute elapsed pause. Both passed twice in unchanged focused re-verification (four passes). This is passing evidence for every selected journey, not a clean uninterrupted 26-pass run. The cause of the intermittent recovery finding remains unconfirmed and is a remaining risk.

- **Prepare:** chooser title/objective editing survives reload, closing retains edits, failed saves retain data and retry, and cancelled navigation preserves context. The single conditional Document/Card/Scene planning selector, related-card inspection/return and invalidated-mode fallback passed. Removed metadata/back disclosures and shortcuts are absent in Prepare; notes remain available through View and note tabs.
- **Reader/card:** shared menu outline navigation, section focus, expansion, keyboard opening/Escape focus restoration and first-click outside actions passed. Complete long back text remains in Details; short backs remain readable on the card. Play retains its direct reader expansion and supporting-panel controls.
- **Continuity:** independent-copy review, explicit cancellation/confirmation of linking, live updates, Scene associations, guarded late operations, delayed Add destination, portable recovery and Prepare/Play continuity passed selected journeys. Unit checks distinguish independent copies with/without candidates, unavailable Library content and incomplete content. No provenance, archive or membership data was removed by the UI cleanup.
- **Layout:** the focused journey verifies independent reader/notes scrolling, search and absence of page-width overflow at 1440, 1280, 768 and 390 CSS pixels. Existing workflow journeys retain keyboard and responsive scrolling checks. Evidence uses synthetic campaigns and Chromium; physical tablets and Safari remain unverified.
- **Stable candidate:** all 168 frontend unit tests passed again during formal assessment. The DM production build, runtime/dependency version agreement and whitespace checks passed in developer checks and were inspected for this assessment. Existing size-budget and CommonJS warnings remain. Frontend source SHA-256 before/after formal assessment was `68cb80cf5492c562f16f67e0e80aa0d3f94a2a95068d456d9103f90e95e994bf`. Application sources and test inputs were unchanged during formal runs. Backend/player code was outside P1 changes; their separate suites/builds were not rerun.

Evidence is retained locally under `/private/tmp/prepare-p1-formal-results`, `/private/tmp/prepare-p1-reverification-results`, and the corresponding logs, plus `/private/tmp/prepare-p1-formal-unit.log`. Earlier temporary runtime/log files were cleared between work periods; the retained developer and formal runs above were repeated afterward. No campaign repository content, schema, dependencies, commits or publication changed as part of P1.

## Inventory return eligibility — formal assessment — 2026-12-17

**Scoped acceptance checks pass, with an intermittent Gateway timing finding retained; owner acceptance remains open.** Players can return any active Inventory instance they currently own, including direct DM gifts, DM transfers and personal claims. Sharing's common eligibility query supplies both the visible action and return enforcement. It retains campaign, owner, ACTIVE and INVENTORY predicates. Authentication still acquires the campaign lock, and the unchanged lifecycle transition preserves identity, content and disclosure, repairs the departing pile and places the instance in Group Unsorted. No API shape, schema or frontend behavior changed.

- **Backend:** all 36 SharingDistributionIntegrationTest checks passed in both formal runs, including gifts/claims/transfers with hidden and revealed backs, exact retained-content comparison, personal pile-cover repair, reclaim, excluded Handouts/removed cards, credential/campaign/owner rejection, repeated/stale return and five competing return/DM-transfer trials. The initial combined run passed 43 of 44 checks: GatewayIntegrationTest's existing held-request probe did not enter within its three-second limit (line 172). A complete unchanged rerun without concurrent browser work passed all 44 checks across both suites. The timing failure's cause remains unconfirmed; its evidence is retained rather than treating the initial run as clean.
- **Player/browser:** all six Sharing gesture/lifecycle Chromium journeys passed formally, including a direct gift and a transferred Inventory card returned through the existing menu, confirmation while remaining in My Cards, same-instance Group Unsorted placement and subsequent Claim availability. Existing claimed-card return/reclaim, modal/pile controls, terminal removal, reconnect and competing claim journeys also passed. Synthetic campaigns and emulated touch were used; physical tablets and Safari remain unverified.
- **Stable candidate:** all 168 frontend unit tests passed again formally. Inspected passing developer player production build, JBR 25.0.3 backend build, runtime/dependency agreement and whitespace checks. Combined source/test/player-assets/backend-jar SHA-256 stayed `189dc014369a6fd1bba75fcd517ec24be677f275a414e66503a9725564baaa0c` before/after formal verification. No application or test corrections were made during formal verification. This assessment establishes scoped behavior and sampled concurrency, not exhaustive concurrency coverage.

Local evidence: `/private/tmp/inventory-return-formal-backend.log`, `/private/tmp/inventory-return-formal-initial-backend/`, `/private/tmp/inventory-return-formal-reverification.log`, `/private/tmp/inventory-return-formal-browser.log`, `/private/tmp/inventory-return-formal-results/`, `/private/tmp/inventory-return-formal-unit.log`, and the before/after digests and hash script with the same prefix. Developer logs retain the expected pre-change eligibility failures and the initial gateway-port conflict resolved by isolating the test gateway on 18081. The existing development app was left running and needs a backend restart to serve this change. No campaign repository content, schema, dependencies, commits or publication changed as part of this increment.

## Known limits and open acceptance

- The owner accepted C9, C10, C11, C12, C13 and C14.
- The earlier Write Chromium baseline failed at the Markdown-body viewport assertion after document creation. W1's updated layout and authoring journey pass that assertion; front summary is now explicitly approved and verified. Earlier assessment records retain their original failures.
- Selected Chromium tests use synthetic campaign data and emulated touch. They do not establish physical-tablet or Safari behavior, exhaustive accessibility, real campaign migration, or full concurrency/performance coverage. Owner acceptance remains separate from automated evidence.
- C9 logged image response errors also observed during C8. The request origin is unconfirmed. Existing production budget and CommonJS warnings are recorded in developer checks.

## Write simplification W1 — corrected formal assessment — 2026-12-17

**PASS within approved WRITE-01–11 and recovery/export scope; owner acceptance remains open.** All 206 backend tests in 41 suites passed under the documented JBR 25.0.3 baseline. All 160 frontend unit tests passed on the corrected candidate. Both production builds, runtime version agreement, live OpenAPI/client-input agreement and whitespace checks passed. Regenerated clients retain Library preparationIssues and player returnableCardIds.

The broad Chromium run covered 66 journeys: 64 passed and two failed because their mouse/touch coordinates still targeted the removed Close details button. Following owner authorization, only those tests changed to outside-Details gestures. Both passed separate developer and formal runs with application code and builds unchanged. These results establish all 66 journeys across the full run and focused re-verification, not a single uninterrupted 66-pass run. The two test-only failures are superseded by their passing re-verification; the initial application finding remains preserved below.

- **Write:** immediate compact preview, Card-only quote/back/stats and retained summary editing, independent Markdown body, save/failure/conflict guards, desktop/tablet/phone layout, session admission of a long-summary card, full summary save/reload/export and retained export history. The previous Markdown-body viewport assertion passes. Recovery, enemy stats loading and supported Library/session navigation retain their checks. Removed features have no remaining code references; shared document/reference readers remain in their supported consumers.
- **Cards and disclosure:** fixed geometry and fonts, bounded front summary without length-fit warnings, front-only player summary with hidden back/stats preserved, complete literal back reading, omitted Details metadata, uncropped additional image after text/stats, mouse/touch outside dismissal, Escape and focus restoration. Player nested Details leaves zoom open. Code inspection confirms image ordering; browser image journeys cover reading, retry, disclosure and recovery.
- **Regressions:** Library diagnostics and registration, reader menus, session/recovery continuity, card deletion, Scene consequences, DM Play expansion without a duplicate title, shared/player zoom without its separate title, keyboard/touch controls, drag/selection isolation, piles, copy updates, transfers, Claim/Return to Group, terminal removal and reconnect.

The corrected full-run source/test SHA-256 was `52789a919fcb52abc5f4d267adfd9389db8f35005a045cfb9e9b71fbe0f4acc3`. After the two authorized test-only corrections, the final source/test SHA-256 was `3782da5d536417a8a697200141b0ed81b01cba08650ec2d8c29179c5176e09cd`, unchanged through their formal rerun. Application-only SHA-256 stayed `a598319e328a11553798d5d36bfc147987774d3feecb2d5141d1416540f4f3f1` across the full run and both test-correction runs. Digests include the relevant source trees and generated client; source/test digests include the new Write journey.

Chromium used synthetic campaigns and emulated touch. Physical tablets, Safari and exhaustive accessibility/concurrency remain unverified. DM builds retain size and CommonJS warnings. The isolated backend and smoke database were stopped with the database volume retained; the existing development app was left running. A running pre-W1 backend needs restarting alongside the current frontend to serve layout profile physical-card-5.

## Write simplification W1 — initial formal findings — 2026-12-17

**Initial browser candidate failed; owner authorized corrections.** The run stopped after 20 passes, two failures and one interrupted journey, with 40 journeys not run. Its unchanged source/test tree SHA-256 was `476cc895ff83a6762700b2b8a5ede164ed087e0c22d266de3a4f371c8f62a405`.

- **W1-V1:** Template formatting added leading/trailing display spaces around back text. The illustrated Sharing journey's exact text comparison detected it. The authorized correction uses textContent binding, preserving the saved plain text exactly.
- **W1-V2:** The front-only Sharing browser assertion still expected summary to be withheld, contradicting approved WRITE-09. The authorized correction requires summary while keeping private back/document exclusions.

The initial formal backend run passed 206 tests in 41 suites and the frontend run passed 160 tests. Initial browser/backend runs used the shell's JBR 25.0.5.1. A separate complete backend run and build under the documented JBR 25.0.3 baseline passed all 206 tests. The corrected browser server uses that pinned runtime. The approved corrections passed all 160 developer unit tests, both production builds and three focused Chromium journeys before the new formal assessment. This entry preserves the failed candidate rather than treating its partial browser run as a pass.

## Card movement and expansion follow-up — formal assessment — 2026-12-17

**PASS within the approved increment.** All 33 Chromium journeys across tabletop, Sharing distribution, gestures, organization and lifecycle passed. All 42 backend tests in SharingDistributionIntegrationTest and GatewayIntegrationTest passed. All 158 frontend unit tests passed, both production builds succeeded, and version agreement and whitespace checks passed. The isolated backend's live OpenAPI matched the generated-client input. The source and test diff SHA-256 stayed unchanged through verification, at `f61d1fc4bbee181072e87742548947fb5af344a880abcbfd4e5dd6c9b9853882`.

The browser assessment exercised inline menus and Claim, same-copy return and reclaim while retaining My Cards navigation, the destination-only player dialog at 390 pixels with a long destination name, Play expansion over Show all, immediate keyboard reopening, move cancellation and focus restoration, full-document access, local drag ordering, covers, filtering, disclosure, removal and reconnect. Backend checks covered return eligibility and ownership, gift rejection, repeated return rejection, reclaim, hidden back preservation, HTTP authentication and JSON admission, existing competing claims and competing organization commands.

The DM build reports budget and CommonJS warnings, including SharedCardTray at 4.39 kB against its 4 kB component stylesheet budget. Chromium uses synthetic campaign data and emulated touch. Physical tablets, Safari and exhaustive return/transfer concurrency remain unverified. Owner acceptance remains open.

## Hybrid card movement — formal assessment — 2026-12-17

**PASS within the approved increment.** All 33 Chromium journeys in the tabletop, Sharing gestures, organization, lifecycle and distribution suites passed against the isolated backend. The DM ran from workspace source and the player app used its production bundle. The SHA-256 of the Git diff for frontend source, player source and end-to-end tests matched before and after the run (`157b044efbd6a868002fae965fce63baa97187d62f6b076bd6085cf5f326c1a7`).

- Play checks covered local reorder and cancellation, explicit destination and position, pile cover preservation, keyboard focus, and revealing the document from Show all at a narrow viewport with the document panel initially closed. Existing Scene, notes and reader journeys passed.
- Share and player checks covered filtered reorder with hidden neighbors, moving a card displayed as a pile cover, distribution review, same-copy transfer, claim and competing claim, removal and withdrawal confirmation, menu dismissal, and reconnect with an expanded card.
- All 158 frontend unit tests passed, the Angular template and version checks passed, and both production frontend builds succeeded. Chromium used emulated touch. Physical tablets and Safari remain unverified. The isolated backend and database were stopped and the database volume was retained.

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

## Library UI clarity — formal assessment — 2026-12-17

**Result:** Pass for LIB-UI-01–06 on an isolated backend and PostgreSQL database with synthetic campaigns.

- **Layout and review.** Chromium exercised independent catalogue and reader scrolling at 390, 1280 and 1440 pixels. Refresh detected pending work with Library search active. Opening and cancelling review preserved the indicator. Angular state tests covered issue-only attention, clearing after a clean check and discarding a response after switching campaigns.
- **Sessions and preparation.** Chromium verified session switching, adding with and without a selected session, delayed Add destination safety, blocked warnings, source inspection and missing-source feedback. Backend integration verified readiness diagnostics on the Library read response and existing preparation safeguards.
- **Reader and registration.** Chromium exercised the menu on captured and saved documents, including keyboard opening, Escape focus restoration, first-click dismissal through an outside action, outline navigation and expansion. The Prepare reader retained direct expansion. The registration dialog opened from Library, Write and Prepare. Invalid registration retained the form, and retrying an initial refresh failure did not send a second registration request.
- **Checks.** All 12 final scoped Chromium journeys, 40 targeted backend and architecture tests, and 159 Angular unit tests passed. OpenAPI generation, the runtime version check and production build succeeded. The build reported size and CommonJS warnings. The broader Chromium run passed 14 of 15 journeys. Its Write editor viewport failure also reproduced against a temporary pre-increment frontend, before the remainder of that journey could run.

The isolated app and database were stopped. The database test volume was retained.

## Campaign management and steady Write preview — formal assessment — 2026-12-17

**Result:** Pass for the revised LIB-UI-06 and WRITE-12. The initial Chromium run and focused re-verification together cover all 21 selected journeys.

- **Campaign management.** Chromium opened the same dialog from Library, Write and Prepare. It exercised registration cancellation and focus, field retention after an invalid directory, source-rule validation and recovery, Escape dismissal, and retry after a failed initial refresh without a second registration request.
- **Write preview.** A delayed layout response left the validated title visible without a checking message. The latest edit won, autosave of a body-only change did not request another layout, and changing cards cleared the previous layout while the new one loaded. Layout failure showed actionable feedback and a later valid edit recovered. The same-card view stayed on the back during back text edits.
- **Evidence.** 160 Angular unit tests, version checks, and the backend, DM and player builds passed. The DM build reported size and CommonJS warnings. The initial Chromium run passed 20 of 21 journeys. The remaining card-back journey expected a return to the front during same-card editing. After owner authorization, its assertion and the user guide were updated to reflect that Write keeps the current face. The checked-in card-back journey passed the focused rerun with application code unchanged. Verification used the pinned JDK and an isolated PostgreSQL database. The isolated services were stopped and the test volume retained.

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
