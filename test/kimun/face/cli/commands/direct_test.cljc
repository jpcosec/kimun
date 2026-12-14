(ns kimun.face.cli.commands.direct-test
  "Direct tests of `kimun.face.cli.commands.direct`: model resolution errors, extra positional
   rejection and the missing-flag usage failures of extract/render/validate."
  (:require [clojure.test :refer [deftest is]]
            [kimun.face.cli.commands.direct :as direct]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest resolve-model-needs-a-model-and-reads-edn-paths
  (is (= :cli/usage (err-type #(direct/resolve-model nil {} {:cwd "/p"}))))
  (is (= :cli/usage (err-type #(direct/resolve-model "  " {} {:cwd "/p"}))))
  (is (= :docs/no-file (err-type #(direct/resolve-model "missing.edn" {} {:cwd "/p"})))))

(deftest dispatcher-rejects-extra-positionals
  (let [f (direct/dispatcher "extract")]
    (is (= :cli/usage (err-type #(f "TaskDoc" ["extra"] {:input "x.md"} {:cwd "/p"})))))
  (let [f (direct/dispatcher "render")]
    (is (= :cli/usage (err-type #(f "TaskDoc" ["extra"] {:data "x.json"} {:cwd "/p"}))))))

(deftest commands-need-their-input-flags-before-reading-the-project
  (with-redefs [direct/resolve-model (fn [_ _ _] {:model/name "M"})]
    (is (= :cli/usage (err-type #(direct/extract-cmd "M" {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(direct/render-cmd "M" {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(direct/validate-cmd "M" {} {:cwd "/p"}))))
    (is (= :cli/usage (err-type #(direct/validate-cmd "M" {:mode "nope"} {:cwd "/p"}))))))
