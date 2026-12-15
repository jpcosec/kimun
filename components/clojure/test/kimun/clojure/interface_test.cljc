(ns kimun.clojure.interface-test
  "Direct tests of the `clojure` component interface: selector parsing, locator
   validation and language registration re-exported from `kimun.clojure.anchors`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.clojure.interface :as clj]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest selector-parsing-and-language-registration
  (is (= {:key :defn :name "foo"} (clj/element-selector {:defn "foo"})))
  (is (= "foo" (clj/selector {:defn "foo"})))
  (is (nil? (clj/selector {:def "foo"})))
  (is (= :clojure (:id clj/language)))
  (is (true? ((:accepts? clj/language) "src/a.clj")))
  (is (true? ((:accepts? clj/language) "src/a.cljc")))
  (is (false? ((:accepts? clj/language) "src/a.cljs"))))

(deftest read-locator-accepts-selectors-and-rejects-bad-ones
  (is (= {:kind :definition :locator {:defn "foo"}}
         (clj/read-locator "at" "src/a.clj" [{:defn "foo"}])))
  (is (= {:kind :docstring :locator {:docstring "foo"}}
         (clj/read-locator "at" "src/a.clj" [{:docstring "foo"}])))
  (is (nil? (clj/read-locator "at" "src/a.clj" [["x"]])))
  (is (= :declare/bad-locator
         (err-type #(clj/read-locator "at" "src/a.clj" [{:nope "x"}])))))
