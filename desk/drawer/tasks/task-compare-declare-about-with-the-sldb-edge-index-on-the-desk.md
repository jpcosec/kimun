---
id: task-compare-declare-about-with-the-sldb-edge-index-on-the-desk
status: done
summary: 'Comparado en scripts/deskops_compare.py (592 proposiciones, 0 errores, 0 drift)'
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

# Compare declare about with the sldb edge index on the desk

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261116-145634-suggestion-compare-declare-about-with-the-sldb-edge-index-on-the-desk.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261116-145634-suggestion-compare-declare-about-with-the-sldb-edge-index-on-the-desk.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

Rationale: Criterion 2 is measured against what sldb/deskops answer today, not against synthetic demos.

Goal: A measured comparison of the relations kimun reads from the desk against sldb's edge index.

Scope: Read-only on SLDB_1 or on copies; no real store is touched.

Implementation Path: Export sldb's edges for the desk, export kimun's propositions, diff, explain every difference.

Done When: The diff is in runs/ with every difference explained or fixed.

Task type when authored: task.code

Comes after: task-readers-for-every-class-of-the-deskops-desk

Why it is in the drawer: created as a task on 2026-11-16 and rejected by the cold-context review (desk/reviews/task-compare-declare-about-with-the-sldb-edge-index-on-the-desk/preflight-1.md lists what is missing). Author it in full with deskops add task --from-drawer when its turn comes.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
