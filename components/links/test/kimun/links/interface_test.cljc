(ns kimun.links.interface-test
  "Direct tests of the `links` component modules (`D2`)."
  (:require [clojure.test :refer [deftest is]]
            [kimun.links.interface.recovery :as recovery]
            [kimun.links.parser :as parser]
            [kimun.links.resolver :as resolver]))

(deftest pattern-and-stem-helpers
  (is (some? parser/link-pattern))
  (is (some? parser/inline-predicate-pattern))
  (is (= [:store :path] resolver/source-order))
  (is (= "nota" (recovery/stem "/docs/nota.md")))
  (is (= "a" (recovery/stem "a"))))

(deftest parse-links-finds-wiki-and-predicate-links
  (is (= [] (parser/parse-links "sin enlaces")))
  (let [ls (parser/parse-links "[[a]] [p:: ![[b]]]" {"p" "HOW"})]
    (is (= [["b" :transclusion "p" "HOW"] ["a" :link nil nil]]
           (mapv (juxt :target :kind :predicate :w5h1-type) ls))))
  (is (= {:resolved false :reason :missing :candidates []}
         (resolver/resolve-target (constantly []) "x" "/p/a.md"))))
