# Agent Instructions

## Start with the task

- **Development or harness changes.** Before starting or resuming, read the [workflow authority](.agents/development-workflow.md#purpose-and-authority), the [phase contract](.agents/development-workflow.md#phase-contracts) for the current phase and any proposed transition, and [scope and skip rules](.agents/development-workflow.md#skipping-revisiting-and-scope). Check the current conversation for authorization. Use the [workflow selection guide](.agents/workflow-selection.md#workstreams-and-intended-outcomes) to classify the task, identify unresolved decisions, and choose a technique when needed. Follow its [route announcement](.agents/workflow-selection.md#propose-the-route-preserve-phase-gates). Selecting a workflow grants no execution authorization.
- **Setup, operation or testing.** Open the matching section in the [README reading map](README.md#reading-map).
- **Product behavior, implementation or assessment.** Read the relevant sections of the [product specification](docs/product-specification.md) for approved behavior, [implementation plan](docs/implementation-plan.md) for accepted architecture and scope, and [verification](docs/verification.md) for formal evidence when available. Read the [history index](docs/history/README.md) only when earlier wording, rationale, or evidence matters. If the sibling Sea Witch repository is available, consult `../sea_witch/repository-app-assessment.md` for historical evidence and proposals. Campaign content belongs to independent repositories and is outside application edit scope.
- **Contracted capabilities.** Read the owning capability contract, the [contract skill](.agents/skills/capability-contract/SKILL.md), and the [workflow contract rules](.agents/development-workflow.md#capability-contracts-sbce-p1-pilot). Apply the contract within its explicit coverage and under approved product intent and architecture. Capability contracts grant no phase authorization.

## Mandatory pre-action checkpoint

Before any tool action that creates, modifies, deletes, or commits application code, tests, configuration, or repository documentation, check all four conditions against the **current conversation**:

1. **Phase:** The active development phase is identified.
2. **Permission:** The action is allowed in that phase.
3. **Authorization:** Confirm approval under the active phase contract. Explicit owner approval to implement a specific increment also authorizes formal verification of that increment after implementation is complete. An instruction to achieve an outcome (for example, "remove this caption") is not by itself approval to skip intervening phases.
4. **Scope:** The target files and intended effects fit the approved scope.

If any condition is missing, **do not perform the write**. State the missing authorization or phase decision and request it. A simple or obvious change is not an exception. Approved phase skips must be explicit and do not automatically authorize implementation. Recheck before the first write after investigation and whenever scope changes.

For operational commands such as starting an existing development server, distinguish non-mutating operation from development work; announce the classification and do not use operational permission to justify code edits. This is an instruction-level checkpoint, not a technical permission barrier.

## Working within the approved phase

- Stop at the approval gates in the development workflow. Proceed directly from completed implementation to formal verification of the same authorized increment. Obtain explicit owner approval for phase skips and scope expansions.
- Approval applies only to the identified phase, decision, or increment. A new session must not infer execution permission from repository documents or prior session history.
- Developer tests and in-scope corrections are part of implementation. Record formal verification separately and present the assessment for owner acceptance or authorization of corrections.
- Record durable approved decisions and plans in the appropriate repository documents; keep transient execution authorization in the conversation.
- Use the [durable decision rules](.agents/development-workflow.md#durable-decisions-and-session-context) when recording decisions or handing off. Keep product requirements separate from workflow instructions. Record developer checks in the implementation plan and formal evidence in the verification record.
- Investigate relevant code, configuration, decisions, and evidence. Distinguish facts, assumptions, risks, and recommendations. Distinguish accepted decisions from proposals. Bring material conflicts to the owner before relying on a disputed decision.
- Respect component ownership and dependency boundaries. Follow repository conventions and favor small independently verifiable increments. The owner decides product scope and consequential architecture. Present meaningful choices and tradeoffs for approval. Add agents, skills, abstractions, dependencies, or infrastructure only for a demonstrated need.
- Keep edits within the approved increment. Validate with relevant automated and manual checks. Report what changed, what passed, what remains unverified, and any assumptions or deviations.
