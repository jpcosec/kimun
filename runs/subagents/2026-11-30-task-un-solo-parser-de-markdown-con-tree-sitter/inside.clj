(require '[clojure.string :as str] '[babashka.process :as p] '[babashka.fs :as fs]
         '[kimun.kernel.ports.treesitter :as ts] '[kimun.lib.markdown.cst :as cst] '[kimun.lib.markdown.cst-ast :as ca])
(def files (->> (str/split-lines (:out (p/sh "git" "ls-files" "*.md"))) sort vec))
(doseq [f files]
  (let [s (slurp f) lines (ts/source-lines s)
        nodes (@#'ca/expand (first (ts/parse-block (ts/with-final-newline s))))
        codes (for [n nodes :when (#{"fenced_code_block" "indented_code_block" "html_block"} (:type n))] [(:type n) (ts/block-span n)])
        prof (:blocks (cst/parse-document s))
        bad (for [b prof :when (not (#{:blank :code} (:kind b)))
                  :let [i (:start b)]
                  [t [cs ce]] codes :when (and (< cs i) (< i ce))]
              [(:kind b) i t [cs ce] (first (:lines b))])
        bad2 (for [b prof :when (= :code (:kind b))
                   :let [i (:start b)]
                   :when (not-any? (fn [[t [cs _]]] (and (= t "fenced_code_block") (= cs i))) codes)]
               [:code-not-a-pod-fence i (first (:lines b))])]
    (when (seq (concat bad bad2))
      (println "FILE" f)
      (doseq [x (take 4 (concat bad bad2))] (prn x))
      (println "  total" (count bad) "blocks inside a pod code/html node," (count bad2) "profile fences with no pod fence"))))
