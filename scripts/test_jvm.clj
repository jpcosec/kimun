;; One part of the test suite on the JVM: `clojure -M:dev:test scripts/test_jvm.clj PART PARTS [FILTER…]`.
;; Started by scripts/test_jvm.sh, which splits the suite among parallel processes.
(ns test-jvm
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :as t]))

(defn- test-nses []
  (->> (mapcat #(fs/glob % "**/*_test.cljc") ["components" "bases" "projects"])
       (map #(-> (second (re-find #"(?:^|/)test/(.*)\.cljc$" (str %)))
                 (str/replace "_" "-") (str/replace "/" ".") symbol))
       sort))

(let [[part parts & filters] *command-line-args*
      [part parts] (map parse-long [part parts])
      root (str (fs/create-temp-dir {:prefix "kt-"}))
      nses (->> (test-nses)
                (filter (fn [n] (or (empty? filters) (some #(str/includes? (str n) %) filters))))
                (keep-indexed (fn [i n] (when (= part (mod i parts)) n)))
                vec)]
  (System/setProperty "kimun.test.tmp" root)
  (doseq [n nses] (require n))
  (let [results (mapv (fn [n]
                        (let [t0 (System/currentTimeMillis)
                              r (try (t/run-tests n)
                                     (catch Throwable e
                                       (println "CRASH" n (ex-message e))
                                       {:test 1 :pass 0 :fail 0 :error 1}))]
                          (assoc r :ns n :ms (- (System/currentTimeMillis) t0))))
                      nses)
        total (fn [k] (reduce + 0 (map k results)))]
    (doseq [r (take 6 (sort-by :ms > results))] (println (format "%7d ms  %s" (:ms r) (:ns r))))
    (doseq [r results :when (pos? (+ (:fail r) (:error r)))]
      (println "RED" (:ns r) (select-keys r [:fail :error])))
    (println "TOTAL" {:namespaces (count nses) :test (total :test) :pass (total :pass)
                      :fail (total :fail) :error (total :error)})
    (fs/delete-tree root)
    (flush)
    (System/exit (if (pos? (+ (total :fail) (total :error))) 1 0))))
