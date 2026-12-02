(ns kimun.kernel.base.test-util
  "Minimal `defspec` over test.check's quick-check, because Babashka bundles
   clojure.test.check.{generators,properties} but not clojure-test."
  (:require [clojure.walk]
            [clojure.test :as t]
            [clojure.test.check :as tc]
            [clojure.test.check.generators :as gen]))

(def gen-text
  "Strings including combining characters, so NFC matters."
  (gen/one-of [gen/string
               (gen/fmap #(str "\u00e9" %) gen/string-alphanumeric)
               (gen/fmap #(str "e\u0301" %) gen/string-alphanumeric)]))

(def gen-atomic
  "Canonical atomic values."
  (gen/one-of [gen-text gen/large-integer gen/boolean (gen/return nil) gen/keyword]))

(def gen-content-value
  "Arbitrary canonical-admissible content (for canon tests)."
  (gen/recursive-gen
   (fn [inner]
     (gen/one-of [(gen/vector inner 0 4)
                  (gen/map gen/keyword inner {:max-elements 4})
                  (gen/set inner {:max-elements 4})]))
   gen-atomic))

(defn- env-long [k] #?(:clj (some-> (System/getenv k) parse-long) :default nil))

(defn run-property
  "quick-check of `prop` with `num-tests` trials. Two environment variables make
   a reported failure reproducible and a suite stressable without editing tests:
   SLDB_PROP_SEED (run with that seed: the :seed a failing defspec prints) and
   SLDB_PROP_SCALE (multiply the number of trials). Trial sizes cycle, so a seed
   reproduces a failure only with at least the trials of the reported run."
  [num-tests prop]
  (let [n (* num-tests (or (env-long "SLDB_PROP_SCALE") 1))]
    (if-some [seed (env-long "SLDB_PROP_SEED")]
      (tc/quick-check n prop :seed seed)
      (tc/quick-check n prop))))

(defmacro defspec
  "Defines a clojure.test test that runs `prop` with `num-tests` trials and
   fails with the shrunk counter-example when it does not pass (see
   `run-property` for re-running a reported seed)."
  [name num-tests prop]
  `(t/deftest ~name
     (let [r# (run-property ~num-tests ~prop)]
       (t/is (:pass? r#) (pr-str (select-keys r# [:num-tests :seed :fail :shrunk]))))))

(def tx-001-revision-ids
  "Revision id of test/fixtures/tx-001.edn under each store format. The fixtures
   pin the format-1 id (as :expected and as the :base of later plans). The
   format-2 id changed with the format-3 plan (docs/v2/14 §10): a resolved plan
   references the nodes it can by id, and the transaction id — hence the
   revision id — hashes that resolved plan."
  {1 "93fd0bca29b4f94b68464a6952b42b1464055a26dd3dec4c3d37173c8a985053"
   2 "2594415e6fd5bcc499c9fb658ac0e6b35a33b4da2440ace694d46d5d7ba23b44"})

(defn format-2-fixture
  "A fixture with every reference to the format-1 revision id of tx-001
   rewritten to its format-2 id (plans keep everything else)."
  [fx]
  (clojure.walk/postwalk-replace {(tx-001-revision-ids 1) (tx-001-revision-ids 2)} fx))
