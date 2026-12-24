/-
  Kimun.Classes: Formalization of pure EDN class/mixin slot stripping (`compact-instance`)
  and default hydration (`expand-instance` / `match-class`) bounds & lossless roundtrip
  (the Clojure component `triple-class`, removed: see git history).
-/

namespace Kimun.Classes

/-- Key lookup over association list entries `(key, value)`. -/
def lookupKey (k : String) : List (String × String) → Option String
  | [] => none
  | (k', v) :: rest => if k == k' then some v else lookupKey k rest

/-- Drops every slot whose key/value matches the inherited class default (`compact-instance`). -/
def stripDefaults (defaults slots : List (String × String)) : List (String × String) :=
  slots.filter (fun kv => lookupKey kv.1 defaults != some kv.2)

/-- Inherited default entries whose keys are absent from `slots`. -/
def missingDefaults (defaults slots : List (String × String)) : List (String × String) :=
  defaults.filter (fun kv => (lookupKey kv.1 slots).isNone)

/-- Expands `slots` by appending any missing inherited class defaults (`expand-instance`). -/
def hydrateDefaults (defaults slots : List (String × String)) : List (String × String) :=
  slots ++ missingDefaults defaults slots

/-- Uniqueness predicate on association list keys. -/
def NoDupKeys : List (String × String) → Prop
  | [] => True
  | (k, _) :: rest => lookupKey k rest = none ∧ NoDupKeys rest

/-- Stripping matching defaults never increases slot triple count. -/
theorem stripDefaults_length_le (defaults slots : List (String × String)) :
    (stripDefaults defaults slots).length ≤ slots.length :=
  List.length_filter_le _ _

/-- Compaction and expansion are deterministic pure functions. -/
theorem compact_expand_deterministic (defaults slots : List (String × String)) :
    hydrateDefaults defaults (stripDefaults defaults slots) =
      hydrateDefaults defaults (stripDefaults defaults slots) :=
  rfl

theorem lookupKey_append (k : String) (xs ys : List (String × String)) :
    lookupKey k (xs ++ ys) =
      match lookupKey k xs with
      | some v => some v
      | none => lookupKey k ys := by
  induction xs with
  | nil => rfl
  | cons kv rest ih =>
      rcases kv with ⟨k', v⟩
      simp only [List.cons_append, lookupKey]
      by_cases h : (k == k') = true
      · simp [h]
      · simp [h, ih]

theorem lookupKey_filter_eq (k : String) (p : String × String → Bool)
    (xs : List (String × String)) (hnd : NoDupKeys xs) :
    lookupKey k (xs.filter p) =
      match lookupKey k xs with
      | some v => if p (k, v) then some v else none
      | none => none := by
  induction xs with
  | nil => rfl
  | cons kv rest ih =>
      rcases kv with ⟨k', v⟩
      rcases hnd with ⟨hnotin, hrest⟩
      have ih' := ih hrest
      by_cases hkk' : (k == k') = true
      · have heq : k = k' := beq_iff_eq.mp hkk'
        subst heq
        simp only [List.filter_cons, lookupKey, beq_self_eq_true, ↓reduceIte]
        cases hp : p (k, v)
        · simp [ih', hnotin]
        · simp [lookupKey]
      · simp only [List.filter_cons, lookupKey, hkk']
        cases hp : p (k', v)
        · simp [ih']
        · simp [lookupKey, hkk', ih']

/-- Case-analysis helper over `Option String` slots and defaults. -/
private theorem option_roundtrip (s d : Option String) :
    (match (match s with
            | some v => if (d != some v) = true then some v else none
            | none => none) with
     | some v => some v
     | none =>
       match d with
       | some v =>
         if (match s with
             | some v => if (d != some v) = true then some v else none
             | none => none).isNone = true then some v else none
       | none => none) =
    (match s with
     | some v => some v
     | none =>
       match d with
       | some v => if s.isNone = true then some v else none
       | none => none) := by
  cases s with
  | none => cases d <;> rfl
  | some sv =>
      cases d with
      | none => rfl
      | some dv =>
          by_cases h : dv = sv
          · subst h; simp
          · simp [h]

/-- Lossless roundtrip: compacting defaults away and hydrating back preserves exact
    slot lookup for every unique-keyed slot map and inherited default table. -/
theorem strip_then_hydrate_preserves_lookup
    (defaults slots : List (String × String))
    (hslots : NoDupKeys slots) (hdefs : NoDupKeys defaults) (k : String) :
    lookupKey k (hydrateDefaults defaults (stripDefaults defaults slots)) =
      lookupKey k (hydrateDefaults defaults slots) := by
  have h1 := lookupKey_filter_eq k (fun kv => lookupKey kv.1 defaults != some kv.2) slots hslots
  have h2 := lookupKey_filter_eq k (fun kv => (lookupKey kv.1 (slots.filter (fun kv => lookupKey kv.1 defaults != some kv.2))).isNone) defaults hdefs
  have h3 := lookupKey_filter_eq k (fun kv => (lookupKey kv.1 slots).isNone) defaults hdefs
  simp only [hydrateDefaults, stripDefaults, missingDefaults, lookupKey_append, h2, h3]
  simp only [h1]
  exact option_roundtrip (lookupKey k slots) (lookupKey k defaults)

end Kimun.Classes
