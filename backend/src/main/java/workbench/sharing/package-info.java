/// # Frozen quote distribution
///
/// Scope: frozen quote, image and stats distribution and per-instance disclosure.
/// Approved product intent and architecture take precedence; phase gates remain mandatory.
///
/// ## Requirements
/// - **SCP-R1.1** — If visible quote content changes after distribution review, Sharing shall reject the outdated preview without partial distribution.
/// - **SCP-R1.2** — When distribution succeeds, Sharing shall retain and deliver the frozen quote independently of subsequent source changes or removal; retrying the same completed operation shall recover the same instance and quote.
/// - **SCP-R1.3** — When a historical empty-quote distribution is retried, Sharing shall preserve its existing review fingerprint and operation identity.
///
/// ## Back disclosure — CD3
/// - **SCP-R2.1** — New distributions shall default to unrevealed backs and retain the explicitly chosen initial permission in retry intent; changed intent shall conflict with a completed operation.
/// - **SCP-R2.2** — All player reads, layouts and mutation responses shall withhold unrevealed back information and non-front metadata, while retaining title/type/quote/summary and front artwork. Unrevealed shall remain distinct from an empty revealed back.
/// - **SCP-R2.3** — DM Reveal back on an active instance shall permanently reveal its frozen back text and metadata, idempotently, without changing stats disclosure, identity, recipient or placement. Players shall have no reveal operation.
/// - **SCP-R2.4** — Claim, transfer, terminal removal, retry and restart shall preserve disclosure state; failed reveal shall not partially change permission or history.
///
/// - **SCP-R3.1** — Distribution shall freeze the optional Details image independently of front artwork and include it in reviewed content identity. Changed images shall reject stale review; retries and source removal shall preserve the same frozen image.
/// - **SCP-R3.2** — Authorized players shall be able to read that image before or after back reveal, without receiving hidden back information. Revoked/foreign access shall reject image reads.
///
/// - **SCP-R4.1** — Distribution review identity shall include complete authored stats. Distribution and retries shall retain frozen values independently of live Draft/Preparation changes.
/// - **SCP-R4.2** — Distribution shall withhold stats by default, permit explicit stats disclosure only with a revealed back and existing stats, and reject changed retry intent. Until disclosed, player reads, layouts and mutation responses shall give no indication that stats exist.
/// - **SCP-R4.3** — DM Reveal stats shall require an active instance with a revealed back and frozen stats. It shall permanently disclose those stats once on the same instance, preserving identity and placement. SCP-R2.4 applies to both permissions.
///
/// ## Current Library distribution and copy status — C9
/// - **SCP-R5.1** — The session picker and initial distribution review shall use the same current saved shareable fields and image identities for linked members.
/// - **SCP-R5.2** — For a linked logical card, the DM shall see active copies across sessions, grouped by current recipient, with outdated quantities and individual status. Removed and withdrawn copies shall be excluded.
/// - **SCP-R5.3** — When shareable fields or either image changes, the affected frozen copy shall be outdated. Changes confined to the source document, revision or permissions shall leave comparison unchanged. If a copy's logical identity is established but comparison evidence is insufficient, it shall count with unknown status.
///
/// ## Explicit copy updates — C10
/// - **SCP-R6.1** — The DM shall be able to review one, selected or all eligible outdated copies and cancel without changing any copy. Eligibility requires an established logical origin and current saved shareable content. Removed session membership alone shall not block review. Discarded and withdrawn copies shall be excluded permanently, including after legacy restoration.
/// - **SCP-R6.2** — Review shall show each recipient's permitted projection. Update shall preserve back disclosure and retain existing stats disclosure while stats remain continuously present. Introduced or reintroduced stats shall require the existing explicit reveal operation. Details shall remain independently available. SCP-R2.2 and SCP-R4.2 apply to updated copies.
/// - **SCP-R6.3** — When confirmed, Sharing shall revalidate the whole selection, source content, recipients, lifecycle and disclosure before replacing any snapshot. Material changes shall require renewed review without changing any selected copy. A completed retry shall neither repeat the update nor create a copy.
/// - **SCP-R6.4** — Updates shall preserve instance identity, recipient, ownership, mode, pile, order and lifecycle history. Origin and initial distribution intent remain available for established status and retry checks. Front and Details images shall independently reflect their updated snapshots.
///
/// SCP-R1.2 and SCP-R3.1 preserve frozen content until an authorized explicit update. The original delivery operation continues to identify the same instance.
///
/// ## Terminal shared-card removal — C11
/// - **SCP-R7.1** — When a shared copy is discarded or withdrawn, Sharing shall remove it from active collections and preserve its lifecycle history and consumed delivery operation. A retry of that operation shall not reactivate the copy or create another. Fresh distribution shall create a separate instance.
/// - **SCP-R7.2** — Copies restored before C11 shall remain visible under their existing access rules and remain excluded from logical-card copy counts and updates. Sharing offers no recovery listing or restoration operation.
///
/// ## Destination totals — C12
/// - **SCP-R8.1** — The DM shall see the number of active instances in each destination across all piles and modes, independent of filters or prepared origin. Legacy restored instances shall count here. Terminal instances shall not count while absent from active collections.
/// - **SCP-R8.2** — Destination totals shall reflect distribution, claim, transfer, removal and withdrawal, including actions from player devices. The player interface shall not receive the DM overview.
///
/// ## Invariants and exclusions
/// - Quote and summary remain separate; no campaign file is automatically rewritten.
/// - This contract grants no phase authorization; temporary orientation/front-panel visibility remain presentation concerns.
///
/// ## Provenance and evidence
/// Accepted card-front requirements (2026-11-15), refined by approved card communication requirements, architecture and CD3 scope (2026-11-17).
/// SHARE-01–02 and revised SHR-07 (2026-12-15).
/// SHARE-03–07, accepted architecture A10–A13, and the C10 terminal-history decision.
/// SessionLibraryIntegrationTest covers SCP-R6.1–R6.4 and sharing-distribution.spec.ts exercises cancel, exact previews, selection, stale review, retry and image refresh through the DM dialog.
/// EN-08 through EN-11 (2026-12-14). StructuredStatsIntegrationTest covers SCP-R4.1 and staged reveal across restart.
/// SharingDistributionIntegrationTest covers SCP-R4.2 and SCP-R4.3 including projection equality, retry, concurrent reveal and terminal removal. Its lifecycle checks cover SCP-R7.1–R7.2 with SessionLibraryIntegrationTest’s legacy restored fixture.
/// SHR-06 and the C12 legacy-restoration decision. SessionLibraryIntegrationTest verifies restored, terminal and unproven origins in destination totals. The Sharing distribution and lifecycle Chromium journeys verify totals after DM and player actions.
/// Assertion-level traceability and explicit coverage gaps: `docs/card-front-contract-evaluation.md`.
///
package workbench.sharing;
