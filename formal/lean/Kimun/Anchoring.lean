/-
  Kimun.Anchoring: Formalization of anchor status collapse, support certainty
  state machine, monotonicity under degradation, standing replacement filtering,
  and consequence reachability (`src/kimun/kernel/support/support.cljc`).
-/

namespace Kimun.Anchoring

/-- Raw anchor resolution/comparison statuses from `kimun.kernel.anchoring.declared/states`. -/
inductive RawStatus where
  | resolved
  | anchored
  | mutated
  | ambiguous
  | unknown
  | missing
  | fileMissing
  | unresolved
  | unsupported
  deriving Repr, BEq, DecidableEq

/-- Collapsed support anchor statuses matching `support/anchor-status`. -/
inductive AnchorStatus where
  | resolved
  | changed
  | missing
  deriving Repr, BEq, DecidableEq

/-- Collapse raw anchor resolution status to Sostén's three-way status. -/
def anchorStatus : RawStatus → AnchorStatus
  | .resolved => .resolved
  | .anchored => .resolved
  | .mutated => .changed
  | .ambiguous => .changed
  | .unknown => .changed
  | .missing => .missing
  | .fileMissing => .missing
  | .unresolved => .missing
  | .unsupported => .missing

/-- Certainty levels of a node with at least one support. -/
inductive Certainty where
  | loose
  | moved
  | firm
  deriving Repr, BEq, DecidableEq

/-- Total order rank: `loose (0) < moved (1) < firm (2)`. -/
def certRank : Certainty → Nat
  | .loose => 0
  | .moved => 1
  | .firm => 2

/-- Count how many elements in `statuses` are `.resolved`. -/
def resolvedCount : List AnchorStatus → Nat
  | [] => 0
  | .resolved :: xs => resolvedCount xs + 1
  | _ :: xs => resolvedCount xs

/-- Pure certainty state calculation from `(same, total)` counts when `total > 0`. -/
def stateFromCounts (same total : Nat) : Certainty :=
  if same == total then .firm
  else if same > 0 then .moved
  else .loose

/-- Compute certainty state matching `kimun.kernel.support.support/state`.
    Returns `none` when a node has no supports. -/
def certaintyState : List AnchorStatus → Option Certainty
  | [] => none
  | xs => some (stateFromCounts (resolvedCount xs) xs.length)

theorem resolvedCount_le_length (xs : List AnchorStatus) : resolvedCount xs ≤ xs.length := by
  induction xs with
  | nil => simp [resolvedCount]
  | cons x xs ih =>
      cases x <;> simp [resolvedCount] <;> omega

theorem resolvedCount_eq_length_iff (xs : List AnchorStatus) :
    resolvedCount xs = xs.length ↔ ∀ s ∈ xs, s = .resolved := by
  induction xs with
  | nil => simp [resolvedCount]
  | cons x xs ih =>
      have hle := resolvedCount_le_length xs
      cases x <;> simp [resolvedCount, ih] <;> omega

theorem resolvedCount_eq_zero_iff (xs : List AnchorStatus) :
    resolvedCount xs = 0 ↔ ∀ s ∈ xs, s ≠ .resolved := by
  induction xs with
  | nil => simp [resolvedCount]
  | cons x xs ih =>
      cases x <;> simp [resolvedCount, ih]

/-- A node without supports has no certainty value. -/
theorem certaintyState_none_iff_nil (xs : List AnchorStatus) :
    certaintyState xs = none ↔ xs = [] := by
  cases xs <;> simp [certaintyState]

/-- Helper characterization for `.firm` in `stateFromCounts`. -/
theorem stateFromCounts_firm_iff {s t : Nat} :
    stateFromCounts s t = .firm ↔ s = t := by
  unfold stateFromCounts
  by_cases h : s = t <;> by_cases p : s > 0 <;> simp [beq_iff_eq, h, p]

/-- Helper characterization for `.loose` in `stateFromCounts` when `t > 0`. -/
theorem stateFromCounts_loose_iff {s t : Nat} (ht : t > 0) :
    stateFromCounts s t = .loose ↔ s = 0 := by
  unfold stateFromCounts
  by_cases h : s = t <;> by_cases p : s > 0 <;> simp [beq_iff_eq, h, p] <;> omega

/-- Certainty is `:firm` iff the node has supports and every support is `:resolved`. -/
theorem certaintyState_firm_iff (xs : List AnchorStatus) :
    certaintyState xs = some .firm ↔ xs ≠ [] ∧ ∀ s ∈ xs, s = .resolved := by
  cases xs with
  | nil => simp [certaintyState]
  | cons x xs =>
      simp only [certaintyState, Option.some.injEq, ne_eq, reduceCtorEq,
        not_false_eq_true, true_and]
      rw [stateFromCounts_firm_iff, resolvedCount_eq_length_iff]

/-- Certainty is `:loose` iff the node has supports and no support is `:resolved`. -/
theorem certaintyState_loose_iff (xs : List AnchorStatus) :
    certaintyState xs = some .loose ↔ xs ≠ [] ∧ ∀ s ∈ xs, s ≠ .resolved := by
  cases xs with
  | nil => simp [certaintyState]
  | cons x xs =>
      simp only [certaintyState, Option.some.injEq, ne_eq, reduceCtorEq,
        not_false_eq_true, true_and]
      have hpos : (x :: xs).length > 0 := Nat.zero_lt_succ _
      rw [stateFromCounts_loose_iff hpos, resolvedCount_eq_zero_iff]

/-- Pointwise degradation relation: `xs` dominates `ys`
    (every support resolved in `ys` was also resolved in `xs`). -/
inductive DomResolved : List AnchorStatus → List AnchorStatus → Prop where
  | nil : DomResolved [] []
  | cons {x y : AnchorStatus} {xs ys : List AnchorStatus} :
      (y = .resolved → x = .resolved) → DomResolved xs ys → DomResolved (x :: xs) (y :: ys)

theorem dom_length {xs ys : List AnchorStatus} (h : DomResolved xs ys) :
    xs.length = ys.length := by
  induction h with
  | nil => rfl
  | cons _ _ ih => simp [ih]

theorem dom_resolvedCount_le {xs ys : List AnchorStatus} (h : DomResolved xs ys) :
    resolvedCount ys ≤ resolvedCount xs := by
  induction h with
  | nil => simp [resolvedCount]
  | @cons x y xs ys hxy _ ih =>
      cases x <;> cases y <;> simp [resolvedCount] at *
      all_goals try omega
      all_goals exact absurd (hxy rfl) (by decide)

theorem stateFromCounts_mono {s₁ s₂ total : Nat} (hle : s₂ ≤ s₁) (hbound : s₁ ≤ total) :
    certRank (stateFromCounts s₂ total) ≤ certRank (stateFromCounts s₁ total) := by
  unfold stateFromCounts
  by_cases h1 : s₁ = total <;> by_cases h2 : s₂ = total <;>
    by_cases p1 : s₁ > 0 <;> by_cases p2 : s₂ > 0 <;>
    simp [beq_iff_eq, h1, h2, p1, p2, certRank] <;> omega

/-- Monotonicity theorem: if every support in `ys` is the same as or more degraded
    than the corresponding support in `xs`, the node's certainty rank never increases. -/
theorem certainty_monotone_degrade {xs ys : List AnchorStatus} (h : DomResolved xs ys) :
    ∀ cx cy, certaintyState xs = some cx → certaintyState ys = some cy → certRank cy ≤ certRank cx := by
  have hlen := dom_length h
  have hcnt := dom_resolvedCount_le h
  intro cx cy hx hy
  cases xs with
  | nil => simp [certaintyState] at hx
  | cons x xs' =>
      cases ys with
      | nil => simp at hlen
      | cons y ys' =>
          have hbound : resolvedCount (x :: xs') ≤ (x :: xs').length := resolvedCount_le_length _
          simp only [certaintyState, Option.some.injEq] at hx hy
          rw [← hx, ← hy, ← hlen]
          exact stateFromCounts_mono hcnt hbound

/-- Model of proposition records carrying `:id` and optional `:replaces`. -/
structure PropRef where
  id : String
  replaces : Option String
  deriving Repr, BEq, DecidableEq

/-- Exact IDs replaced by some proposition (`support/replaced-ids`). -/
def replacedIds (props : List PropRef) : List String :=
  props.filterMap PropRef.replaces

/-- Standing propositions exclude every ID present in `replacedIds` (`support/standing`). -/
def standingIds (props : List PropRef) (rowPropIds : List String) : List String :=
  let gone := replacedIds props
  rowPropIds.filter fun pid => !(gone.elem pid)

/-- No replaced proposition ID remains in `standingIds`. -/
theorem standing_excludes_replaced (props : List PropRef) (rowPropIds : List String) :
    ∀ pid ∈ standingIds props rowPropIds, ¬ (pid ∈ replacedIds props) := by
  intro pid hmem hin
  simp only [standingIds, List.mem_filter, Bool.not_eq_true'] at hmem
  have hbe : (replacedIds props).elem pid = true := List.elem_iff.mpr hin
  rw [hbe] at hmem
  have hcontra : true = false := hmem.2
  cases hcontra

end Kimun.Anchoring
