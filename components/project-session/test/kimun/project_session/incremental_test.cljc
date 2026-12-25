(ns kimun.project-session.incremental-test
  "`kimun.project-session.core/apply-incremental-files!` on a project that declares
   `def-projection`s: editing a linked document updates its projection facts
   without re-evaluating the declarations, and the session (db and engine) ends
   equal to a freshly opened one."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.core :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.sdk :as source-reading-sdk]
            [kimun.test-util.interface :as ktu]
            [kimun.project-files.interface.sdk :as project-files-sdk]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group source-reading-sdk/group project-files-sdk/group journal-sdk/group] []))

(defn- facts
  "The propositions of `session` as a set of `[r a b how by]`, order aside."
  [session]
  (into #{} (map (juxt :r :a :b :how :by)) (:propositions (:db (session/snapshot session)))))

(defn- engine-ids
  "The proposition ids the attached engine answers for."
  [session]
  (:value (session/eval! session '(set (map first (d-q '[:find ?id :where [?p :prop/id ?id]]))))))

(defn- check-incremental-projection-sync [engine-opts]
  (let [tmp (ktu/temp-dir "kimun-incr-proj-")
        _ (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
        note (str (fs/path tmp "notes" "note-alpha.md"))
        info (project-session/open-project-session tmp (assoc engine-opts :sdk test-sdk))
        s (:session info)
        decl-before (:declarations (session/snapshot s))]
    (try
      (spit note (str/replace (slurp note) "# Alpha Note" "# Alpha Renamed"))
      (project-session/apply-incremental-files! tmp s #{"notes/note-alpha.md"} ["notes/note-alpha.md"]
                                        {:readers-cache (:readers-cache info)})
      (let [fresh (:session (project-session/open-project-session tmp {:sdk test-sdk :memory true}))
            titles (fn [ss]
                     (set (for [[_ _ b] (facts ss)
                                :let [v (if (map? b) (:value b) b)]
                                :when (and (string? v) (str/includes? v "Alpha"))]
                            v)))]
        (testing "the edited title replaces the old one"
          (is (contains? (titles s) "Alpha Renamed"))
          (is (not (contains? (titles s) "Alpha Note"))))
        (testing "db and engine equal a freshly opened session"
          (is (= (facts fresh) (facts s)))
          (is (= (engine-ids fresh) (engine-ids s))))
        (testing "declarations were not re-evaluated"
          (is (identical? decl-before (:declarations (session/snapshot s))))))
      (finally
        (session/close! s)
        (fs/delete-tree tmp)))))

(deftest projection-documents-sync-incrementally
  (testing "memory engine" (check-incremental-projection-sync {:memory true}))
  (testing "database engine" (check-incremental-projection-sync {:engine :database})))

(defn- full-ingests
  "Runs `f` counting the full projection re-ingests it triggers."
  [f]
  (let [n (atom 0)
        orig @#'project-session/refresh-all-projections]
    (with-redefs-fn {#'project-session/refresh-all-projections (fn [& args] (swap! n inc) (apply orig args))}
      f)
    @n))

(deftest projection-sync-reads-only-what-changed
  (let [tmp (ktu/temp-dir "kimun-incr-proj2-")
        _ (fs/copy-tree "test/fixtures/projection" tmp {:replace-existing true})
        info (project-session/open-project-session tmp {:sdk test-sdk :memory true})
        s (:session info)
        path #(str (fs/path tmp "notes" %))
        sync! (fn [retract changed]
                (full-ingests #(project-session/apply-incremental-files! tmp s (set retract) changed
                                                                 {:readers-cache (:readers-cache info)})))
        reason #(get-in (session/remembered s) [:last-sync :full-ingest])
        same-as-fresh? (fn []
                         (let [fresh (:session (project-session/open-project-session tmp {:sdk test-sdk :memory true}))]
                           (and (= (facts fresh) (facts s))
                                (= (engine-ids fresh) (engine-ids s)))))]
    (try
      (testing "a body edit reads only that document"
        (spit (path "note-beta.md") (str/replace (slurp (path "note-beta.md")) "# Beta Note" "# Beta Edited"))
        (is (zero? (sync! ["notes/note-beta.md"] ["notes/note-beta.md"])))
        (is (nil? (reason)))
        (is (same-as-fresh?)))
      (testing "a renamed id (beta references alpha) re-ingests everything"
        (spit (path "note-alpha.md") (str/replace (slurp (path "note-alpha.md")) "id: note-alpha" "id: note-alpha2"))
        (is (= 1 (sync! ["notes/note-alpha.md"] ["notes/note-alpha.md"])))
        (is (= :ids-changed (reason)))
        (is (same-as-fresh?)))
      (testing "a new linked document re-ingests everything"
        (spit (path "note-gamma.md") (str/replace (slurp (path "note-beta.md")) "id: note-beta" "id: note-gamma"))
        (is (= 1 (sync! ["notes/note-gamma.md"] ["notes/note-gamma.md"])))
        (is (= :linked-set-changed (reason)))
        (is (same-as-fresh?)))
      (testing "a deleted linked document re-ingests everything"
        (fs/delete (path "note-gamma.md"))
        (is (= 1 (sync! ["notes/note-gamma.md"] [])))
        (is (= :linked-deleted (reason)))
        (is (same-as-fresh?)))
      (testing "a file no projection reads touches no projection"
        (spit (str (fs/path tmp "README.md")) "# readme\n")
        (is (zero? (sync! ["README.md"] ["README.md"])))
        (is (same-as-fresh?)))
      (finally
        (session/close! s)
        (fs/delete-tree tmp)))))

(deftest editing-one-document-costs-one-document
  ;; Ring 2 work contract (drafts/diseno-anillos-templates-y-paquetes.md): editing one
  ;; file costs that file, not the project. A generic project with a projection and
  ;; 120 documents, each depending on the previous one: one body edit reads one file
  ;; and one projection document, and touches only what that document says.
  (let [tmp (ktu/temp-dir "kimun-work-")
        n 120
        _ (fs/copy-tree "test/fixtures/projection/kimun" (fs/path tmp "kimun"))
        note (fn [i] (str "notes/note-" i ".md"))
        text (fn [i title]
               (str "---\nid: note-" i "\nstatus: draft\ndepends_on:\n- note-" (max 0 (dec i))
                    "\n---\n\n# " title "\n\n## Body\n\nNote " i ".\n"))
        _ (fs/create-dirs (fs/path tmp "notes"))
        _ (doseq [i (range n)] (spit (str (fs/path tmp (note i))) (text i (str "Note " i))))
        info (project-session/open-project-session tmp {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (pos? (count (filter #(str/starts-with? (str (:by %)) "projection ")
                               (:propositions (:db (session/snapshot s))))))
          "the projection reads the generated notes")
      (spit (str (fs/path tmp (note 57))) (text 57 "Edited"))
      (let [n-full (atom nil)
            {:keys [work]} (let [res (atom nil)]
                             (reset! n-full (full-ingests #(reset! res (project-session/apply-incremental-files!
                                                                        tmp s #{(note 57)} [(note 57)]
                                                                        {:readers-cache (:readers-cache info)}))))
                             @res)]
        (is (zero? @n-full))
        (is (= {:files-read 1 :retracted 1 :projection-docs 1} (select-keys work [:files-read :retracted :projection-docs])))
        (is (nil? (:full-ingest work)))
        (is (<= (:touched work) 2) "the edited file, and at most the document that links it")
        (is (= work (:last-sync (session/remembered s))) "the work is visible in the session"))
      (finally
        (session/close! s)
        (fs/delete-tree tmp)))))
