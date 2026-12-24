/-
  Kimun.Incremental: incremental updates equal a full rebuild.

  Two properties the code relies on to avoid rebuilding everything on every file
  change (2026-12-09):

  1. Datalog indexes (`kimun.kernel.query.datalog/apply-delta-to-indexes`): an index
     is a re-encoding of the set of datoms of a db. Retracting the datoms that are
     no longer there and adding the new ones gives exactly the datoms of the new
     db. Bridge: `incremental-indexes-equal-a-full-rebuild`
     (`components/query/test/kimun/query/datalog_test.cljc`).

  2. Projection ingest (`kimun.project-session.core/refresh-projections`): a projected
     document's output depends only on its own text and on the project's
     `id → path` map. With the same map, re-reading only the changed documents
     and keeping the previous output of the rest equals re-reading all of them.
     The code falls back to a full ingest whenever the map changes. Bridge:
     `projection-sync-reads-only-what-changed`
     (`components/project-session/test/kimun/project_session/incremental_test.cljc`).
-/

namespace Kimun.Incremental

/-! ## 1. Index delta -/

section IndexDelta

variable {α : Type} [DecidableEq α]

/-- Datoms of `old` that are not in `new`: what the delta retracts. -/
def retracted (old new : List α) : List α :=
  old.filter (fun x => decide (x ∉ new))

/-- Datoms of `new` that are not in `old`: what the delta adds. -/
def added (old new : List α) : List α :=
  new.filter (fun x => decide (x ∉ old))

/-- The incremental index: `old` without the retracted datoms, plus the added ones. -/
def applyDelta (old new : List α) : List α :=
  old.filter (fun x => decide (x ∉ retracted old new)) ++ added old new

/-- The incremental index holds exactly the datoms of the rebuilt one. -/
theorem applyDelta_mem_iff (old new : List α) (d : α) :
    d ∈ applyDelta old new ↔ d ∈ new := by
  unfold applyDelta retracted added
  by_cases h1 : d ∈ old <;> by_cases h2 : d ∈ new <;>
    simp_all [List.mem_append, List.mem_filter]

/-- An unchanged db leaves the index as it was. -/
theorem applyDelta_same (xs : List α) (d : α) :
    d ∈ applyDelta xs xs ↔ d ∈ xs :=
  applyDelta_mem_iff xs xs d

end IndexDelta

/-! ## 2. Projection ingest of the changed documents only -/

section ProjectionIngest

variable {P T I O : Type} [DecidableEq P]

/-- Full ingest: every linked document `p` read from its `text` with the id map `ids`. -/
def ingestAll (read : T → I → O) (docs : List P) (text : P → T) (ids : I) :
    List (P × O) :=
  docs.map (fun p => (p, read (text p) ids))

/-- Incremental ingest: re-read the `changed` documents, keep `prev` for the rest. -/
def ingestChanged (read : T → I → O) (docs : List P) (text : P → T) (ids : I)
    (changed : List P) (prev : P → O) : List (P × O) :=
  docs.map (fun p => (p, if p ∈ changed then read (text p) ids else prev p))

/-- With the same id map, when `prev` is the previous read of the old texts and only
    `changed` documents changed text, the incremental ingest equals the full one. -/
theorem ingestChanged_eq_ingestAll (read : T → I → O) (docs : List P)
    (oldText text : P → T) (ids : I) (changed : List P) (prev : P → O)
    (hprev : ∀ p, prev p = read (oldText p) ids)
    (hsame : ∀ p, p ∉ changed → text p = oldText p) :
    ingestChanged read docs text ids changed prev = ingestAll read docs text ids := by
  unfold ingestChanged ingestAll
  induction docs with
  | nil => rfl
  | cons p ps ih =>
    simp only [List.map_cons, ih]
    by_cases h : p ∈ changed
    · simp [h]
    · simp [h, hprev, hsame p h]

end ProjectionIngest

end Kimun.Incremental
