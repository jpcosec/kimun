# Desk health: 4 doctor errors → 3, nothing lost

No commit. One file changed: `.sldb/store.yaml` (+9), the `architecture` tag namespace.

## Before (`before.txt`)

`deskops doctor --root .` → **4 errors**, exit 1:

1. `TaskDoc:drawer-task-ulid-descartado-retirar-puerto: namespace declared` — the drawer task
   carries `architecture:kernel`, and `architecture` was not in `tag_namespaces`
   (`declared: [area artifact domain host layer source system topic workspace]`).
2. `Model cannot read its own document: desk/tasks/task-compiladores-…md (TaskCodeDoc: validation)`
3. `Model cannot read its own document: desk/tasks/task-remates-…md (TaskCodeDoc: validation)`
4. `Model cannot read its own document: desk/drawer/tasks/task-ulid-…md (TaskDoc: done_when)`

The "2 superseded drawer tasks" the brief expected are **already resolved**: the ulid task
now has `history: [superseded]` and the other (`task-deskops-views-as-declare-generate-recipes`)
is no longer reported at all. What remains is the namespace plus three unreadable documents.

## Change

Declared the namespace the tag uses, copying the `area` entry's shape (`:701-709`):

```yaml
- name: architecture
  hierarchical: true
  folder_axis: false
  definition: Part of the system a task changes (kernel, ops, face, lib, packages).
  scope_note: 'Use when: The task is scoped to one part of the architecture as a whole. Not when:
    A module, domain or layer tag names the subject more precisely.'
  examples:
  - architecture:kernel
  - architecture:packages
```

`extra:kernel` comes from the only use in the desk (`task-ulid-…md:8`).

`deskops desk update --apply --root .` ran **once** and answered `Desk is up to date.` — it
migrated nothing (no `Migrating legacy task states…` line), so no document was rewritten.

## After (`after.txt`)

| check | result |
|---|---|
| `deskops doctor --root .` | **3 errors**, exit 1 (was 4) |
| `deskops list tasks --root .` | exit 0, three tasks listed |
| `deskops graph missing --root .` | `No missing graph references found.`, exit 0 |
| `git diff --stat` | `.sldb/store.yaml \| 9 +++++++++` (the only change) |

Errors strictly decreased (4 → 3) and both read surfaces pass, so the change stays.

## What the three remaining errors are (not fixed: they need content, not a repair)

All three are the same shape: a section the document lacks, so the model reads it as empty.

- `task-compiladores-…md` and `task-remates-…md` have `## Rationale`, `## Goal`, `## Validation`
  and no `## Scope` / `## Implementation Path` / `## Done When`, so `validation` extracts `[]`
  while the `## Validation` bullets are there.
- `task-ulid-…md` (drawer) likewise has no `## Done When`.

doctor's own advice ("rebuild the text through sldb and retrack it") would *render those
sections empty*, which drops the Validation bullets that exist today — a data loss for a
cosmetic green. Writing the missing sections with real content is authoring those tasks'
scope/done-when: an owner/author decision, not a mechanical repair, so it is left open here.
