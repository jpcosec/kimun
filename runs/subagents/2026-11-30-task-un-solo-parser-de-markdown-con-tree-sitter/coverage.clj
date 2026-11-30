(require '[clojure.string :as str] '[babashka.process :as p] '[babashka.fs :as fs]
         '[kimun.kernel.ports.treesitter :as ts]
         '[kimun.lib.markdown.cst :as cst]
         '[kimun.lib.markdown.cst-ast :as ca])
(def expand @#'ca/expand) (def kind @#'ca/kind) (def line-spans @#'ca/line-spans)
(def profile-block-at @#'ca/profile-block-at) (def next-non-blank @#'ca/next-non-blank)
(def trim-end-blanks @#'ca/trim-end-blanks) (def pod-node-block @#'ca/pod-node-block)
(def unknown? @#'ca/unknown?)
(def files (->> (str/split-lines (:out (p/sh "git" "ls-files" "*.md"))) sort vec))
(def stats (atom {}))
(def examples (atom {}))
(defn note! [k f ex] (swap! stats update k (fnil inc 0)) (when (< (count (get @examples k)) 3) (swap! examples update k (fnil conj []) [f ex])))
(doseq [f files]
  (let [s (slurp f) lines (ts/source-lines s)
        root (first (ts/parse-block (ts/with-final-newline s)))
        nodes (expand root)]
    (if (or (:has_error root) (some unknown? nodes))
      (note! :whole-doc-fallback f (mapv :type (filter unknown? nodes)))
      (let [spans (line-spans nodes) fm (cst/frontmatter-end lines) nn (count nodes)]
        (loop [cur (next-non-blank lines 0) idx 0]
          (when (< cur (count lines))
            (let [idx (loop [m idx] (if (and (< m nn) (< (first (nth spans m)) cur)) (recur (inc m)) m))
                  [pb pe] (profile-block-at lines fm cur)
                  node (when (< idx nn) (nth nodes idx))
                  [i j] (when node (nth spans idx))
                  j' (when node (trim-end-blanks lines i j (kind (:type node))))
                  podb (when (and node (= i cur) (= j' pe)) (pod-node-block lines i j' node))]
              (if (and podb (= (:kind podb) (:kind pb)))
                (do (note! [:adopted (:kind pb)] f nil) (recur (next-non-blank lines pe) (inc idx)))
                (do (note! [:profile (:kind pb) (some-> node :type) (cond (nil? node) :no-node (not= i cur) :start-differs (not= j' pe) :end-differs :else :kind-differs)]
                           f [cur pe i j' (subvec lines cur (min pe (+ cur 3)))])
                    (recur (next-non-blank lines pe) idx))))))))))
(doseq [[k v] (sort-by (comp - val) @stats)] (println v k))
(println "---examples")
(doseq [[k v] @examples :when (not= :adopted (first (if (vector? k) k [k])))] (println k) (doseq [e v] (prn e)))
