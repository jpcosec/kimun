/-
  Kimun.Rings: Formalization of the ring order of data packages (`pkg.edn`):
  a package requires only packages of its own ring or a lower one.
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

end Kimun.Rings
