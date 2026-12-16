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
/// - **SCP-R2.2** — All player reads, layouts and mutation responses shall withhold unrevealed back information and non-front metadata, while retaining title/type/quote and front artwork. Unrevealed shall remain distinct from an empty revealed back.
/// - **SCP-R2.3** — DM Reveal back on an active instance shall permanently reveal its frozen back text and metadata, idempotently, without changing stats disclosure, identity, recipient or placement. Players shall have no reveal operation.
/// - **SCP-R2.4** — Claim, transfer, removal, restoration, retry and restart shall preserve disclosure state; failed reveal shall not partially change permission or history.
///
/// - **SCP-R3.1** — Distribution shall freeze the optional Details image independently of front artwork and include it in reviewed content identity. Changed images shall reject stale review; retries and source removal shall preserve the same frozen image.
/// - **SCP-R3.2** — Authorized players shall be able to read that image before or after back reveal, without receiving hidden back information. Revoked/foreign access shall reject image reads.
///
/// - **SCP-R4.1** — Distribution review identity shall include complete authored stats. Distribution and retries shall retain frozen values independently of live Draft/Preparation changes.
/// - **SCP-R4.2** — Distribution shall withhold stats by default, permit explicit stats disclosure only with a revealed back and existing stats, and reject changed retry intent. Until disclosed, player reads, layouts and mutation responses shall give no indication that stats exist.
/// - **SCP-R4.3** — DM Reveal stats shall require an active instance with a revealed back and frozen stats. It shall permanently disclose those stats once on the same instance, preserving identity and placement. SCP-R2.4 applies to both permissions.
///
/// ## Invariants and exclusions
/// - Quote and summary remain separate; no campaign file is automatically rewritten.
/// - This contract grants no phase authorization; temporary orientation/front-panel visibility remain presentation concerns.
///
/// ## Provenance and evidence
/// Accepted card-front requirements (2026-11-15), refined by approved card communication requirements, architecture and CD3 scope (2026-11-17).
/// EN-08 through EN-11 (2026-12-14). StructuredStatsIntegrationTest covers SCP-R4.1 and staged reveal across restart.
/// SharingDistributionIntegrationTest covers SCP-R4.2 and SCP-R4.3 including projection equality, retry, concurrent reveal and recovery.
/// Assertion-level traceability and explicit coverage gaps: `docs/card-front-contract-evaluation.md`.
///
package workbench.sharing;
