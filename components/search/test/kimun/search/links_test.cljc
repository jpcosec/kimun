(ns kimun.search.links-test
  "`lint-links-project`: unresolved `[[links]]` of the project's Markdown, leaving out
   the documents a `:exclude` glob of kimun.include.edn claims, and saying how many
   were left out."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.search.interface.search :as search]
            [kimun.test-util.interface :as ktu]))

(deftest lint-links-project-skips-documents-matching-exclude
  (let [dir (str (ktu/temp-dir "kimun-lint-links-"))]
    (fs/create-dirs (fs/path dir "docs" "externas"))
    (spit (str (fs/path dir "docs" "externas" "copia.md")) "# Copia\n\nVer [[one-page]].\n")
    (spit (str (fs/path dir "docs" "live.md")) "# Live\n\nVer [[falta]].\n")
    (spit (str (fs/path dir "kimun.include.edn"))
          (pr-str {:include/version 1 :models [] :documents [] :exclude ["docs/externas/**"]}))
    (let [res (search/lint-links-project dir)]
      (is (= 1 (:count res)))
      (is (= 1 (:excluded res)) "one document was left out by :exclude")
      (is (= [{:doc "docs/live.md"}] (mapv #(select-keys % [:doc]) (:problems res)))))
    (testing "without :exclude both are reported"
      (fs/delete (fs/path dir "kimun.include.edn"))
      (let [res (search/lint-links-project dir)]
        (is (= 2 (:count res)))
        (is (= 0 (:excluded res)))))))
