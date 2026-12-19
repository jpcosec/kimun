(ns kimun.architecture-self-index-test
  "Verifies that Kimun self-indexes its own namespaces via `kimun/architecture.clj`
   and answers architectural layers, cycles, and cross-ring boundaries over
   propositions without invoking `scripts/check_rings.clj`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.declare.interface.declare :as declare]
            [kimun.declare.interface.reading :as reading]
            [kimun.session.interface.session :as session]
            [kimun.ops.interface.sdk :as sdk]))

(defn- open-architecture-session
  "Evaluates `kimun/architecture.clj` against `components/*/src/**/*.cljc` and `bases/*/src/**/*.cljc` in memory."
  []
  (let [src {:file "kimun/architecture.clj" :text (slurp "kimun/architecture.clj")}
        decl-res (declare/read-project host/host [src])
        readers (declare/readers decl-res)
        files (->> (concat (fs/glob "components" "*/src/**/*.cljc") (fs/glob "components" "*/src/*.cljc") (fs/glob "bases" "*/src/**/*.cljc") (fs/glob "bases" "*/src/*.cljc")) (map str) distinct sort vec)
        {:keys [emitted errors]} (reading/run readers files {:read-now #(slurp %)})
        ops (mapv #(assoc % :op :assert) emitted)
        box (atom nil)
        sess (session/open {:sources [src]
                            :post-source-ops ops
                            :extra-fns (sdk/make-sdk-fns {:root "." :session-box box :allow-writes? false})})]
    (reset! box sess)
    {:session sess :files files :emitted emitted :errors errors}))

(defn- layer-index-of
  "Returns 0-based layer index of symbol-or-term `target` in `layers`, or nil."
  [layers target]
  (let [s (str target)
        short-s (str/replace s #"^term:" "")
        targets (set [s short-s])]
    (first
     (keep-indexed (fn [i layer]
                     (when (some #(contains? targets (str %)) layer)
                       i))
                   layers))))

(deftest kimun-self-indexes-rings-layers-and-acyclic-dependencies
  (let [{:keys [session files errors]} (open-architecture-session)]
    (try
      (is (empty? errors) (pr-str errors))
      (let [ev (fn [code] (:value (session/eval! session code)))
            ring-rows (ev "(q {:r \"kimun.architecture/in-ring\"})")
            ns->ring (into {}
                           (for [p ring-rows]
                             [(get-in p [:a :term]) (get-in p [:b :term])]))
            req-rows (ev "(q {:r \"kimun.architecture/requires-ns\"})")
            layers (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")]
        (testing "all component/base namespaces carry an architectural ring"
          (is (= (count files) (count ns->ring)))
          (is (empty? (filter #(= "module.other" (val %)) ns->ring)))
          (is (= "kernel.base" (get ns->ring "kimun.base.err")))
          (is (= "lib.declare" (get ns->ring "kimun.declare.declare")))
          (is (= "lib.models" (get ns->ring "kimun.models.projection")))
          (is (= "lib.rdf" (get ns->ring "kimun.rdf.turtle")))
          (is (= "face" (get ns->ring "kimun.cli.main"))))

        (testing "requires-ns graph is acyclic with kernel.base strictly before face.cli.main"
          (is (vector? layers))
          (is (> (count layers) 5))
          (let [base-idx (layer-index-of layers "kimun.base.err")
                cli-idx (layer-index-of layers "kimun.cli.main")]
            (is (some? base-idx))
            (is (some? cli-idx))
            (is (< base-idx cli-idx))))

        (testing "zero forbidden cross-ring requires exist in the self-indexed graph"
          (let [bad-edges
                (for [p req-rows
                      :let [from (get-in p [:a :term])
                            to (get-in p [:b :term])
                            rf (get ns->ring from)
                            rt (get ns->ring to)]
                      :when (and rf rt
                                 (or (and (str/starts-with? rf "kernel.")
                                          (not (str/starts-with? rt "kernel.")))
                                     (and (str/starts-with? rf "lib.")
                                          (#{"ops" "face"} rt))
                                     (and (= "ops" rf)
                                          (= "face" rt))))]
                  [from rf to rt])]
            (is (empty? bad-edges) (pr-str bad-edges)))))
      (finally
        (session/close! session)))))
