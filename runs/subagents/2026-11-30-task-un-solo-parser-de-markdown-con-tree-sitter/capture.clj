;; usage: bb capture.clj OUTDIR LABEL  (run with cwd = worktree, classpath src)
(require '[clojure.string :as str] '[babashka.process :as p] '[babashka.fs :as fs]
         '[kimun.kernel.ports.default :as d]
         '[kimun.kernel.ports.treesitter :as ts]
         '[kimun.lib.markdown.ast :as ast])
(def out (first *command-line-args*))
(def label (second *command-line-args*))
(def host d/host)
(defn sha [^String s] (let [md (java.security.MessageDigest/getInstance "SHA-256")]
                        (apply str (map #(format "%02x" (bit-and % 0xff)) (.digest md (.getBytes s "UTF-8"))))))
(def files (->> (str/split-lines (:out (p/sh "git" "ls-files" "*.md")))
                (concat (map str (fs/glob "test" "**/*.md")))
                distinct sort vec))
(println "pod available" (ts/available?) "files" (count files))
(def native-fn (resolve 'kimun.lib.markdown.profile/parse))
(def pod-fn (do (require 'kimun.lib.markdown.cst-ast) (resolve 'kimun.lib.markdown.cst-ast/parse)))
(def rows
  (vec (for [f files]
         (let [s (slurp f)
               a-pod (pr-str (pod-fn host s))
               a-nat (when native-fn (pr-str (native-fn host s)))]
           {:file f :pod a-pod :native a-nat}))))
(spit (str out "/ast-" label ".edn")
      (with-out-str (doseq [{:keys [file pod]} rows] (prn [file (sha pod) pod]))))
(when native-fn
  (spit (str out "/ast-native-" label ".edn")
        (with-out-str (doseq [{:keys [file native]} rows] (prn [file (sha native) native])))))
(spit (str out "/ast-" label ".sha256")
      (str/join (for [{:keys [file pod native]} rows]
                  (str (sha pod) "  " (if native (sha native) "-") "  " file "\n"))))
(let [diff (filter #(and (:native %) (not= (:pod %) (:native %))) rows)]
  (spit (str out "/ast-" label "-native-vs-pod-diff.txt") (str/join "\n" (map :file diff)))
  (println "native vs pod differ in" (count diff)))
