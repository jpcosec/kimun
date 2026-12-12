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
files:
- src/kimun/lib/markdown/blocks.cljc
- src/kimun/lib/markdown/anchors.cljc
- test/kimun/lib/markdown/blocks_test.cljc
- test/kimun/lib/markdown/anchors_test.cljc
- docs/v2/04-superficie-markdown.md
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

IN: src/kimun/lib/markdown/blocks.cljc, src/kimun/lib/markdown/anchors.cljc (docstring + pod gate), docs/v2/04-superficie-markdown.md (11.1), test/kimun/lib/markdown/blocks_test.cljc (new: both raise reasons), test/kimun/lib/markdown/anchors_test.cljc (pod gate). OUT: cst_ast.cljc, ast.cljc, pod Rust code, any behavior change when pod present and kinds known.

Parse semantics (owner decision, 2026-12-11): (A) `ts/available?` false raises `:markdown/parser-unavailable` with `:reason :pod-missing` (same typed error and message pattern as `cst_ast.cljc:283-295`); the pod present but `pod-block` nil for a kind raises the same keyword with `:reason :unknown-block-kind` and the kind in `:kind`; an exception the pod throws propagates unchanged (only those two gaps raise). (B) Deleted with `parse-native`: `block-at`, `quote-block`, `para-end`, `list-end`, `list-type`, `starts-block?`, `table-at?`, `hr-re`, `delim-re`. Kept because the pod path reaches them: `heading-re`, `fence-re`, `ordered-re`, `bullet-re`, `inline`, `cells`, `row`, `blank?`, `item-start`, `list-items` and every `*-range`/`pod-block`/`parse-pod`.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) In blocks.cljc: `parse-pod` keeps the span logic and raises through one helper, `unavailable!`, which assocs `:reason` onto the ex-info: `:pod-missing` (mirroring `cst_ast.cljc:283-295`, message adapted per reason) and `:unknown-block-kind` with `:kind` (the `pod-block nil` case). `parse` is `(parse-pod text)`: no `try`, so pod exceptions propagate unchanged. 2) `parse-native` and its exclusive helpers deleted (`block-at`, `quote-block`, `para-end`, `list-end`, `list-type`, `starts-block?`, `table-at?`, `hr-re`, `delim-re`), each grep-verified to have no pod-path caller. Kept: `heading-re`, `fence-re`, `ordered-re`, `bullet-re`, `inline`, `cells`, `row`, `blank?`, `item-start`, `list-items`, all `*-range`/`pod-block`/`parse-pod`. 3) Tests prove both reasons: `blocks_test.cljc` (`with-redefs [ts/available? ...]` per `cst_ast_test.cljc:130-132`, plus a redefined `ts/blocks` for the unknown kind and an identity check that a pod exception propagates) and `anchors_test.cljc` gates `aligned-spans` the way its sibling tests gate the pod. 4) Grep `parse-native` across src+test+docs and fix the docstrings. 5) Update 04 §11.1: the blocks oracle is retired (decision 11), decision 13(a) tree-sitter wins. 6) Run validation.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- bb oracle
- bin/kimun include check

## Done When

_Name the observable condition that makes the task complete._

grep -rn parse-native src test docs/v2/04-superficie-markdown.md returns nothing; blocks/parse without pod raises :markdown/parser-unavailable; with pod, full suite behavior unchanged except decision-13(a) fence cases.
