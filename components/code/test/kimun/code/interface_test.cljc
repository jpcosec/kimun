(ns kimun.code.interface-test
  "Direct tests of the `code` component sub-interfaces and modules (`D2`)."
  (:require [clojure.test :refer [deftest is]]
            [kimun.code.anchors :as impl-anchors]
            [kimun.code.grammars :as grammars]
            [kimun.code.interface.anchors :as anchors]))

(deftest grammars-and-extension-lookup
  (is (= :python (:id grammars/python)))
  (is (= :javascript (:id grammars/javascript)))
  (is (= :typescript (:id grammars/typescript)))
  (is (= :tsx (:id grammars/tsx)))
  (is (= :sql (:id grammars/sql)))
  (is (= 5 (count grammars/all)))
  (is (= "py" (impl-anchors/extension "src/a.py")))
  (is (= :python (:id (anchors/table-for "src/a.py"))))
  (is (nil? (anchors/table-for "src/a.md")))
  (is (= #{:symbol :docstring} impl-anchors/selector-keys)))

(deftest selectors-and-language-maps
  (is (= {:key :symbol :path "Foo.bar"} (impl-anchors/selector {:symbol "Foo.bar"})))
  (is (nil? (impl-anchors/selector {:nope "Foo.bar"})))
  (is (= :python (:id (impl-anchors/language grammars/python))))
  (is (= 5 (count anchors/languages)))
  (is (= "Hello" (impl-anchors/cleandoc "Hello")))
  (is (= [] (impl-anchors/matching-elements [] {:symbol "x"}))))
