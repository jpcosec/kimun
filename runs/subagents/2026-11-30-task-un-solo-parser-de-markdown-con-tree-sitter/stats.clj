(require '[clojure.string :as str] '[babashka.process :as p] '[babashka.fs :as fs]
         '[kimun.kernel.ports.default :as d] '[kimun.lib.markdown.cst-ast :as ca])
(def files (->> (str/split-lines (:out (p/sh "git" "ls-files" "*.md"))) (concat (map str (fs/glob "test" "**/*.md"))) distinct sort))
(def stats (atom {}))
(def orig @#'ca/node-blocks)
(def orig-pba @#'ca/profile-block-at)
(def in-nb (atom false))
(with-redefs [ca/node-blocks (fn [lines fences node i j prof]
                               (let [r (orig lines fences node i j prof)]
                                 (swap! stats update [(if r :cst :profile-rules) (:type node)] (fnil + 0) 1)
                                 r))]
  (doseq [f files] (ca/parse d/host (slurp f))))
(doseq [[k v] (sort-by (comp - val) @stats)] (println v k))
(println "total cst" (reduce + (for [[[w] v] @stats :when (= w :cst)] v))
         "profile-rules" (reduce + (for [[[w] v] @stats :when (= w :profile-rules)] v)))
(def pba (atom 0)) (def nb (atom 0))
(with-redefs [ca/profile-block-at (fn [& a] (swap! pba inc) (apply orig-pba a))
              ca/node-blocks (fn [& a] (swap! nb inc) (apply orig a))]
  (doseq [f files] (ca/parse d/host (slurp f))))
(println "positions" @pba "with a CST node starting there" @nb "without" (- @pba @nb))
