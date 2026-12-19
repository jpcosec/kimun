#!/usr/bin/env bb
;; Self-indexes and validates Kimun's architecture via `kimun/architecture.clj`
;; (rule L7, standalone `bb arch` gate separate from fast `bb lint`).
;; Requires the tree-sitter pod (exits 7 when unavailable).
(ns check-arch
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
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

(defn- forbidden-cross-ring?
  "True when ring `rf` may not depend on ring `rt` in the self-indexed graph."
  [rf rt]
  (and rf rt
       (or (and (str/starts-with? rf "kernel.")
                (not (str/starts-with? rt "kernel.")))
           (and (str/starts-with? rf "lib.")
                (contains? #{"ops" "face"} rt))
           (and (= "ops" rf)
                (= "face" rt)))))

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
            ring-rows (ev "(q {:r \"kimun.architecture/in-ring\"})")
            ns->ring (into {}
                           (for [p ring-rows]
                             [(get-in p [:a :term]) (get-in p [:b :term])]))
            req-rows (ev "(q {:r \"kimun.architecture/requires-ns\"})")
            layers (ev "(graph-order {:relation \"kimun.architecture/requires-ns\"})")
            module-other (sort (for [[ns-name r] ns->ring :when (= "module.other" r)] ns-name))
            bad-edges (vec (for [p req-rows
                                 :let [from (get-in p [:a :term])
                                       to (get-in p [:b :term])
                                       rf (get ns->ring from)
                                       rt (get ns->ring to)]
                                 :when (forbidden-cross-ring? rf rt)]
                             [from rf to rt]))
            problems (cond-> []
                       (seq errors) (into (map #(str "read error: " (pr-str %)) errors))
                       (not= (count files) (count ns->ring))
                       (conj (str "classification mismatch: " (count files) " files vs " (count ns->ring) " in-ring entries"))
                       (seq module-other)
                       (into (map #(str "module.other: " %) module-other))
                       (not (and (vector? layers) (seq layers)))
                       (conj (str "requires-ns graph is cyclic or empty: " (pr-str layers)))
                       (seq bad-edges)
                       (into (map (fn [[from rf to rt]]
                                    (str "cross-ring violation: " from " (" rf ") -> " to " (" rt ")"))
                                  bad-edges)))]
        (if (seq problems)
          (do
            (doseq [p problems] (println "ARCH:" p))
            (println (count problems) "architecture violation(s)")
            (System/exit 1))
          (println (str "arch ok: " (count files) " files, 0 module.other, 0 cycles, 0 cross-ring violations"))))
      (finally
        (session/close! sess)))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
