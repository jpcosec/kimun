---
id: task-declared-debt-of-the-new-path
status: done
summary: 'Deuda de traspaso-2026-11-17 §8 cerrada: surface.http/index/routes-shared retirados sin ciclos a cli.main, MCP probado con stdio JSON-RPC, benchmark 2.500 docs medido y run-limited documentado.'
tags:
- workspace:desk
- artifact:task
- source:inbox
current_node: ''
history: []
references: []
depends_on: []
pills: []
files: []
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Declared debt of the new path

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261116-145637-suggestion-declared-debt-of-the-new-path.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261116-145637-suggestion-declared-debt-of-the-new-path.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Rationale: Limits each report declared and nobody closed (docs/v2/drafts/traspaso-2026-11-17.md §8).

Goal: Each limit closed or explicitly kept.

Scope: Abandoned thread after a timeout in serve and mcp; MCP never tried against a real client; surface.http and surface.index.cache requiring cli; hidden cycle http.views to cli.main; dead routes-shared in stores check; measure declare on large projects.

Implementation Path: One cut per item.

Done When: Every item has a commit or a recorded decision to keep it.

Task type when authored: task.code

Why it is in the drawer: created as a task on 2026-11-16 and rejected by the cold-context review (desk/reviews/task-declared-debt-of-the-new-path/preflight-1.md lists what is missing). Author it in full with deskops add task --from-drawer when its turn comes.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
