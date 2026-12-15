(ns kimun.code.interface-test
  "Direct tests of the `code` component interface: grammar tables, extension
   lookup, selectors and the language map."
  (:require [clojure.test :refer [deftest is]]
            [kimun.code.interface :as code]))

(deftest grammars-and-extension-lookup
  (is (= :python (:id code/python)))
  (is (= :javascript (:id code/javascript)))
  (is (= :typescript (:id code/typescript)))
  (is (= :tsx (:id code/tsx)))
  (is (= :sql (:id code/sql)))
  (is (= 5 (count code/all)))
  (is (= "py" (code/extension "src/a.py")))
  (is (= :python (:id (code/table-for "src/a.py"))))
  (is (nil? (code/table-for "src/a.md")))
  (is (= #{:symbol :docstring} code/selector-keys)))

(deftest selectors-and-language-maps
  (is (= {:key :symbol :path "Foo.bar"} (code/selector {:symbol "Foo.bar"})))
  (is (nil? (code/selector {:nope "Foo.bar"})))
  (is (= :python (:id (code/language code/python))))
  (is (= 5 (count code/languages)))
  (is (= "Hello" (code/cleandoc "Hello")))
  (is (= [] (code/matching-elements [] {:symbol "x"}))))
