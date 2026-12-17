/// # Prepared quote preservation
///
/// Scope: only the quote operations listed below, not the complete module.
/// Approved product intent and architecture take precedence; phase gates remain mandatory.
///
/// ## Requirements
/// - **PCP-R1.1** — For a retained copy, Preparation shall preserve the quote of the exact accepted revision across subsequent card and file changes.
/// - **PCP-R1.2** — When supplying a retained prepared card through the compatibility distribution path, Preparation shall expose its frozen quote alongside its other visible card content, without requiring the live card or Source.
/// - **PCP-R1.3** — When reading current session content, Preparation shall resolve each linked member's latest saved quote. A file refresh alone shall leave that quote unchanged. Saving or explicitly importing a changed quote shall preserve the member identity and session revision.
/// - **PCP-R1.4** — New distribution of a linked member shall use its latest saved quote. Incomplete linked cards cannot be newly distributed. Previously distributed copies retain their own quote and disclosure.
///
/// ## Invariants and exclusions
/// - Quote and summary remain separate; no campaign file is automatically rewritten.
/// - This contract grants no implementation authorization and covers no card visibility UI.
///
/// ## Provenance and evidence
/// Accepted card-front requirements (2026-11-15), CF1 architecture and SESSION-01–03 (C4).
/// Assertion-level traceability and explicit coverage gaps: `docs/card-front-contract-evaluation.md`.
///
package workbench.preparation;
