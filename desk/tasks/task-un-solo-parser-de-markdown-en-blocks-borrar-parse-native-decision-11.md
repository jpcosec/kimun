---
sldb:
  by: agent
  at: '2026-12-11T23:21:06Z'
  authority: generated
  via: create_document
id: task-un-solo-parser-de-markdown-en-blocks-borrar-parse-native-decision-11
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Un solo parser de Markdown en blocks: borrar parse-native (decision 11)

## Rationale

_Explain why this task exists or the business driver behind it._

Decision 11 (owner, 2026-12-01, docs/v2/drafts/decisiones-pendientes.md): solo tree-sitter, el parser propio se borra. The neutral-AST side landed in f18a797b (cst_ast pod-only, :markdown/parser-unavailable without pod); kimun.lib.markdown.blocks still falls back to parse-native (blocks.cljc:124,230) when the pod is absent or returns an unknown kind, so Markdown has two reading paths left.

## Goal

_Describe the concrete result this task must produce._

blocks/parse is pod-only: with pod it returns pod segmentation; without pod or on unknown pod block kind it raises :markdown/parser-unavailable (same typed error as cst_ast). Delete parse-native and every helper/regex used only by it. Update stale docstrings (blocks ns docstring, profile.cljc, anchors.cljc, noise.cljc if they mention the fallback) and docs/v2/04 section 11.1. Decision 13(a) applies: where tree-sitter fences differ, tree-sitter wins.

## Scope

_State what is in scope and what is out of scope._

IN: src/kimun/lib/markdown/blocks.cljc, src/kimun/lib/markdown/profile.cljc (docstring only), src/kimun/lib/markdown/anchors.cljc (docstring only), src/kimun/lib/models/noise.cljc (docstring only), docs/v2/04-superficie-markdown.md (11.1), test/kimun/lib/markdown/anchors_test.cljc only if its pod gating needs the typed error. OUT: cst_ast.cljc, ast.cljc, pod Rust code, any behavior change when pod present and kinds known.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) In blocks.cljc: parse-pod keep span logic; parse calls parse-pod and raises :markdown/parser-unavailable (reuse kimun.kernel errors pattern from cst_ast.cljc:287) when pod unavailable or any block kind unknown (pod-block nil). 2) Delete parse-native and helpers exclusively used by it (block-at, quote-block, list-items if unused after, para-end, starts-block?, table-at?, item-start, list-type, blank? if unused — verify each with grep; shared helpers heading-re/fence-re/ordered-re/inline/cells/row used by pod-range fns stay). 3) Grep parse-native in src+test+docs, fix docstrings. 4) Update 04 11.1: blocks oracle retired, decision 11 complete. 5) Run validation.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun include check

## Done When

_Name the observable condition that makes the task complete._

grep -rn parse-native src test docs/v2/04-superficie-markdown.md returns nothing; blocks/parse without pod raises :markdown/parser-unavailable; with pod, full suite behavior unchanged except decision-13(a) fence cases.
