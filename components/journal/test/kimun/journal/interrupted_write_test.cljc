(ns kimun.journal.interrupted-write-test
  "A process killed at any point of a write leaves the files as they were or a change
   the log has and `revert!` undoes. The writer is a `bb` of its own that sends itself
   `kill -9` there."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.journal.interface.journal :as journal]
            [kimun.test-util.interface :as ktu]))

(defn- program
  "The forms the writer runs on `root`: it dies on the `nth` call of `at`, before or
   after it (`when`), while doing `write`."
  [root {:keys [at nth when]} write]
  (pr-str
   `(do (require '[kimun.journal.core] '[kimun.journal.interface.journal]
                 '[kimun.versioned-write.interface.write] '[babashka.fs] '[babashka.process])
        (let [calls# (atom 0)
              die# (fn [] (babashka.process/shell "kill" "-9" (str (.pid (java.lang.ProcessHandle/current))))
                     (Thread/sleep 10000))]
          (alter-var-root (resolve '~at)
                          (fn [f#]
                            (fn [& args#]
                              (if (= ~nth (swap! calls# inc))
                                (do (if (= :before ~when) (die#) (do (apply f# args#) (die#))))
                                (apply f# args#)))))
          (let [~'root ~root] ~write)))))

(defn- killed! [root point write]
  (let [r @(process/process ["bb" "--config" "bb.edn" "-e" (program root point write)]
                            {:out :string :err :string})]
    (is (= 137 (:exit r)) (str "the writer was not killed: " (:out r) (:err r)))))

(def ^:private two-files
  '(kimun.journal.interface.journal/record-write!
    root [{:path "a.md" :content "new a\n"} {:path "sub/new.md" :content "new b\n"}] {:actor "t"}))

(def ^:private guarded
  '(kimun.journal.interface.journal/record-write!
    root [{:path "a.md"}]
    {:actor "t"
     :write-fn (fn [_]
                 (kimun.versioned-write.interface.write/save!
                  (str root "/a.md") "a.md" "new a\n" {})
                 (kimun.journal.core/now-iso)
                 {:ok true})}))

(defn- project [git?]
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-killed-")))]
    (spit (str (fs/path root "a.md")) "old a\n")
    (when git?
      (process/shell {:dir root :out :string} "git" "init" "-q"))
    root))

(defn- files [root]
  (into {} (for [f (fs/glob root "**" {:hidden true})
                 :let [rel (str (fs/relativize root f))]
                 :when (and (fs/regular-file? f) (not (re-find #"^\.(git|kimun)/" rel)))]
             [rel (slurp (str f))])))

(def ^:private old {"a.md" "old a\n"})

(defn- survives [git? point write]
  (let [root (project git?)]
    (try
      (killed! root point write)
      (let [left (files root)
            acts (journal/filter-activities root {})]
        (is (= (files root) left) "reading the log leaves no half written copy")
        (if (= old (files root))
          (is (empty? acts) "nothing was written, nothing is recorded")
          (do (is (= 1 (count acts)))
              (journal/revert! root (:id (first acts)) {:actor "t"})
              (is (= old (files root)) "what was written is undone")))
        (is (= (count (journal/filter-activities root {})) (if (seq acts) 2 0)) "recorded once"))
      (finally (fs/delete-tree root)))))

(deftest a-write-killed-anywhere-can-be-undone
  (doseq [[label point] [["before any file" {:at 'kimun.journal.core/default-write! :nth 1 :when :before}]
                         ["between the copy and the rename" {:at 'babashka.fs/move :nth 1 :when :before}]
                         ["after the first of two files" {:at 'kimun.journal.core/write-bytes-atomic! :nth 1 :when :after}]
                         ["before the activity" {:at 'kimun.journal.core/commit-activity! :nth 1 :when :before}]
                         ["after the activity" {:at 'kimun.journal.core/commit-activity! :nth 1 :when :after}]]
          git? [true false]]
    (testing (str label (when-not git? ", without git"))
      (survives git? point two-files))))

(deftest a-guarded-write-killed-after-it-can-be-undone
  (testing "killed while what follows the write runs"
    (survives true {:at 'kimun.journal.core/now-iso :nth 2 :when :before} guarded)))

(deftest a-revert-killed-halfway-is-finished
  (let [root (project true)]
    (try
      (journal/record-write! root [{:path "a.md" :content "new a\n"} {:path "sub/new.md" :content "new b\n"}]
                             {:actor "t"})
      (let [id (:id (first (journal/filter-activities root {})))]
        (killed! root {:at 'kimun.journal.core/write-bytes-atomic! :nth 1 :when :after}
                 (list 'kimun.journal.interface.journal/revert! 'root id {:actor "t"}))
        (let [acts (journal/filter-activities root {})]
          (is (= old (files root)))
          (is (= [:write :revert] (mapv :op acts)))
          (is (= [id] (:reverts (second acts))))))
      (finally (fs/delete-tree root)))))
