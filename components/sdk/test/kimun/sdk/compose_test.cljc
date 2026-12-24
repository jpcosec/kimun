(ns kimun.sdk.compose-test
  "Tests of composing SDK groups."
  (:require [clojure.test :refer [deftest is]]
            [kimun.sdk.interface :as sdk]))

(def ^:private greet
  {:name "greet" :catalog [{:name "greet"}] :fns (fn [{:keys [root]}] {'greet (fn [] root)})})

(deftest compose-joins-the-groups-and-lists-only-their-catalog
  (let [fns ((sdk/compose [greet] ["repl"]) {:root "r"})
        answer ((get fns 'sdk-catalog))]
    (is (= "r" ((get fns 'greet))))
    (is (= ["repl"] (:repl answer)))
    (is (= ["sdk-catalog" "greet"] (mapv :name (:sdk answer))))))

(deftest a-repeated-name-is-rejected
  (let [err (fn [thunk] (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))]
    (is (= :sdk/duplicate-name (err #(sdk/compose [greet greet] []))))
    (is (= :sdk/duplicate-name
           (err #((sdk/compose [greet (assoc greet :catalog [])] []) {}))))))
