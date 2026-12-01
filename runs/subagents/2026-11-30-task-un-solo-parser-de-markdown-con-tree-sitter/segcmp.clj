(require '[clojure.string :as str] '[babashka.process :as p] '[babashka.fs :as fs]
         '[oldmd.cst :as oldcst] '[kimun.lib.markdown.cst-ast :as ca])
(def files (->> (str/split-lines (:out (p/sh "git" "ls-files" "*.md"))) (concat (map str (fs/glob "test" "**/*.md"))) distinct sort))
(def norm (fn [bs] (mapv #(select-keys % [:kind :lines :start]) bs)))
(def diffs (atom []))
(doseq [f files]
  (let [s (str/replace (slurp f) "\r\n" "\n")
        o (norm (:blocks (oldcst/parse-document s))) n (norm (:blocks (ca/segment s)))]
    (when (not= o n) (swap! diffs conj f))
    (when (not= s (ca/text (ca/segment s))) (println "NOT LOSSLESS" f))))
(println "files" (count files) "segment differs in" (count @diffs))
(doseq [f @diffs] (println " " f))
