(ns kimun.formal-bridge-test
  "The Lean proofs under `formal/lean/` name, after `Bridge:`, the Clojure test that
   checks the code against the theorem (a backticked test name, then its backticked
   file). Each named test must exist in its file, so a proof cannot silently lose
   its tie to the code."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(defn- bridges
  "`[lean-file test-name test-file]` for every `Bridge:` in the Lean sources."
  []
  (for [f (fs/glob "formal/lean/Kimun" "*.lean")
        [_ test-name test-file] (re-seq #"Bridge:\s*`([^`]+)`\s*\(`([^`]+)`\)" (slurp (str f)))]
    [(str (fs/file-name f)) test-name test-file]))

(deftest every-lean-bridge-names-an-existing-test
  (let [bs (bridges)]
    (is (seq bs) "at least one Lean proof is bridged to a test")
    (doseq [[lean test-name test-file] bs]
      (testing (str lean " → " test-name)
        (is (fs/exists? test-file) (str test-file " does not exist"))
        (when (fs/exists? test-file)
          (is (str/includes? (slurp test-file) (str "(deftest " test-name))
              (str test-name " is not a deftest in " test-file)))))))
