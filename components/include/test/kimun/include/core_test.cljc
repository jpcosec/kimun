(ns kimun.include.core-test
  "Direct tests of `kimun.include.core` (docs/v2/13): the repo's root and git lists, the plan of a
   kimun.include.edn, the managed `.gitignore` block and the drift against git. The `kimun include`
   group is exercised through the CLI in `kimun.face.cli.include-test`; here the ops layer is
   tested on its own."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.interface.err :as err]
            [kimun.include.core :as inc-ops]
            [kimun.test-util.interface :as ktu]))

(def ^:private include-text
  (str "{:include/version 1\n"
       " :store {:path \".kimun\" :git :ignore}\n"
       " :models [\"models/*.edn\"]\n"
       " :documents [{:glob \"docs/**/*.md\" :model \"TestDoc\"}]\n"
       " :exclude [\"docs/skip.md\"]}\n"))

(def ^:private model-text
  "{:base [] :fields [{:name \"body\" :required true :type :string}] :model/name \"TestDoc\" :model/version 1}\n")

(defn- git!
  [dir & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git " (str/join " " args) " failed: " (:err r)) {})))
    r))

(defn- write!
  [dir rel text]
  (let [f (fs/path dir rel)]
    (some-> (fs/parent f) fs/create-dirs)
    (spit (str f) text)))

(defn- repo!
  "A throwaway git repo at `dir` with the include file, one model and one document committed."
  [dir]
  (git! dir "init" "-q")
  (git! dir "config" "user.email" "tester@example.com")
  (git! dir "config" "user.name" "tester")
  (write! dir "kimun.include.edn" include-text)
  (write! dir "models/TestDoc.edn" model-text)
  (write! dir "docs/a.md" "# A\n")
  (git! dir "add" "kimun.include.edn" "models/TestDoc.edn" "docs/a.md")
  (git! dir "commit" "-qm" "init")
  dir)

(deftest the-repo-root-and-the-git-lists-of-a-project
  (let [dir (repo! (ktu/temp-dir "kimun-ops-inc-"))]
    (is (= (str (fs/real-path dir)) (str (fs/real-path (inc-ops/repo-root {:cwd dir})))))
    (is (= ["docs/a.md" "kimun.include.edn" "models/TestDoc.edn"] (sort (inc-ops/git-tracked dir))))
    (is (= [] (inc-ops/git-staged dir)))
    (write! dir "docs/b.md" "# B\n")
    (git! dir "add" "docs/b.md")
    (is (= ["docs/b.md"] (inc-ops/git-staged dir)))))

(deftest a-cwd-outside-git-and-a-missing-include-file-are-include-errors
  (let [outside (ktu/temp-dir "kimun-ops-nogit-")]
    (is (= :include/invalid (:type (ex-data (try (inc-ops/repo-root {:cwd outside})
                                                 (catch Exception e e)))))))
  (let [dir (ktu/temp-dir "kimun-ops-noinclude-")]
    (git! dir "init" "-q")
    (is (= :include/missing (:type (ex-data (try (inc-ops/config-plan {:cwd dir})
                                                 (catch Exception e e))))))))

(deftest the-plan-of-a-configuration-lists-what-the-declaration-reaches
  (let [dir (repo! (ktu/temp-dir "kimun-ops-plan-"))
        {:keys [root cfg files plan]} (inc-ops/config-plan {:cwd dir})]
    (is (= (str (fs/real-path dir)) (str (fs/real-path root))))
    (is (= 1 (:include/version cfg)))
    (is (= ["docs/a.md" "models/TestDoc.edn"] (vec files)))
    (is (= ["models/TestDoc.edn"] (vec (:models plan))))
    (is (= ["docs/a.md"] (mapv :path (:documents plan))))))

(deftest the-managed-gitignore-block-and-merging-it-in-place
  (let [cfg {:store {:path ".sldb" :git :ignore}
             :documents [{:glob "docs/**/*.md" :model "M"}]
             :exclude []}
        block (inc-ops/managed-block cfg)]
    (is (= "# >>> kimun include (managed) >>>" (first block)))
    (is (= "# <<< kimun include <<<" (last block)))
    (is (= [".sldb/" ".sldb/cache/" "!docs/**/*.md"] (vec (butlast (rest block))))
        "the store is ignored, its cache too, and the managed globs are negated")
    (testing "appends to an existing .gitignore, keeping what was there"
      (is (= (str "node_modules/\n" (str/join "\n" block) "\n") (inc-ops/merge-block "node_modules/\n" block))))
    (testing "merging twice leaves one block, and a second merge replaces it"
      (let [once (inc-ops/merge-block "" block)
            twice (inc-ops/merge-block once block)
            other (inc-ops/merge-block once ["# >>> kimun include (managed) >>>" "!.sldb/" "# <<< kimun include <<<"])]
        (is (= once twice))
        (is (= 1 (count (re-seq (re-pattern (str/join "|"
                                                      (map #(java.util.regex.Pattern/quote %)
                                                           ["# >>> kimun include (managed) >>>"])))
                               twice))))
        (is (str/includes? other "!.sldb/"))
        (is (not (str/includes? other "!.sldb/cache/")))))))

(deftest drift-compares-the-plan-against-git-and-summarises-the-findings
  (let [dir (repo! (ktu/temp-dir "kimun-ops-drift-"))
        ctx {:cwd dir}]
    (testing "a declared, tracked document with its model is clean"
      (let [{:keys [ok? findings]} (inc-ops/drift ctx false)]
        (is (true? ok?))
        (is (empty? (filter seq (vals findings))))
        (is (= {:declared-missing 0 :declared-not-in-store 0 :declared-not-tracked 0
                :store-tracked 0 :store-undeclared 0 :tracked-undeclared 0}
               (into {} (inc-ops/findings-summary findings))))))
    (testing "a tracked document the tree no longer has is tracked-undeclared"
      (fs/delete (fs/path dir "docs/a.md"))
      (let [{:keys [ok? findings]} (inc-ops/drift ctx false)]
        (is (false? ok?))
        (is (= ["docs/a.md"] (vec (:tracked-undeclared findings))))))
    (testing "a managed document in the tree git does not track is declared-not-tracked"
      (write! dir "docs/a.md" "# A\n")
      (write! dir "docs/b.md" "# B\n")
      (let [{:keys [findings]} (inc-ops/drift ctx false)]
        (is (= ["docs/b.md"] (vec (:declared-not-tracked findings))))))
    (testing "a tracked store document is store-tracked when the store is ignored"
      (write! dir ".kimun/seen.edn" "{}\n")
      (git! dir "add" "-f" ".kimun/seen.edn")
      (let [{:keys [findings]} (inc-ops/drift ctx false)]
        (is (= [".kimun/seen.edn"] (vec (:store-tracked findings))))))
    (testing "with `staged?` only the staged list is compared (the pre-commit check)"
      (git! dir "add" "docs/b.md")
      (git! dir "rm" "-q" "--cached" ".kimun/seen.edn")
      (let [{:keys [ok? findings]} (inc-ops/drift ctx true)]
        (is (true? ok?))
        (is (empty? (filter seq (vals findings))))))))

(deftest an-ignored-file-is-read-only-when-marked-generated
  (let [dir (repo! (ktu/temp-dir "kimun-ops-gen-"))
        rels ["kimun/a.clj" "kimun/out/x.clj" "kimun/tmp.clj"]
        include! (fn [generated]
                   (write! dir "kimun.include.edn"
                           (pr-str (cond-> {:include/version 1 :models [] :documents []}
                                     generated (assoc :generated generated)))))]
    (write! dir ".gitignore" "kimun/out/\nkimun/tmp.clj\ndata/\n")
    (doseq [f (conj rels "data/deep/facts.md" "data/other.txt")] (write! dir f "x"))
    (testing "unmarked: hidden, and nothing generated"
      (include! nil)
      (is (= ["kimun/a.clj"] (inc-ops/visible-files dir rels)))
      (is (= [] (inc-ops/generated-files dir))))
    (testing "marked: what the globs match, inside an ignored directory too"
      (include! ["kimun/out/**/*.clj" "data/**/*.md"])
      (is (= ["kimun/a.clj" "kimun/out/x.clj"] (inc-ops/visible-files dir rels)))
      (is (= ["data/deep/facts.md" "kimun/out/x.clj"] (inc-ops/generated-files dir))))
    (testing "a versioned file is never hidden, whatever .gitignore says"
      (include! nil)
      (git! dir "add" "-f" "kimun/tmp.clj")
      (is (= ["kimun/a.clj" "kimun/tmp.clj"] (inc-ops/visible-files dir rels)))))
  (testing "outside git nothing is hidden"
    (let [dir (ktu/temp-dir "kimun-ops-gen-nogit-")]
      (is (= ["kimun/a.clj"] (inc-ops/visible-files dir ["kimun/a.clj"])))
      (is (= [] (inc-ops/generated-files dir))))))
