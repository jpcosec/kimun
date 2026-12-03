/-
  Kimun.Rings: Formalization of the four-ring dependency lattice and the
  nine-module kernel DAG (`scripts/check_rings.clj`), proving strict
  acyclicity and ring monotonicity.
-/

namespace Kimun.Rings

/-- Package rings 0 through 4 (Kernel = R0 .. Faces/Migrators = R4). -/
inductive Ring where
  | r0 | r1 | r2 | r3 | r4
  deriving Repr, BEq, DecidableEq

/-- Numeric level of a ring. -/
def ringNum : Ring → Nat
  | .r0 => 0
  | .r1 => 1
  | .r2 => 2
  | .r3 => 3
  | .r4 => 4

/-- A consumer in ring `c` may depend on a package in ring `d` iff `d ≤ c`. -/
def ringAllows (c d : Ring) : Bool :=
  decide (ringNum d ≤ ringNum c)

theorem ringAllows_refl (r : Ring) : ringAllows r r = true := by
  cases r <;> decide

theorem ringAllows_trans {a b c : Ring} :
    ringAllows a b = true → ringAllows b c = true → ringAllows a c = true := by
  cases a <;> cases b <;> cases c <;> decide

theorem ringAllows_antisymm {a b : Ring} :
    ringAllows a b = true → ringAllows b a = true → a = b := by
  cases a <;> cases b <;> decide

/-- The nine modules of `kimun.kernel.*` (`scripts/check_rings.clj`). -/
inductive KernelMod where
  | base
  | ports
  | graph
  | query
  | trees
  | anchoring
  | projection
  | support
  | action
  deriving Repr, BEq, DecidableEq

/-- Exact module dependency permission matrix from `scripts/check_rings.clj`.
    Returns `true` when `src` may require a distinct module `tgt`. -/
def kernelAllows (src tgt : KernelMod) : Bool :=
  if src == tgt then false
  else if tgt == .base then true
  else match src, tgt with
  | .graph, .ports => true
  | .query, .graph => true
  | .trees, .graph => true
  | .trees, .ports => true
  | .anchoring, .trees => true
  | .anchoring, .graph => true
  | .anchoring, .ports => true
  | .projection, .trees => true
  | .projection, .graph => true
  | .projection, .anchoring => true
  | .projection, .ports => true
  | .support, .graph => true
  | .support, .query => true
  | .support, .anchoring => true
  | .action, .ports => true
  | .action, .graph => true
  | .action, .query => true
  | .action, .support => true
  | .action, .anchoring => true
  | _, _ => false

/-- Topological rank witness showing the kernel dependency relation is a strict DAG. -/
def kernelRank : KernelMod → Nat
  | .base => 0
  | .ports => 1
  | .graph => 2
  | .query => 3
  | .trees => 3
  | .anchoring => 4
  | .projection => 5
  | .support => 5
  | .action => 6

/-- Every allowed cross-module dependency strictly decreases topological rank. -/
theorem kernelAllows_decreases_rank (src tgt : KernelMod) :
    kernelAllows src tgt = true → kernelRank tgt < kernelRank src := by
  cases src <;> cases tgt <;> decide

/-- No kernel module may self-require across the dependency permission matrix. -/
theorem kernelAllows_irrefl (m : KernelMod) : kernelAllows m m = false := by
  cases m <;> decide

/-- Non-empty dependency path relation in the kernel graph. -/
inductive KernelPath : KernelMod → KernelMod → Prop where
  | step {a b : KernelMod} : kernelAllows a b = true → KernelPath a b
  | cons {a b c : KernelMod} : kernelAllows a b = true → KernelPath b c → KernelPath a c

/-- Along any dependency path from `a` to `b`, rank strictly decreases. -/
theorem kernelPath_decreases_rank {a b : KernelMod} (p : KernelPath a b) :
    kernelRank b < kernelRank a := by
  induction p with
  | step h => exact kernelAllows_decreases_rank _ _ h
  | cons h _ ih =>
      have h1 := kernelAllows_decreases_rank _ _ h
      omega

/-- Acyclicity: there is no dependency cycle in `kimun.kernel.*` (including
    no crossings from `ports` back to `base`, now resolved with `pending-crossings = {}`). -/
theorem kernel_acyclic (m : KernelMod) : ¬ KernelPath m m := by
  intro h
  have hlt := kernelPath_decreases_rank h
  exact Nat.lt_irrefl _ hlt

end Kimun.Rings
