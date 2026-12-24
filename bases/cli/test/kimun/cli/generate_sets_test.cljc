(ns kimun.cli.generate-sets-test
  "`declare generate` by members of a read class (task-generacion-por-miembros):
   one `(generated (files patrón) path-fn recipe)` declaration expands over
   the project files — a new member is generated and detected by `--check`
   without editing the declaration; the recipe sees its member as
   `(:member ask)`; a failing path function is `declare/bad-generated`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(def ^:private env {"USER" "tester"})

(defn- run [p & argv] (:envelope (main/run (vec argv) env (str p))))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))))

(defn- put! [p rel text]
  (fs/create-dirs (fs/parent (fs/path p rel)))
  (spit (str (fs/path p rel)) text))

(def vistas
  "(ns proy.vistas)
(defn ruta [member] (str \"out/\" member \".gen.md\"))
(defn ficha [ask] (str \"member=\" (:member ask) \"\\n\"))
(generated (files \"docs/*.md\") ruta ficha)
")

(defn- project []
  (let [p (fs/real-path (ktu/temp-dir "kimun-gen-sets-"))]
    (put! p "kimun/vistas.clj" vistas)
    (put! p "docs/a.md" "# A\n")
    (put! p "docs/b.md" "# B\n")
    (git! p "init" "-q") (git! p "config" "user.email" "t@e") (git! p "config" "user.name" "t")
    (git! p "add" "-A") (git! p "commit" "-qm" "base")
    p))

(deftest generated-by-members-expands-and-check-sees-new-members
  (let [p (project)]
    (testing "generate writes one file per member, each recipe seeing its member"
      (let [e (run p "declare" "generate")]
        (is (true? (:ok e)) (pr-str e))
        (is (= #{"out/docs/a.md.gen.md" "out/docs/b.md.gen.md"}
               (set (map :path (filter #(#{:created} (:status %)) (get-in e [:data :files])))))))
      (is (= "member=docs/a.md\n" (slurp (str (fs/path p "out/docs/a.md.gen.md")))))
      (is (= "member=docs/b.md\n" (slurp (str (fs/path p "out/docs/b.md.gen.md"))))))
    (testing "a clean --check answers :same for every member"
      (let [e (run p "declare" "generate" "--check")]
        (is (true? (:ok e)) (pr-str e))
        (is (= #{:same} (set (map :status (get-in e [:data :files])))))))
    (testing "a NEW member (no declaration edit) is :missing under --check"
      (put! p "docs/c.md" "# C\n")
      (let [e (run p "declare" "generate" "--check")
            rows (or (get-in e [:data :files]) (get-in e [:error :data :files]))]
        (is (false? (:ok e)) (pr-str e))
        (is (= :missing (:status (first (filter #(= "out/docs/c.md.gen.md" (:path %)) rows))))))
      (testing "and generate then writes it"
        (let [e (run p "declare" "generate")]
          (is (true? (:ok e)) (pr-str e)))
        (is (= "member=docs/c.md\n" (slurp (str (fs/path p "out/docs/c.md.gen.md")))))))))

(deftest path-fn-sees-what-was-read-from-the-member-and-nil-skips-it
  ;; tutor_apoe follow-up (2026-12-15): the target of a child_of relation file
  ;; depends on the parent in the frontmatter, not on the member's path. A
  ;; two-arity path-fn receives the member's read propositions; nil skips.
  (let [p (project)]
    (put! p "kimun/vistas.clj"
          (str "(ns proy.vistas)\n"
               "(relation parent-of \"d\")\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [doc] (when-let [par (get (:front doc) \"parent\")] (parent-of (symbol (:path doc)) (symbol par)))))\n"
               "(generated (files \"docs/*.md\")\n"
               "  (fn [member props] (when-let [pr (first (filter #(= \"proy.vistas/parent-of\" (:r %)) props))]\n"
               "                     (str \"out/child-of--\" (name (:term (:b pr))) \".md\")))\n"
               "  (fn [ask] (str \"member=\" (:member ask) \"\\n\")))\n"))
    (put! p "docs/hijo.md" "---\nparent: padre\n---\n# Hijo\n")
    (git! p "add" "-A") (git! p "commit" "-qm" "hijo")
    (let [e (run p "declare" "generate")]
      (is (true? (:ok e)) (pr-str e))
      (is (= "member=docs/hijo.md\n" (slurp (str (fs/path p "out/child-of--padre.md")))))
      (is (not (fs/exists? (fs/path p "out/docs/a.md.gen.md")))
          "members without a parent are skipped (path-fn answered nil)"))))

(deftest path-fn-props-reach-readings-whose-subject-is-an-id-not-the-path
  ;; tutor_apoe alert: a reading whose subject is the frontmatter id emits
  ;; propositions with provenance in :source/:sources, not :anchor; the
  ;; member's props must still reach the path function.
  (let [p (project)]
    (put! p "kimun/vistas.clj"
          (str "(ns proy.vistas)\n"
               "(relation parent-of \"d\")\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [doc] (when-let [par (get (:front doc) \"parent\")]\n"
               "              (parent-of (symbol (get (:front doc) \"id\")) (symbol par)))))\n"
               "(generated (files \"docs/*.md\")\n"
               "  (fn [member props] (when-let [pr (first (filter #(= \"proy.vistas/parent-of\" (:r %)) props))]\n"
               "                     (str \"out/child-of--\" (name (:term (:a pr))) \"--\" (name (:term (:b pr))) \".md\")))\n"
               "  (fn [ask] (str \"member=\" (:member ask) \"\\n\")))\n"))
    (put! p "docs/hijo.md" "---\nid: atom-x\nparent: padre\n---\n# Hijo\n")
    (git! p "add" "-A") (git! p "commit" "-qm" "hijo")
    (let [e (run p "declare" "generate")]
      (is (true? (:ok e)) (pr-str e))
      (is (= "member=docs/hijo.md\n"
             (slurp (str (fs/path p "out/child-of--atom-x--padre.md"))))))))

(deftest generated-by-members-bad-path-fn-is-declare-bad-generated
  (let [p (project)]
    (put! p "kimun/vistas.clj"
          "(ns proy.vistas)\n(generated (files \"docs/*.md\") (fn [member] 42) (fn [ask] \"x\"))\n")
    (let [e (run p "declare" "generate")]
      (is (false? (:ok e)) (pr-str e))
      (is (= "declare/bad-generated" (get-in e [:error :type]))))))
