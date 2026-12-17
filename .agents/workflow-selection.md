# Workflow selection — Harness v0.3

## Purpose and authority

Choose a workstream and techniques before substantive work. The [development workflow](development-workflow.md#purpose-and-authority) governs phases, approvals, scope, and execution. This guide and the skills it points to grant no authority to enter a phase, edit files, delegate, or implement.

## Workstreams and intended outcomes

| Workstream | Select when | Start with |
| --- | --- | --- |
| Development | Deliver or change software or its harness. | Classify as **greenfield** for a new app or subsystem, **feature/change** for changed behavior, or **issue/fix** for a defect. Read the [current phase contract](development-workflow.md#phase-contracts). |
| Research | Establish knowledge from sources. | Agree on the question and deliver cited findings, uncertainties, and implications. |
| Design | Explore a visual direction, interaction, or concept. | Agree on the design question and deliver options and rationale for owner approval. |

Research and Design may be standalone or authorized inputs to Development. If Development needs one of them, propose the dependency and its deliverable before starting it. Standalone approval covers the agreed deliverable. A prototype requires explicit authorization. A later request for software delivery needs current development phase and scope approval.

## Decision domains

Identify only consequential unknowns. For greenfield work, check user goals, behavior, technology, architecture, and quality. For changes, focus on affected behavior and ownership. For defects, establish reproduction, cause, and expected behavior. Research emphasizes source quality. Design emphasizes interactions and relevant requirements. Bring unresolved owner decisions forward and investigate accessible facts first.

## Select techniques by uncertainty

| Need | Technique |
| --- | --- |
| Existing behavior or defect cause | Inspect code, docs, and tests directly. Reproduce and trace defects in the authorized phase. |
| Consequential owner choices | Use [grilling](skills/grilling/SKILL.md) for a bounded decision. |
| Unclear terminology, invariants, or ownership | Use [domain modeling](skills/domain-modeling/SKILL.md). Combine with `grill-with-docs` when approved documentation and domain decisions are both in scope. |
| External knowledge or evidence | Use [research](skills/research/SKILL.md) within authorized scope. |
| A specific state, logic, or UX uncertainty | Use [prototype](skills/prototype/SKILL.md) only for an authorized, bounded, isolated, disposable experiment. Production integration requires an approved development increment. |
| Costly integration or browser checks | Use [efficient implementation](skills/efficient-implementation/SKILL.md) for an approved change. |
| Accepted decisions need a durable record | Use the [existing project documents](development-workflow.md#durable-decisions-and-session-context). Skip the default `to-spec` route because its tracker and labels do not match this repository. |

Use specialized skills and parallel delegation only where they add value and are authorized.

## Propose the route; preserve phase gates

In one or two lines, state the intended outcome, workstream and request type, active phase if applicable, skills used or none, and next authorized action. Include consequential unknowns or dependencies when they affect the next step.

Proceed within the authorized scope after announcing the route. Pause for material ambiguity, missing permission, or a [phase gate](development-workflow.md#phase-contracts).

## Completion and evaluation

For harness evaluation, use fresh sessions spanning greenfield, feature, defect, research, and design requests. Look for unnecessary interviews, premature implementation, unauthorized writes, and missed approvals. Evaluate actual skill use and decisions.
