/-
  Kimun.Canon: Formalization of canonical-bytes normalization, sorted printing,
  and determinism invariants (cf. `src/kimun/kernel/base/canon.cljc`).
-/

namespace Kimun.Canon

/-- Canonical value domain admitted by `kimun.kernel.base.canon`. -/
inductive CVal where
  | cnil
  | cbool (b : Bool)
  | cint (n : Int)
  | cstr (s : String)
  | cvec (xs : List CVal)
  | cset (xs : List CVal)
  | cmap (ps : List (CVal × CVal))
  deriving Repr, BEq

mutual
  /-- Step 1 of canonical-bytes: recursively apply string NFC normalization. -/
  def normalize (nfc : String → String) : CVal → CVal
    | .cnil => .cnil
    | .cbool b => .cbool b
    | .cint n => .cint n
    | .cstr s => .cstr (nfc s)
    | .cvec xs => .cvec (normalizeList nfc xs)
    | .cset xs => .cset (normalizeList nfc xs)
    | .cmap ps => .cmap (normalizePairs nfc ps)

  /-- Element-wise normalization for lists of `CVal`. -/
  def normalizeList (nfc : String → String) : List CVal → List CVal
    | [] => []
    | x :: xs => normalize nfc x :: normalizeList nfc xs

  /-- Key/value normalization for association pairs. -/
  def normalizePairs (nfc : String → String) : List (CVal × CVal) → List (CVal × CVal)
    | [] => []
    | (k, v) :: ps => (normalize nfc k, normalize nfc v) :: normalizePairs nfc ps
end

mutual
  /-- Normalization is idempotent whenever the underlying host `nfc` is idempotent. -/
  theorem normalize_idempotent
      (nfc : String → String)
      (h_nfc : ∀ s, nfc (nfc s) = nfc s) :
      ∀ v : CVal, normalize nfc (normalize nfc v) = normalize nfc v
    | .cnil => rfl
    | .cbool _ => rfl
    | .cint _ => rfl
    | .cstr s => by simp [normalize, h_nfc s]
    | .cvec xs => by simp [normalize, normalizeList_idempotent nfc h_nfc xs]
    | .cset xs => by simp [normalize, normalizeList_idempotent nfc h_nfc xs]
    | .cmap ps => by simp [normalize, normalizePairs_idempotent nfc h_nfc ps]

  theorem normalizeList_idempotent
      (nfc : String → String)
      (h_nfc : ∀ s, nfc (nfc s) = nfc s) :
      ∀ xs : List CVal, normalizeList nfc (normalizeList nfc xs) = normalizeList nfc xs
    | [] => rfl
    | x :: xs => by
        simp [normalizeList, normalize_idempotent nfc h_nfc x, normalizeList_idempotent nfc h_nfc xs]

  theorem normalizePairs_idempotent
      (nfc : String → String)
      (h_nfc : ∀ s, nfc (nfc s) = nfc s) :
      ∀ ps : List (CVal × CVal), normalizePairs nfc (normalizePairs nfc ps) = normalizePairs nfc ps
    | [] => rfl
    | (k, v) :: ps => by
        simp [normalizePairs, normalize_idempotent nfc h_nfc k,
              normalize_idempotent nfc h_nfc v, normalizePairs_idempotent nfc h_nfc ps]
end

/-- Lexicographic key comparison on printed canonical strings (`String.le` via `Ord.compare`). -/
def strLe (a b : String) : Bool :=
  a ≤ b

/-- Insert a string in ascending canonical order, deduplicating exact duplicates
    (models collapsed canonical sets after NFC normalization). -/
def insertStrSorted (x : String) : List String → List String
  | [] => [x]
  | y :: ys =>
      if x == y then y :: ys
      else if x ≤ y then x :: y :: ys
      else y :: insertStrSorted x ys

/-- Canonical sort + deduplication for printed set elements. -/
def sortStrDedup : List String → List String
  | [] => []
  | x :: xs => insertStrSorted x (sortStrDedup xs)

/-- Insert a `(canonKey, canonVal)` pair ordered ascending by canonical key string. -/
def insertEntrySorted (p : String × String) : List (String × String) → List (String × String)
  | [] => [p]
  | q :: qs =>
      if p.1 ≤ q.1 then p :: q :: qs
      else q :: insertEntrySorted p qs

/-- Canonical sort for map entries by their canonical printed keys. -/
def sortEntriesByKey : List (String × String) → List (String × String)
  | [] => []
  | p :: ps => insertEntrySorted p (sortEntriesByKey ps)

/-- Sortedness predicate for lists ordered by a boolean relation `r`. -/
inductive SortedBy {α : Type} (r : α → α → Prop) : List α → Prop where
  | nil : SortedBy r []
  | single (a : α) : SortedBy r [a]
  | cons {a b : α} {t : List α} : r a b → SortedBy r (b :: t) → SortedBy r (a :: b :: t)

/-- Join parts with single spaces inside delimiters `openDelim` and `closeDelim`. -/
def joinDelim (openDelim closeDelim : String) (parts : List String) : String :=
  openDelim ++ String.intercalate " " parts ++ closeDelim

mutual
  /-- Step 2 of `canonical-bytes` over a `CVal` assumed already NFC-normalized. -/
  def printCanon : CVal → String
    | .cnil => "nil"
    | .cbool true => "true"
    | .cbool false => "false"
    | .cint n => toString n
    | .cstr s => "\"" ++ s ++ "\""
    | .cvec xs => joinDelim "[" "]" (printCanonList xs)
    | .cset xs => joinDelim "#{" "}" (sortStrDedup (printCanonList xs))
    | .cmap ps =>
        let rendered := sortEntriesByKey (printCanonPairs ps)
        joinDelim "{" "}" (rendered.map fun (k, v) => k ++ " " ++ v)

  def printCanonList : List CVal → List String
    | [] => []
    | x :: xs => printCanon x :: printCanonList xs

  def printCanonPairs : List (CVal × CVal) → List (String × String)
    | [] => []
    | (k, v) :: ps => (printCanon k, printCanon v) :: printCanonPairs ps
end

/-- Steps 1-2 of `canonical-bytes`: normalize strings first, then print canonically. -/
def canonStr (nfc : String → String) (v : CVal) : String :=
  printCanon (normalize nfc v)

/-- Determinism: identical inputs always produce byte-for-byte identical canonical EDN. -/
theorem canonStr_deterministic (nfc : String → String) {v₁ v₂ : CVal} (h : v₁ = v₂) :
    canonStr nfc v₁ = canonStr nfc v₂ :=
  congrArg (canonStr nfc) h

/-- Re-normalizing before `canonStr` never alters the canonical string when `nfc` is idempotent. -/
theorem canonStr_normalize_invariant
    (nfc : String → String)
    (h_nfc : ∀ s, nfc (nfc s) = nfc s)
    (v : CVal) :
    canonStr nfc (normalize nfc v) = canonStr nfc v := by
  simp [canonStr, normalize_idempotent nfc h_nfc v]

/-- Membership preservation for `insertStrSorted`. -/
theorem mem_insertStrSorted (x y : String) (xs : List String) :
    x ∈ insertStrSorted y xs ↔ x = y ∨ x ∈ xs := by
  induction xs with
  | nil => simp [insertStrSorted]
  | cons z zs ih =>
      simp only [insertStrSorted]
      split
      · rename_i h_eq
        have heq : y = z := beq_iff_eq.mp h_eq
        subst heq
        simp
      · split
        · simp [List.mem_cons]
        · simp only [List.mem_cons, ih]
          exact ⟨fun h => match h with
                         | .inl h1 => .inr (.inl h1)
                         | .inr (.inl h2) => .inl h2
                         | .inr (.inr h3) => .inr (.inr h3),
                 fun h => match h with
                         | .inl h1 => .inr (.inl h1)
                         | .inr (.inl h2) => .inl h2
                         | .inr (.inr h3) => .inr (.inr h3)⟩

/-- Canonical set sorting preserves exact set membership (with duplicate collapse). -/
theorem mem_sortStrDedup (x : String) (xs : List String) :
    x ∈ sortStrDedup xs ↔ x ∈ xs := by
  induction xs with
  | nil => simp [sortStrDedup]
  | cons y ys ih =>
      simp only [sortStrDedup, mem_insertStrSorted, ih, List.mem_cons]

end Kimun.Canon
