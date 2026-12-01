;; usage: bb compare.clj BEFORE.edn OUT-PREFIX : parses every file listed with the current ast/parse, compares to BEFORE
(require '[clojure.string :as str] '[clojure.edn :as edn] '[babashka.fs :as fs]
         '[kimun.kernel.ports.default :as d] '[kimun.lib.markdown.ast :as ast])
(def before (first *command-line-args*))
(def out (second *command-line-args*))
(defn sha [^String s] (let [md (java.security.MessageDigest/getInstance "SHA-256")]
                        (apply str (map #(format "%02x" (bit-and % 0xff)) (.digest md (.getBytes s "UTF-8"))))))
(def rows (with-open [r (clojure.java.io/reader before)]
            (vec (for [l (line-seq r)] (let [[f h _] (edn/read-string l)] [f h])))))
(def t0 (System/currentTimeMillis))
(def res (vec (for [[f h] rows :when (fs/exists? f)]
                (let [a (try (pr-str (ast/parse d/host (slurp f))) (catch Throwable e (str "EXC " (ex-message e))))]
                  [f h (sha a) a]))))
(println "ms" (- (System/currentTimeMillis) t0))
(def diffs (filter (fn [[_ h h2]] (not= h h2)) res))
(spit (str out ".sha256") (str/join (for [[f h h2] res] (str h2 "  " f "\n"))))
(spit (str out "-diff.txt") (str/join "\n" (map first diffs)))
(with-open [w (clojure.java.io/writer (str out ".edn"))]
  (binding [*out* w] (doseq [[f _ h2 a] res] (println (pr-str [f h2 a])))))
(println "files" (count res) "missing" (- (count rows) (count res)) "differ" (count diffs))
(doseq [[f] (take 40 diffs)] (println " " f))
