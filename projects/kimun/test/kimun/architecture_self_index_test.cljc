(ns kimun.architecture-self-index-test
  "Verifies that Kimun self-indexes its own namespaces via `kimun/architecture.clj`
   and answers which brick each belongs to and that their dependencies have no cycle."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.sdk :as service-sdk]
            [kimun.declaration.interface :as declare]
            [kimun.host.interface :as host]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.reading :as reading]))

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
                            :extra-fns (service-sdk/fns {:root "." :session-box box :allow-writes? false})})]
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

(deftest kimun-self-indexes-bricks-and-acyclic-dependencies
  (let [{:keys [session files errors]} (open-architecture-session)]
    (try
      (is (empty? errors) (pr-str errors))
      (let [ev (fn [code] (:value (session/eval! session code)))
            ns->brick (into {}
                            (for [p (ev "(q {:r \"kimun.architecture/in-brick\"})")]
                              [(get-in p [:a :term]) (get-in p [:b :term])]))
            layers (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")]
        (testing "every component/base namespace belongs to a brick"
          (is (= (count files) (count ns->brick)))
          (is (= "kernel" (get ns->brick "kimun.kernel.err")))
          (is (= "rdf" (get ns->brick "kimun.rdf.turtle")))
          (is (= "cli" (get ns->brick "kimun.cli.main"))))
        (testing "requires-ns is acyclic, with base.err before cli.main"
          (is (vector? layers))
          (is (> (count layers) 5))
          (let [base-idx (layer-index-of layers "kimun.kernel.err")
                cli-idx (layer-index-of layers "kimun.cli.main")]
            (is (some? base-idx))
            (is (some? cli-idx))
            (is (< base-idx cli-idx)))))
      (finally
        (session/close! session)))))
