(ns kimun.links.interface-test
  "Direct tests of the `links` component interface: pattern constants, stem,
   parser entry point and empty resolution."
  (:require [clojure.test :refer [deftest is]]
            [kimun.links.interface :as links]))

(deftest pattern-and-stem-helpers
  (is (some? links/link-pattern))
  (is (some? links/inline-predicate-pattern))
  (is (= [:store :path] links/source-order))
  (is (= "nota" (links/stem "/docs/nota.md")))
  (is (= "a" (links/stem "a"))))

(deftest parse-links-finds-wiki-and-predicate-links
  (is (= [] (links/parse-links "sin enlaces")))
  (let [ls (links/parse-links "[[a]] [p:: ![[b]]]" {"p" "HOW"})]
    (is (= [["b" :transclusion "p" "HOW"] ["a" :link nil nil]]
           (mapv (juxt :target :kind :predicate :w5h1-type) ls))))
  (is (= {:resolved false :reason :missing :candidates []}
         (links/resolve-target (constantly []) "x" "/p/a.md"))))
