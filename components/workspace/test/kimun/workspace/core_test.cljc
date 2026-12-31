(ns kimun.workspace.core-test
  "`kimun.workspace.core/stat-signature` over the previous signature: reusing trees
   and leaf hashes gives exactly the signature computed from scratch."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.declaration-files.interface.declaration-files :as declaration-files]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.session.interface.session]
            [kimun.workspace.core :as ws]
            [kimun.test-util.interface :as ktu]))

(deftest a-signature-over-the-previous-one-equals-a-fresh-one
  (let [tmp (ktu/temp-dir "kimun-sig-")
        put! (fn [rel text]
               (let [f (fs/path tmp rel)]
                 (fs/create-dirs (fs/parent f))
                 (spit (str f) text)))]
    (try
      (doseq [i (range 40)] (put! (str "docs/d" (mod i 4) "/n" i ".md") (str "note " i)))
      (put! "kimun/model.clj" "(ns model)")
      (let [s1 (ws/stat-signature tmp)]
        (testing "nothing changed: the same trees"
          (let [s2 (ws/stat-signature tmp s1)]
            (is (= s1 s2))
            (is (identical? (:file-tree s1) (:file-tree s2)))))
        (testing "an edit, a new file and a deleted one"
          (Thread/sleep 5)
          (put! "docs/d1/n5.md" "note 5, edited and longer")
          (put! "docs/d9/new.md" "new")
          (fs/delete (fs/path tmp "docs/d2/n6.md"))
          (put! "kimun/model.clj" "(ns model) ;; edited")
          (let [incremental (ws/stat-signature tmp s1)
                fresh (ws/stat-signature tmp)]
            (is (= fresh incremental))
            (is (not= (get-in s1 [:file-tree :root]) (get-in fresh [:file-tree :root])))
            (is (not= (get-in s1 [:decl-tree :root]) (get-in fresh [:decl-tree :root]))))))
      (finally (fs/delete-tree tmp)))))

(deftest the-declarations-decide-which-files-count
  ;; kimun is not sldb: `.sldb/` counts when a declaration reads it, and `runs/` does not
  ;; when none does (no fixed list of directories besides .git and .kimun).
  (let [tmp (ktu/temp-dir "kimun-scope-")
        put! (fn [rel text]
               (let [f (fs/path tmp rel)]
                 (fs/create-dirs (fs/parent f))
                 (spit (str f) text)))
        st (ws/new-state)
        sess-key (ws/session-key tmp {:memory true})
        request! (fn [] (let [sig (ws/current-signature! tmp st)]
                          (ws/ensure-session! tmp st sess-key sig {:memory true})))
        titles (fn [] (pr-str (map :b (filter #(str/ends-with? (str (:r %)) "has-title")
                                              (:propositions (:db (kimun.session.interface.session/snapshot
                                                                   (:session (get-in @st [:sessions sess-key])))))))))]
    (try
      (put! "kimun/notes.clj"
            (str "(ns notes \"Notes.\" {:iri \"urn:notes:\" :how :declared :by \"test\"})\n"
                 "(relation has-title \"Title of note A.\" {:kind :datatype})\n"
                 "(reading (files \".sldb/notes/*.md\")\n"
                 "  (fn [doc]\n"
                 "    (when-let [f (:front doc)]\n"
                 "      (has-title (symbol (get f \"id\")) (get f \"title\")))))\n"))
      (put! ".sldb/notes/a.md" "---\nid: a\ntitle: Alpha\n---\n# A\n")
      (put! "runs/log.txt" "run 1\n")
      (request!)
      (request!)
      (let [stats (:file-stats (:last-stat-sig @st))]
        (is (contains? stats ".sldb/notes/a.md") "a file a declaration reads counts, under .sldb too")
        (is (not (contains? stats "runs/log.txt")) "a file nothing reads does not"))
      (testing "editing what a declaration reads syncs the session"
        (Thread/sleep 5)
        (put! ".sldb/notes/a.md" "---\nid: a\ntitle: Alpha edited\n---\n# A\n")
        (request!)
        (is (str/includes? (titles) "Alpha edited") (titles)))
      (testing "touching a file nothing reads does not"
        (let [before (get-in @st [:sessions sess-key])]
          (put! "runs/log.txt" "run 2, longer\n")
          (request!)
          (is (identical? before (get-in @st [:sessions sess-key])))))
      (finally
        (some-> (get-in @st [:sessions sess-key :session]) kimun.session.interface.session/close!)
        (fs/delete-tree tmp)))))

(deftest what-git-ignores-counts-only-when-marked-generated
  (let [tmp (ktu/temp-dir "kimun-generated-")
        put! (fn [rel text]
               (let [f (fs/path tmp rel)]
                 (fs/create-dirs (fs/parent f))
                 (spit (str f) text)))
        contexts (fn [state] (set (keys (:files (ws/ensure-decl-graph! (str tmp) state)))))
        reads (fn []
                (project-session/with-project-session (str tmp) {}
                  (fn [{:keys [session]}]
                    (set (for [p (:propositions (:db (session/snapshot session)))
                               :when (= "model/says" (:r p))]
                           (get-in p [:a :term]))))))]
    (try
      (process/shell {:dir (str tmp)} "git init -q")
      (put! ".gitignore" "kimun/out/\ndata/\n")
      (put! "kimun/model.clj" (str "(ns model)\n(relation says \"Says\" {:kind :datatype})\n(says base \"b\")\n"
                                   "(reading (files \"data/*.txt\") (fn [f] (says (symbol (clojure.string/trim (:text f))) \"t\")))\n"))
      (put! "kimun/out/facts.clj" "(ns facts (:require [model]))\n(model/says extracted \"e\")\n")
      (put! "data/one.txt" "readfact")
      (let [state (atom {})
            before (contexts state)]
        (is (not (contains? before "kimun/out/facts.clj")) (pr-str before))
        (is (= #{"base"} (reads)))
        (testing "an edit of the hidden file does not bring it in"
          (put! "kimun/out/facts.clj" "(ns facts (:require [model]))\n(model/says extracted \"edited\")\n")
          (is (= before (contexts state))))
        (testing "marking it does, for the declarations and for the readers"
          (put! "kimun.include.edn" (pr-str {:include/version 1 :models [] :documents []
                                             :generated ["kimun/out/*.clj" "data/*.txt"]}))
          (is (contains? (contexts state) "kimun/out/facts.clj"))
          (is (= #{"base" "extracted" "readfact"} (reads)))
          (doseq [term ["extracted" "readfact"]]
            (is (= 1 (get-in (declaration-files/about [term] {} {:cwd (str tmp) :env {}}) [:data :summary :results]))
                term))))
      (finally (fs/delete-tree tmp)))))

(deftest declare-read-is-kept-and-follows-what-is-added-and-removed
  (let [tmp (str (fs/real-path (ktu/temp-dir "kimun-declare-")))
        state (ws/new-state)
        sess-key (ws/session-key tmp {:memory true})
        ctx {:cwd tmp :env {}}
        reads (atom 0)
        read! (fn [] (ws/cached-declare-read! tmp state {:memory true}
                                              (fn [warm]
                                                (swap! reads inc)
                                                (declaration-files/read-files [] {} (merge ctx warm)))))
        opts {:to "kimun/notes.clj"}
        add! (fn [form] (ws/add-declaration! tmp state #(declaration-files/add-form! [form] opts (merge ctx %))))
        remove! (fn [form] (ws/remove-declaration! tmp state #(declaration-files/remove-form! [form] opts (merge ctx %))))
        propositions (fn [] (get-in (read!) [:data :summary :propositions]))
        live (fn [] (count (:propositions (:db (session/snapshot (:session (get-in @state [:sessions sess-key])))))))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            "(ns notes)\n(relation says \"Says.\" {:kind :datatype})\n(says base \"b\")\n")
      (ws/ensure-session! tmp state sess-key (ws/current-signature! tmp state) {:memory true})
      (is (= 1 (propositions) (propositions)))
      (is (= 1 @reads) "the second read is the one kept")
      (let [before (live)]
        (testing "an added proposition shows in the read and reaches the open session"
          (is (true? (get-in (add! "(says task \"hello\")") [:data :added])))
          (is (= 2 (propositions)))
          (is (= (inc before) (live))))
        (testing "one that adds nothing leaves both alone"
          (is (false? (get-in (add! "(says task \"hello\")") [:data :added])))
          (is (= 2 (propositions)))
          (is (= (inc before) (live))))
        (testing "a removed one leaves both"
          (is (true? (get-in (remove! "(says task \"hello\")") [:data :removed])))
          (is (= 1 (propositions)))
          (is (= before (live)))))
      (finally
        (ws/close-sessions! state)
        (fs/delete-tree tmp)))))

(deftest a-lent-session-is-the-same-one-until-it-is-written-to
  (let [tmp (str (fs/real-path (ktu/temp-dir "kimun-lent-")))
        state (ws/new-state)
        opts {:memory true :read-only true}
        lend (fn [f] (ws/lend-session! tmp state tmp opts f))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            "(ns notes)\n(relation says \"Says.\" {:kind :datatype})\n(says base \"b\")\n")
      (let [s1 (lend :session)]
        (is (identical? s1 (lend :session)))
        (testing "an error of the borrower leaves it"
          (is (thrown? Exception (lend (fn [_] (throw (ex-info "no such node" {}))))))
          (is (identical? s1 (lend :session))))
        (testing "one whose db the borrower changed is dropped"
          (lend (fn [{:keys [session]}]
                  (session/transact! session [{:op :assert :r "notes/says" :a {:term "x"} :b "y"
                                               :context "notes" :at {:file "x" :line 1}
                                               :how :declared :by "test"}])))
          (is (not (identical? s1 (lend :session))))))
      (finally
        (ws/close-sessions! state)
        (fs/delete-tree tmp)))))

(deftest readers-not-known-are-not-readers-there-are-none-of
  (let [tmp (str (ktu/temp-dir "kimun-unknown-"))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (spit (str (fs/path tmp "kimun" "notes.clj"))
            "(ns notes)\n(relation says \"Says.\" {:kind :datatype})\n(says base \"b\")\n")
      (project-session/with-project-session tmp {:memory true}
        (fn [{:keys [session]}]
          (let [scope (fn [sess-key readers decls]
                        (ws/file-scope tmp {sess-key {:session session
                                                      :readers-cache (atom readers)
                                                      :stat-sig {:decl-stats decls}}}
                                       :now))]
            (is (nil? (scope {} nil :now)) "not known: everything counts")
            (is (= #{} (:paths (scope {} {:readers []} :now))) "none declared: a scope")
            (is (nil? (scope {:no-reading true} {:readers []} :now)) "a session that reads nothing")
            (is (nil? (scope {} {:readers []} :before)) "one on other declarations"))))
      (finally (fs/delete-tree tmp)))))

(deftest sync-after-command!-no-reabre-cuando-la-sesion-ya-aplico-las-declaraciones
  ;; `:synced-files` de la sesión dice qué archivos aplicó durante el comando, con su
  ;; contenido: un cambio de declaraciones ya aplicado no reabre; uno pendiente (o con
  ;; otro contenido, p. ej. una edición a mano durante el comando) sí.
  (let [tmp (ktu/temp-dir "kimun-syncdecl-")
        m (fs/path tmp "kimun" "m.clj")
        st (ws/new-state)
        opts {:memory true}
        sess-key (ws/session-key tmp opts)
        base "(ns m)\n(relation isa \"A is a B.\" {:kind :object})\n(isa a B)\n"
        put! (fn [text] (spit (str m) text))
        path (fn [] (get-in (ws/sessions-status st) [0 :last-sync :path]))
        entry (fn [] (get-in @st [:sessions sess-key]))
        ;; corre sync-after-command! como lo hace el servicio tras un eval
        sync! (fn [stat-sig]
                (let [e (entry)
                      _ (when-let [sf (:synced-files e)] (reset! sf {}))
                      after (ws/current-signature! tmp st)]
                  (ws/sync-after-command! tmp st sess-key e stat-sig after opts)
                  after))]
    (try
      (fs/create-dirs (fs/path tmp "kimun"))
      (put! base)
      (let [sig (ws/current-signature! tmp st)
            _ (ws/ensure-session! tmp st sess-key sig opts)]
        (testing "un cambio de declaración que la sesión no aplicó reabre"
          (put! (str base "(isa b C)\n"))
          (sync! sig)
          (is (= :reopen (path))))
        (let [sig2 (:stat-sig (entry))]
          (testing "el mismo cambio ya aplicado con su contenido no reabre"
            (put! (str base "(isa b C)\n(isa c D)\n"))
            (let [after (ws/current-signature! tmp st)]
              (swap! (:synced-files (entry)) assoc "kimun/m.clj"
                     (take 2 (get-in after [:decl-stats "kimun/m.clj"])))
              (ws/sync-after-command! tmp st sess-key (entry) sig2 after opts))
            (is (= :already-applied (path))))
          (testing "aplicado pero con otro contenido (edición a mano durante el comando) reabre"
            (put! (str base "(isa b C)\n(isa c D)\n(isa d E)\n"))
            (let [after (ws/current-signature! tmp st)]
              (swap! (:synced-files (entry)) assoc "kimun/m.clj" [0 0])
              (ws/sync-after-command! tmp st sess-key (entry) (:stat-sig (entry)) after opts))
            (is (= :reopen (path))))
          (testing "un archivo de declaraciones borrado, ya aplicado como borrado, no reabre"
            (fs/delete (str m))
            (let [sig3 (:stat-sig (entry))
                  after (ws/current-signature! tmp st)]
              (swap! (:synced-files (entry)) assoc "kimun/m.clj" :deleted)
              (ws/sync-after-command! tmp st sess-key (entry) sig3 after opts))
            (is (= :already-applied (path))))))
      (finally
        (ws/close-sessions! st)
        (fs/delete-tree tmp)))))
