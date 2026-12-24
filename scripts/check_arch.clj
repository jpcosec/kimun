#!/usr/bin/env bb
;; Self-indexes and validates Kimun's architecture via `kimun/architecture.clj`
;; (rule L7, standalone `bb arch` gate separate from fast `bb lint`).
;; Requires the tree-sitter pod (exits 7 when unavailable).
(ns check-arch
  (:require [babashka.fs :as fs]
            [kimun.declare.interface.declare :as declare]
            [kimun.declare.interface.reading :as reading]
            [kimun.ops.interface.sdk :as sdk]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.session.interface.session :as session]))

(defn- source-files
  "All productive Clojure/CLJC source files under `components/*/src` and `bases/*/src`."
  []
  (->> (concat (fs/glob "components" "*/src/**/*.cljc")
               (fs/glob "components" "*/src/*.cljc")
               (fs/glob "bases" "*/src/**/*.cljc")
               (fs/glob "bases" "*/src/*.cljc"))
       (map str)
       distinct
       sort
       vec))

(defn -main
  "Evaluates `kimun/architecture.clj` over all productive namespaces and exits
   0 on clean architecture, 1 on any violation, or 7 when the tree-sitter pod is absent."
  [& _args]
  (when-not (ts/available?)
    (binding [*out* *err*]
      (println "arch: tree-sitter pod unavailable; run `bb pod` or set KIMUN_POD"))
    (System/exit 7))
  (let [arch-file "kimun/architecture.clj"
        src {:file arch-file :text (slurp arch-file)}
        decl-res (declare/read-project host/host [src])
        readers (declare/readers decl-res)
        files (source-files)
        {:keys [emitted errors]} (reading/run readers files {:read-now #(slurp %)})
        ops (mapv #(assoc % :op :assert) emitted)
        box (atom nil)
        sess (session/open {:sources [src]
                            :post-source-ops ops
                            :extra-fns (sdk/make-sdk-fns {:root "." :session-box box :allow-writes? false})})]
    (reset! box sess)
    (try
      (let [ev (fn [code] (:value (session/eval! sess code)))
            brick-rows (ev "(q {:r \"kimun.architecture/in-brick\"})")
            layers (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")
            problems (cond-> []
                       (seq errors) (into (map #(str "read error: " (pr-str %)) errors))
                       (not= (count files) (count brick-rows))
                       (conj (str "classification mismatch: " (count files) " files vs " (count brick-rows) " in-brick entries"))
                       (not (and (vector? layers) (seq layers)))
                       (conj (str "requires-ns graph is cyclic or empty: " (pr-str layers))))]
        (if (seq problems)
          (do
            (doseq [p problems] (println "ARCH:" p))
            (println (count problems) "architecture violation(s)")
            (System/exit 1))
          (println (str "arch ok: " (count files) " files, 0 cycles"))))
      (finally
        (session/close! sess)))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
