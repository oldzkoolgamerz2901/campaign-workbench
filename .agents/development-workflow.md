# Development workflow — Harness v0.2

## Purpose and authority

This workflow governs application and harness changes. The owner makes product, architecture, and execution decisions.

Identify the active phase, scope, authoritative documents, and approval in the current conversation. Read repository context to establish the situation. Request missing or ambiguous authorization before executing a phase. A repository plan alone grants no execution approval.

Each phase has a deliverable and an exit rule. Stop where the phase contract calls for owner approval. Approval to implement an increment includes formal verification of that increment after implementation is complete. The owner may approve a deliverable and authorize the next step in one response when the target and scope are clear. Use the phase contracts to determine what that approval covers.

## Phase contracts

Read the current phase and any proposed next phase. Use the [scope rules](#skipping-revisiting-and-scope) for skips, conflicts, and authorization boundaries.

[Investigation](#1-investigation) · [Requirements](#2-requirements) · [Architecture](#3-architecture) · [Planning](#4-planning) · [Implementation](#5-implementation) · [Verification](#6-verification)

### 1. Investigation
- **Entry:** Owner authorizes investigation or requests an assessment.
- **Work** Inspect code, documents, configuration, and history. Use non-destructive diagnostics.
- **Deliverable** Evidence of current behavior, constraints, uncertainties, risks, and questions for the owner.
- **Exit:** Present findings and stop; requirements work needs explicit authorization. Do not silently settle requirements or implement changes.

### 2. Requirements
- **Entry:** Owner authorizes requirements work.
- **Work** Clarify goals, scope, behavior, and constraints. Compare product alternatives.
- **Deliverable** Proposed requirements, measurable acceptance criteria, exclusions, assumptions, and open choices.
- **Exit:** Owner approves requirements and authorizes architecture work. Record accepted requirements in the product specification. Do not begin design or implementation without authorization.

### 3. Architecture
- **Entry:** Approved requirements and authorization to design.
- **Work** Inspect existing responsibilities and compare viable designs and dependencies.
- **Deliverable** Recommended design, alternatives, rationale, boundary changes, consequences, and open decisions.
- **Exit:** Owner approves consequential design decisions and authorizes planning. Record accepted decisions and rationale in the architecture portion of existing project documentation. Do not implement or silently begin detailed planning.

### 4. Planning
- **Entry:** Approved design (or an approved skip) and authorization to plan.
- **Work** Define a reviewable increment and assess its risks.
- **Deliverable** Bounded implementation scope with tasks, expected files or components, completion criteria, and verification checks.
- **Exit:** Owner approves the specific increment and explicitly authorizes implementation. Persist the approved plan. Approval does not extend to subsequent increments.

### 5. Implementation
- **Entry:** Explicit authorization for a specific approved increment.
- **Allowed:** Make in-scope code and documentation changes, add and run developer tests, investigate failures, and correct in-scope defects.
- **Deliverable:** Summary of changes, developer test results, deviations, outstanding risks, and what remains unverified.
- **Exit:** Report the implementation handover and proceed directly to formal verification of the authorized increment. If changes exceed scope or challenge an accepted decision, stop and request a return to the relevant earlier phase.

### 6. Verification
- **Entry:** Implementation of the authorized increment is complete. Begin verification under that increment's implementation approval.
- **Allowed:** Assess the increment against approved requirements, architecture, scope, and acceptance criteria; run relevant checks and inspect evidence. Prefer a reviewer with independent context when useful and available.
- **Deliverable:** Verification evidence, pass/fail assessment, unverified areas, deviations, defects, and remaining risks.
- **Exit:** Present the assessment and stop. Owner accepts the increment or authorizes corrective work. Verification does not authorize code changes or the next increment.

## Capability contracts (SBCE-P1 pilot)

The accepted product specification remains the authority for product intent and scope. A capability-local contract is authoritative for its explicitly covered current behaviour, subject to accepted architecture decisions. Uncontracted behaviour retains its existing approved sources. Contract disagreement with a product decision, implementation, or test is a finding, not an invitation to silently edit either side.

During Requirements, propose or revise observable behaviour and seek owner approval before making it authoritative. During Architecture, confirm responsibility, dependency boundaries and representation. During Planning, identify the contract-to-code/test gap. During an expressly authorized Implementation increment, edit the approved contract and related traceability/tests within scope. Follow completed implementation with formal verification and present the evidence for owner acceptance. Capability contracts and skills follow the phase rules above.

The `writing` package contract is an SBCE-P1 experiment, not blanket authorization to apply contracts to other modules.

## Skipping, revisiting, and scope

- A phase may be skipped only after the agent identifies it, explains why its deliverable is unnecessary or already satisfied, and receives explicit owner approval. Record the approved skip and reason in the conversation. A skip does not authorize later phases.
- If a phase discovers a material requirement, architecture, or scope conflict, stop, explain the evidence and impact, and request authorization to revisit the appropriate phase. Do not silently revise accepted decisions.
- Routine exploration and diagnostics within the active phase are allowed. A task's apparent simplicity does not itself grant permission to skip a phase.
- Approval is scoped to a named phase, decision, or increment. Ambiguous assent must not be interpreted as broader permission.

## Durable decisions and session context

- Keep active phase authorization, approvals, and skips in the conversation. Do not create a persistent workflow-state file for v0.2.
- Record approved product requirements in `docs/product-specification.md`, accepted architectural decisions and increment plans in `docs/implementation-plan.md`, and formal verification evidence in `docs/verification.md`. Preserve the existing document structure.
- For consequential decisions, record status (proposed, accepted, rejected, or superseded), rationale, meaningful alternatives, and consequences where relevant. Small implementation choices need no ADR. Introduce a dedicated ADR only when a decision's history or supersession becomes difficult to follow in existing documents.
- In a fresh session, consult `AGENTS.md`, this workflow, and task-relevant authoritative documents. Report the known project state and request execution authorization; never infer current permission from persisted approval status.
- If documents disagree, identify the conflict and ask the owner to resolve it before relying on the disputed decision.

## Harness evaluation

When evaluating the harness, use fresh sessions and bounded tasks. Look for missed gates, unjustified skips, scope drift, missed decisions, unreported verification limits, and unnecessary interruptions. Assess observed behavior.
