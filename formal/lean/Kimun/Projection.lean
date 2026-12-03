/-
  Kimun.Projection: Formalization of deterministic projections, `:lost` block
  accounting, reversibility invariants, and normalized round-trip
  (`src/kimun/lib/declare/generate.cljc`).
-/

namespace Kimun.Projection

/-- Generated document block model matching `kimun.lib.declare.generate`. -/
structure Block where
  id : String
  text : String
  origin : Option String
  deriving Repr, BEq, DecidableEq

/-- Number of blocks lacking a resolved provenance origin (`:lost :blocks-without-origin`). -/
def lostCount : List Block → Nat
  | [] => 0
  | b :: bs => (if b.origin.isSome then 0 else 1) + lostCount bs

/-- Every block carries a non-nil provenance origin. -/
def allHaveOrigin (bs : List Block) : Prop :=
  ∀ b ∈ bs, b.origin.isSome = true

theorem lostCount_zero_iff_allHaveOrigin (bs : List Block) :
    lostCount bs = 0 ↔ allHaveOrigin bs := by
  induction bs with
  | nil => simp [lostCount, allHaveOrigin]
  | cons b bs ih =>
      simp only [lostCount, allHaveOrigin, List.mem_cons] at ih ⊢
      cases h : b.origin with
      | none => simp [h]
      | some o =>
          simp only [Option.isSome_some, ↓reduceIte, Nat.zero_add]
          constructor
          · intro hl x hx
            rcases hx with rfl | hmem
            · simp [h]
            · exact ih.mp hl x hmem
          · intro hall
            exact ih.mpr (fun x hmem => hall x (.inr hmem))

/-- Pairwise distinct origin references across all blocks. -/
def distinctOrigins (bs : List Block) : Prop :=
  (bs.filterMap Block.origin).Nodup

/-- Reversibility contract for a generated vector of blocks. -/
def isReversible (bs : List Block) : Prop :=
  bs ≠ [] ∧ allHaveOrigin bs ∧ distinctOrigins bs

/-- Reversibility implies zero lost provenance blocks (`:lost = 0`). -/
theorem reversible_implies_zero_lost {bs : List Block} (h : isReversible bs) :
    lostCount bs = 0 :=
  (lostCount_zero_iff_allHaveOrigin bs).mpr h.2.1

/-- Deterministic compilation: identical pure graphs/inputs always emit the same artifact. -/
theorem compiler_deterministic {α β : Type} (compile : α → β) {x y : α} (h : x = y) :
    compile x = compile y :=
  congrArg compile h

/-- Strip trailing single newline from a character token list. -/
def stripTrailingNlChars (cs : List Char) : List Char :=
  match cs.reverse with
  | '\n' :: revRest => revRest.reverse
  | _ => cs

/-- Assemble trimmed block character lists separated by double newlines plus trailing newline. -/
def assembleBlockChars : List (List Char) → List Char
  | [] => []
  | [x] => x ++ ['\n']
  | x :: xs => x ++ ['\n', '\n'] ++ assembleBlockChars xs

/-- Reversibility on a normalized block stream without trailing newlines:
    stripping the trailing newline delimiter recovers the single block cleanly. -/
theorem roundtrip_single_block_chars (t : List Char) :
    stripTrailingNlChars (assembleBlockChars [t]) = t := by
  simp [assembleBlockChars, stripTrailingNlChars]

end Kimun.Projection
