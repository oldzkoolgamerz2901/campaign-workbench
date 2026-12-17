# Card front contract approach — implementation case study

Status: CF1 and CF2 implementation with developer checks; formal verification is recorded separately. Scope: the approved quote lifecycle and later CF2 presentation. No causal productivity or accuracy claim is made; no comparison implementation exists.

## Entry baseline

### W1 refinement — 2026-12-17

Approved WRITE-01–11 supersede title/quote-only fronts and complete-front fallback in Details. Sources CFP-R1.1 now includes bounded summary after title/quote; summary overflow is not a fit failure. `CardLayoutTest`'s WRITE-09 case asserts short, multiline, unbroken and combining-character summaries, unchanged title/quote lines and fit, and preserved input. Its deterministic geometry and font-failure cases remain applicable.

Sharing SCP-R2.2 includes summary in the front-only projection. `SharingDistributionIntegrationTest`'s front-only lifecycle case asserts summary in rendered layout, return-to-Group response and restart reads while its safe-wire assertions still exclude hidden back/tags/stats. `SessionLibraryIntegrationTest`'s SCP-R6 copy-update assertions preserve hidden-information checks while allowing summary. Existing Gateway tests retain HTTP authorization/projection coverage.

PlayingCard CFP-R2.3 and CFP-R3.1/3.3 now use back-only Details and outside-pointer/Escape dismissal. `playing-card.spec.ts` asserts summary input before back reveal, omitted quote/summary/tags in Details, inside versus outside pointer sequences and focus restoration. `structured-stats.spec.ts` exercises touch outside dismissal and Escape inside player zoom, proving that the parent stays open. `write-simplification.spec.ts` covers immediate preview, field ownership, responsive placement, truncation, session admission, full summary save/reload/export and export-history access. `sharing-drag.ts`'s expansion helper and the narrow Play expansion journey assert absence of duplicate zoom titles. `details-image.spec.ts` retains uncropped image/read/recovery coverage.

Removed feature-specific race tests for the deleted Write reference-panel navigation; save/departure guards remain covered by `writing.spec.ts`, and supported Library navigation/session/recovery flows remain in `uw5.spec.ts` and `unified-workflow.spec.ts`. These mappings describe actual assertions; developer results and formal assessment are recorded separately in the implementation plan and verification record. Physical tablets and Safari require separate evidence.

Before CF1 edits, inspection identified an existing Save Draft contract and tests for revisions, working limits, restart durability and guarded edits. `AuthoringCodecTest`, `CardBackIntegrationTest`, `WritingRecoveryIntegrationTest`, `AuthoredPreparationIntegrationTest` and `SharingDistributionIntegrationTest` cover adjacent back-text paths. None of those assertions established quote preservation because no authored quote field existed. This is an observed code/test baseline, not an independently executed control experiment.

## Contracts and assertion trace

| Requirement | Developer assertion evidence | Coverage limit |
| --- | --- | --- |
| WSD-R7.1 | WritingIntegrationTest: quote save, oversized quote rejection, stale save, unchanged persisted fields, restart; writing-state.spec.ts: newer quote edits during multipart save | Passed Chromium quote reload, temporary failure/retry and conflict retention; physical devices unverified |
| SQA-R1.1–R1.3 | AuthoringCodecTest quote round trip, missing/invalid quote and historical retained-key conflict; CardBackIntegrationTest source edit capture | Current Source export and capture use real authoring |
| PCP-R1.1 | CardBackIntegrationTest exact freeze, independent second session, explicit replacement | Fit geometry including quote is CF2 |
| PCP-R1.2 | SharingDistributionIntegrationTest real Preparation projection | No private-content disclosure introduced |
| PCP-R1.3 | SessionLibraryIntegrationTest C4 batch and Markdown import cases assert the current quote after save and import, stable member IDs, independent revisions and unchanged retained content | C5 authored-preparation.spec.ts also checks the saved quote on the live Play card after Prepare refresh. |
| PCP-R1.4 | SessionLibraryIntegrationTest C8 checks current quote and artwork at distribution and rejects an incomplete save. Sharing distribution tests cover independent copies, retry and disclosure. | C8 |
| SCP-R1.1–R1.2 | SharingDistributionIntegrationTest quote preview invalidation, frozen retry after source removal | Passed whole-card restart equality and explicit quote player-payload assertion |
| SCP-R1.3 | Historical empty-quote fingerprint assertion against predecessor bytes | Passed developer check |
| SCP-R5.1 | SessionLibraryIntegrationTest C9 compares picker and review fields and both image identities and checks new delivery after member removal. The Sharing Chromium C9 journey checks the saved quote through picker, preview and frozen copy. | Retained content remains covered by the existing Sharing journeys. |
| SCP-R5.2–R5.3 | The Sharing Chromium C9 journey covers two sessions, Group and personal recipients, transfer and removal. SessionLibraryIntegrationTest C9 changes each shareable field and separately replaces each image role, then checks legacy evidence, campaign isolation and restart. | The C9 browser journey uses synthetic campaigns in Chromium. |
| SAP-R1.1–R1.2 | CardBackIntegrationTest current round trip/import including C7 linked quote refresh, retained evidence and historical v10; quote-specific v11 and invalid shape checks | Passed developer check |
| WCP-R1.1–R1.2 | CardBackIntegrationTest recovery/copy; WritingRecoveryIntegrationTest detached histories; predecessor quote compatibility checks | Illustrated archive paths assessed through broad regression suite |

IDs are navigation aids; passing evidence requires meaningful assertions. Frontend presentation contracts are deferred to CF2.

## Observations during implementation

- Contract review exposed the historical unknown `quote` key: interpretation 3 preserves earlier metadata as evidence and refuses silent takeover during export.
- The portability obligations exposed strict recovery/session wire shapes: new formats need explicit versions plus predecessor normalization, rather than merely adding a DTO default.
- Review/retry obligations exposed fingerprint compatibility: unchanged empty-quote content retains predecessor fingerprint bytes; nonempty quotes are included under a new fingerprint profile.
- These are plausible omissions avoided, not proven counterfactual bugs. Ordinary careful engineering could also discover them.
- Overhead so far: authored bounded contracts in existing owners and this trace map, reviewed compatibility branches, and strengthened lifecycle assertions. No stopwatch comparison or token-cost estimate is available. Final evidence will distinguish extra test value from label-only edits and document rework and low-value duplication.

## CF1 developer assessment — 2026-11-15

**Result:** Useful for identifying preservation obligations at module boundaries. The implementation includes thirteen quote-specific requirements across six narrowly scoped contract sources, with concrete assertions rather than new tests solely for identifier presence. This is a single implementation case study; benefit and overhead are qualitative observations.

**Additional test value:** Three new test cases cover current/historical quote interpretation, predecessor recovery/session wire compatibility, and a fixed predecessor sharing fingerprint vector. Existing lifecycle tests now carry actual quote values through revision guards, restart durability, exact freezing/replacement, Source editing, detached recovery/copy, multipart image saves, illustrated archives, player payloads and distribution retries. Existing frontend/browser journeys now assert quote retention during delayed saves, reload, temporary failures and conflicts.

**Rework observed:** The new historical tests exposed an implementation error in recovery normalization: a collection expression did not traverse retained approval/export snapshots as intended. Explicit traversal corrected it. Full regression checks also exposed hard-coded current archive-version assertions and a duplicate-key rejection test whose replacement string no longer matched the new version. Those tests were corrected without removing predecessor coverage. One new session test initially selected an unrelated campaign with no sessions; its fixture lookup was corrected. These findings distinguish actual implementation/test defects from contract text alone.

**Overhead and limits:** The contracts and trace table required extra writing and assertion review across multiple owners; that maintenance cost is real but was not timed separately. Several neighboring lifecycle obligations could be discovered through ordinary careful code review. No productivity percentage, token saving, independent review advantage or A/B result is established. Avoid repeating the full product specification in contracts; preserve this narrow changed-behavior scope. A fixed historical fingerprint value replaced an initially duplicated algorithm in the compatibility test, improving its independence and reducing maintenance.

**Evidence:** Full backend developer suite passed **160 tests in 35 suites**, including Modulith/ArchUnit and portable archive tests (`/tmp/cf1-backend-all.log`). Final additional boundary checks passed real multipart quote saves, illustrated archive regression and player collection quote exposure (`/tmp/cf1-boundary-tests.log`); the fixed fingerprint vector is checked in the final Sharing rerun (`/tmp/cf1-sharing-final.log`). Frontend **136 tests in 16 files**, version agreement, DM/player production builds, and **3 Chromium Writing journeys** passed. Browser journeys assert quote save/reload, failed-save retry/guarded navigation and stale-save retention followed by explicit reload. Logs under `/tmp` are transient developer artifacts, not durable formal verification evidence.

**Remaining scope:** CF2 presentation, quote-aware fit geometry, hiding the panel and removing front tags are not implemented or verified by CF1. Physical-device/Safari and owner visual acceptance are unverified. Formal verification and the pilot's independent A/B comparison were not performed. The practical recommendation is to retain bounded contracts for cross-boundary invariants while avoiding whole-module contract expansion merely because a file was touched.

## CF2 implementation assessment — 2026-11-15

**Entry observations:** CF1 already transported quote into backend fit inputs, but canonical composition ignored it. Full-card bindings omitted it, and Share's prepared-card projection did not expose it. Existing flip context included revisions, selection and artwork changes; reusing that reset policy for visibility would lose a viewer's choice on save or unrelated updates. These are inspection findings, not a comparison experiment.

**Bounded contracts and trace:** Added CFP-R1.1 to the Sources package contract for quote-aware canonical geometry and retained fit gates, and CFP-R2.1–R2.3 beside PlayingCard for presentation, viewer lifetime and control independence. CardLayoutTest asserts quote/summary areas, omitted empty areas and tags, complete quote text, font/input-limit failures, deterministic dimensions and bounded geometry. CardBackIntegrationTest asserts oversized quotes reject both session addition and replacement without changing either session. PlayingCard's two CF2 tests assert independent instances, visible defaults, stable revision/selection updates, flips, reset on changed identity/recreation, literal quote reading and pointer/touch/keyboard isolation. Browser card-flip journeys assert quote rendering and hide/flip in Write, Library, contextual references, Prepare, Play and recovery. Sharing journeys assert touch hiding leaves the DM viewer and expanded view independent. Dense geometry reading asserts complete quote, summary and tags at narrow sizes.

**Rework and value:** The lifecycle requirements motivated a separate stable display identity from revision-sensitive fit/flip context. The production DM build caught the missing Share projection field. The first dense-card browser run failed because its fixture helper labeled current quote-bearing metadata as archive v11; updating that helper to current v12 retained the archive's strict validation. No production compatibility reader was loosened. These findings arose from contract review, compilation and regression execution respectively; attributing all of them to contracts would overstate the evidence.

**Overhead and limits:** Added one shared UI contract, one Sources requirement and this assertion trace. No new module, dependency, preference service, agent or traceability engine. Contract effort and test effort were not separately timed. Repeating every existing lifecycle requirement in the UI contract would add duplication; contracts remain scoped to changed behavior. Browser tests use Chromium and emulated touch, not physical tablets or Safari. There is no independent comparison or causal productivity claim. Final developer totals and residual limits are recorded in the CF2 implementation-plan entry.
