(ns kimun.clojure.interface-test
  "Direct tests of the `clojure` component interface: selector parsing, locator
   validation and language registration re-exported from `kimun.clojure.anchors`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.clojure.interface :as clj]
            [kimun.clojure.anchors :as anchors]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest selector-parsing-and-language-registration
  (is (= {:key :defn :name "foo"} (anchors/element-selector {:defn "foo"})))
  (is (= :clojure (:id clj/language)))
  (is (true? ((:accepts? clj/language) "src/a.clj")))
  (is (true? ((:accepts? clj/language) "src/a.cljc")))
  (is (false? ((:accepts? clj/language) "src/a.cljs"))))

(deftest read-locator-accepts-selectors-and-rejects-bad-ones
  (is (= {:kind :definition :locator {:defn "foo"}}
         (anchors/read-locator "at" "src/a.clj" [{:defn "foo"}])))
  (is (= {:kind :docstring :locator {:docstring "foo"}}
         (anchors/read-locator "at" "src/a.clj" [{:docstring "foo"}])))
  (is (nil? (anchors/read-locator "at" "src/a.clj" [["x"]])))
  (is (= :declare/bad-locator
         (err-type #(anchors/read-locator "at" "src/a.clj" [{:nope "x"}])))))
