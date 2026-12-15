(ns kimun.lib.markdown.blocks-test
  "M3/decision 11: the block layer has one reader, the tree-sitter pod
   (`kimun.lib.markdown.blocks`, docs/v2/04 §11.1). These tests pin the two
   gaps that are this namespace's own contractual failure — no pod, and a pod
   block kind with no counterpart — as the typed error `cst-ast` raises, so a
   caller sees one failure shape for 'there is no Markdown reading. The pod's
   own exceptions are not this layer's to translate."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.lib.markdown.blocks :as blocks]))

(defn- raised
  "The ex-info `f` throws, or nil: the typed-error helpers are the assertion."
  [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e e)))

(deftest without-the-pod-there-is-no-block-reading
  (with-redefs [ts/available? (constantly false)]
    (let [e (raised #(blocks/parse "# T\n\npara\n"))]
      (is (some? e) "no fallback parser answers in its place")
      (is (= :markdown/parser-unavailable (:type (ex-data e))))
      (is (= :pod-missing (:reason (ex-data e))) "the reason distinguishes the two gaps")
      (is (re-find #"KIMUN_POD" (ex-message e)) "it says how to point at the pod")
      (is (some? (:pod (ex-data e))) "it names the pod it looked for"))
    (testing "parse-pod raises too: `parse` is not the only door"
      (is (= :markdown/parser-unavailable (:type (ex-data (raised #(blocks/parse-pod "x\n")))))))))

(deftest a-pod-kind-with-no-counterpart-raises-rather-than-reads-again
  (with-redefs [ts/available? (constantly true)
                ts/blocks (fn [_] [{:type "definitely_not_a_block_kind"
                                    :start_point [0 0] :end_point [1 0]}])]
    (let [e (raised #(blocks/parse "texto\n"))]
      (is (some? e) "an unknown kind never becomes a second reading of the text")
      (is (= :markdown/parser-unavailable (:type (ex-data e))) "same keyword as the missing pod")
      (is (= :unknown-block-kind (:reason (ex-data e))))
      (is (= "definitely_not_a_block_kind" (:kind (ex-data e))) "the kind is in the detail")
      (is (re-find #"definitely_not_a_block_kind" (ex-message e))))))

(deftest the-pod-exception-propagates-unchanged
  (let [boom (ex-info "pod crashed" {:exit 3})]
    (with-redefs [ts/available? (constantly true)
                  ts/blocks (fn [_] (throw boom))]
      (is (identical? boom (raised #(blocks/parse "texto\n")))
          "only the unavailable check and a nil kind raise here; the pod's error is its own"))))
