(ns kimun.typed-document.core-test
  "Unit and integration tests for `kimun.typed-document.core` and SDK projection ops."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.declaration.interface :as declare]
            [kimun.extractor.interface :as extractor]
            [kimun.host.interface :as host]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.typed-document.core :as projection]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group] []))

(def ^:private fixture-root
  "Path to the projection test fixture project."
  "test/fixtures/projection")

(defn- ev
  "Evaluates `form` inside `session` and unwraps its `:value`."
  [session form]
  (:value (session/eval! session form)))

(defn- copy-fixture-temp!
  "Copies `test/fixtures/projection` to an isolated temporary directory and returns its path."
  []
  (let [tmp (fs/create-temp-dir {:prefix "kimun-proj-test-"})]
    (fs/copy-tree fixture-root tmp {:replace-existing true})
    tmp))

(defn- with-temp-session
  "Runs `(f root session)` in an in-memory project session over a temporary copy
   of `test/fixtures/projection` (merging `extra-files` `{rel content}` before opening),
   or with `session-opts` passed to `project-session/open-project-session`."
  ([f] (with-temp-session {} {} f))
  ([extra-files session-opts f]
   (let [tmp (copy-fixture-temp!)]
     (try
       (doseq [[rel txt] extra-files]
         (let [p (fs/path tmp rel)]
           (fs/create-dirs (fs/parent p))
           (spit (str p) txt)))
       (let [{:keys [session]} (project-session/open-project-session (str tmp) (assoc (merge {:memory true} session-opts) :sdk test-sdk))]
         (f tmp session))
       (finally
         (fs/delete-tree tmp))))))

(deftest fields-from-shape-derives-facets
  (let [{:keys [session]} (project-session/open-project-session fixture-root {:sdk test-sdk :memory true})
        db (:db (session/snapshot session))
        fields (projection/fields-from-shape db "note.model/NoteShape")
        by-name (into {} (map (juxt :name identity)) fields)]
    (is (seq fields))
    (is (= true (get-in by-name ["id" :required?])))
    (is (= true (get-in by-name ["id" :single?])))
    (is (= "xsd:string" (get-in by-name ["id" :datatype])))
    (is (= "\\S" (get-in by-name ["title" :pattern])))
    (is (= ["draft" "active"] (mapv :label (get-in by-name ["status" :in]))))
    (is (= "xsd:integer" (get-in by-name ["priority" :datatype])))
    (is (= "xsd:boolean" (get-in by-name ["published" :datatype])))
    (is (= "xsd:date" (get-in by-name ["created" :datatype])))
    (is (= "vocab.sh/IRI" (get-in by-name ["wasAttributedTo" :node-kind])))
    (is (= "note.model/Note" (get-in by-name ["requires" :class])))
    (is (false? (get-in by-name ["tags" :single?])))))

(deftest validate-projection-enforces-bidirectional-parity
  (testing "field in projection without sh:property raises :projection/field-mismatch"
    (let [bad-src (str/replace (slurp (str fixture-root "/kimun/note.clj"))
                               "note.model/body {:key \"body\" :placement :section :title \"Body\"}"
                               (str "note.model/body {:key \"body\" :placement :section :title \"Body\"}\n"
                                    "            note.model/extra {:key \"extra\" :placement :frontmatter}"))]
      (is (thrown-with-msg?
           clojure.lang.ExceptionInfo
           #"not found in shape"
           (try
             (session/open {:host host/host
                            :sources [{:file "kimun/note.clj" :text bad-src}]})
             (catch clojure.lang.ExceptionInfo e
               (is (= :projection/field-mismatch (:type (ex-data e))))
               (throw e)))))))

  (testing "required sh:property omitted from projection raises :projection/field-mismatch"
    (let [bad-src (str/replace (slurp (str fixture-root "/kimun/note.clj"))
                               "note.model/status {:key \"status\" :placement :frontmatter}\n"
                               "")]
      (is (thrown-with-msg?
           clojure.lang.ExceptionInfo
           #"omits it from :fields"
           (try
             (session/open {:host host/host
                            :sources [{:file "kimun/note.clj" :text bad-src}]})
             (catch clojure.lang.ExceptionInfo e
               (is (= :projection/field-mismatch (:type (ex-data e))))
               (throw e))))))))

(deftest session-auto-ingests-linked-documents-and-skips-unreadable
  (with-temp-session
    {"notes/note-broken.md" "Not valid template at all without heading or frontmatter.\n"}
    {}
    (fn [_root session]
      (let [rules (ev session '(projection-rules "NoteDoc"))
            rep (ev session '(projection-report))
            titles (set (ev session '(q '[:find [?t ...]
                                          :where
                                          [?p :prop/r "vocab.dcterms/title"]
                                          [?p :prop/b ?b]
                                          [?b :entity/label ?t]])))
            statuses (set (ev session '(q '[:find ?f ?s
                                            :where
                                            [?p :prop/r "note.model/status"]
                                            [?p :prop/a ?a]
                                            [?a :anchor/path ?f]
                                            [?p :prop/b ?b]
                                            [?b :term/name ?s]])))
            deps (set (ev session '(q '[:find [?bid ...]
                                        :where
                                        [?p :prop/r "vocab.dcterms/requires"]
                                        [?p :prop/a-id "anchor:notes/note-beta.md"]
                                        [?p :prop/b-id ?bid]])))]
        (is (= "NoteDoc" (:projection rules)))
        (is (= "note.model/Note" (:class rules)))
        (is (= "note.model/NoteShape" (:shape rules)))
        (is (= 10 (count (:rules rules))))

        ;; Two readable files + one unreadable finding; session stayed alive.
        (is (= 3 (:files rep)))
        (is (= 2 (:read rep)))
        (is (= 1 (count (:findings rep))))
        (is (= :projection/unreadable (get-in rep [:findings 0 :code])))
        (is (= "notes/note-broken.md" (get-in rep [:findings 0 :path])))

        ;; Extracted :observed facts queryable in Kernel DB
        (is (contains? titles "Alpha Note"))
        (is (contains? titles "Beta Note"))
        (is (contains? statuses ["notes/note-alpha.md" "note.model/status-active"]))
        (is (contains? statuses ["notes/note-beta.md" "note.model/status-draft"]))

        ;; Reference resolved via id->path and literal fallback when unresolved
        (is (contains? deps "anchor:notes/note-alpha.md"))
        (is (contains? deps "lit:\"note-missing\""))))))

(deftest projection-report-handles-single-projection-and-shacl
  (with-temp-session
    (fn [_root session]
      (let [rep (ev session '(projection-report "NoteDoc"))]
        (is (= "NoteDoc" (:projection rep)))
        (is (= 2 (:files rep)))
        (is (= 2 (:read rep)))
        (is (empty? (:findings rep)))
        ;; Fixture note-beta depends on "note-missing", so SHACL flags ClassConstraintComponent
        (is (false? (:conforms rep)))
        (is (= 1 (count (:violations rep))))
        (is (= "vocab.dcterms/requires" (get-in rep [:violations 0 :path])))
        (is (= "sh:ClassConstraintComponent" (get-in rep [:violations 0 :constraint])))
        (is (= 2 (get-in rep [:roundtrip-summary :total])))))))

(deftest deterministic-render-roundtrip-property
  (with-temp-session
    (fn [_root session]
      (let [db (:db (session/snapshot session))
            tpl (get-in db [:projections "NoteDoc" :spec :template])
            sample {"id" "note-gamma"
                    "status" "active"
                    "priority" 5
                    "published" false
                    "created" "2026-12-02"
                    "author" "maria"
                    "depends_on" ["note-alpha"]
                    "tags" ["spec" "v2"]
                    "title" "Gamma Note"
                    "body" "Clean round-trip body."}
            rendered-1 (projection/render db "NoteDoc" sample)
            extracted (extractor/extract-raw tpl rendered-1)
            rendered-2 (projection/render db "NoteDoc" extracted)]
        (is (= rendered-1 rendered-2))))))

(deftest edit-policy-may-reference-an-odrl-policy
  ;; decision 35 onto the shipped vocab.odrl (2026-12-15): :edit-policy
  ;; {:policy P} resolves to the decision its declared ODRL rules dictate
  (let [src (slurp (str fixture-root "/kimun/note.clj"))
        with-odrl (-> src
                      (str/replace "[vocab.sh :as sh]))" "[vocab.sh :as sh]\n            [vocab.odrl :as odrl]))")
                      (str/replace "   :fields {note.model/id" "   :edit-policy {:policy \"editors\"}\n   :fields {note.model/id")
                      (str "\n(odrl/permission editors open-rule)\n(odrl/action open-rule odrl/modify)\n"))]
    (with-temp-session
      {"kimun/note.clj" with-odrl}
      {}
      (fn [_root session]
        (let [rules (ev session '(projection-rules "NoteDoc"))]
          (is (= "editors" (get-in rules [:edit-policy :policy])))
          (is (= :accept (get-in rules [:edit-policy :decision]))
              "a permission of modify with no assignee and no duty accepts"))))))

(deftest roundtrip-reports-semantic-equality-separately-from-bytes
  ;; tutor_apoe finding (4): render canonicalizes YAML, so byte equality
  ;; almost never holds; semantic equality (re-read payload == payload) is
  ;; reported on its own and byte-only diffs stop being blanket losses.
  (with-temp-session
    (fn [root session]
      (let [db (:db (session/snapshot session))
            proj (get-in db [:projections "NoteDoc"])
            text (slurp (str (fs/path root "notes/note-alpha.md")))
            payload (:payload (projection/read-document db proj "notes/note-alpha.md" text))
            rt (projection/compare-roundtrip db proj "notes/note-alpha.md" text payload)]
        (is (true? (or (:exact? rt) (:semantic? rt))) (pr-str rt))
        (is (empty? (:losses rt))
            "a normalization-only diff is not reported as a loss")))))

(deftest write-projection-validates-merges-and-respects-guards
  (testing "updates field on disk and reloads live session graph"
    (with-temp-session
      (fn [tmp session]
        (let [res (ev session '(write-projection! "notes/note-beta.md" {:status "active" :priority 3}))
              statuses (set (ev session '(q '[:find [?s ...]
                                              :where
                                              [?p :prop/r "note.model/status"]
                                              [?p :prop/a-id "anchor:notes/note-beta.md"]
                                              [?p :prop/b ?b]
                                              [?b :term/name ?s]])))
              disk-txt (slurp (str (fs/path tmp "notes/note-beta.md")))]
          (is (true? (:written res)))
          (is (= "NoteDoc" (:projection res)))
          (is (string? (:content-hash res)))
          (is (contains? statuses "note.model/status-active"))
          (is (not (contains? statuses "note.model/status-draft")))
          (is (str/includes? disk-txt "priority: 3"))
          (is (str/includes? disk-txt "# Beta Note"))))))

  (testing "rejects unknown fields and invalid values without touching file"
    (with-temp-session
      (fn [tmp session]
        (let [p (fs/path tmp "notes/note-alpha.md")
              orig (slurp (str p))]
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"has no field"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:bogus "x"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :projection/unknown-field (:type (ex-data e))))
                   (throw e)))))
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"invalid xsd:date literal"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:created "not-a-date"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :projection/bad-value (:type (ex-data e))))
                   (throw e)))))
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"not in sh:in"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:status "nonexistent"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :projection/bad-value (:type (ex-data e))))
                   (throw e)))))
          (is (= orig (slurp (str p))))))))

  (testing "expected-hash conflict and 3-way merge with :base"
    (with-temp-session
      (fn [tmp session]
        (let [p (fs/path tmp "notes/note-alpha.md")
              base-txt (slurp (str p))]
          ;; External edit to title only
          (spit (str p) (str/replace base-txt "# Alpha Note" "# Alpha Renamed"))
          ;; Stale expected-hash without :base -> :authoring/conflict
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"changed|conflict"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:status "draft"} {:expected-hash "sha256:stale"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :authoring/conflict (:type (ex-data e))))
                   (throw e)))))
          ;; With :base + stale hash on non-overlapping change -> clean 3-way merge
          (let [res (ev session
                        (list 'write-projection! "notes/note-alpha.md"
                              {:status "draft"}
                              {:expected-hash "sha256:stale" :base base-txt}))
                disk-txt (slurp (str p))]
            (is (true? (:merged res)))
            (is (str/includes? disk-txt "status: draft"))
            (is (str/includes? disk-txt "# Alpha Renamed")))))))

  (testing "--read-only session rejects write-projection! without touching file"
    (with-temp-session
      {}
      {:read-only true}
      (fn [tmp session]
        (let [orig (slurp (str (fs/path tmp "notes/note-alpha.md")))]
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"read-only"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:status "draft"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :eval/read-only (:type (ex-data e))))
                   (throw e)))))
          (is (= orig (slurp (str (fs/path tmp "notes/note-alpha.md")))))))))

  (testing ":before-write hook :reject blocks write-projection!"
    (with-temp-session
      {"kimun/guard.clj" (str "(ns note.guard)\n"
                              "(def-hook no-drafts\n"
                              "  \"Reject saving notes with status draft.\"\n"
                              "  {:on #{:before-write} :effect :reject :scope :calculate\n"
                              "   :run (fn [ctx] (when (clojure.string/includes? (str (:text ctx)) \"status: draft\")\n"
                              "                    {:reject \"drafts blocked\"}))})\n")}
      {}
      (fn [tmp session]
        (let [orig (slurp (str (fs/path tmp "notes/note-alpha.md")))]
          (is (thrown-with-msg?
               clojure.lang.ExceptionInfo
               #"drafts blocked"
               (try
                 (session/eval! session '(write-projection! "notes/note-alpha.md" {:status "draft"}))
                 (catch clojure.lang.ExceptionInfo e
                   (is (= :action/rejected (:type (ex-data e))))
                   (throw e)))))
          (is (= orig (slurp (str (fs/path tmp "notes/note-alpha.md"))))))))))

(def ^:private special-forms
  "A projection over a subclass of note.model/Note whose own shape only adds `extra`."
  (str "\n(relation extra \"Extra.\" {:kind :datatype})\n"
       "(rdfs/subClassOf note.model/Special note.model/Note)\n"
       "(sh/NodeShape note.model/SpecialShape {sh/targetClass note.model/Special "
       "sh/property [{sh/path note.model/extra sh/maxCount 1 sh/datatype xsd/integer}]})\n"
       "(def-projection SpecialDoc \"A note with an extra.\" {:class note.model/Special :shape note.model/SpecialShape "
       ":template \"---\\nid: ⸢rev•id⸥\\nstatus: ⸢rev•status⸥\\n---\\n\\n# ⸢rev•title⸥\\n\\n## Body\\n\\n⸢rev•body⸥\\n\\n## Extra\\n\\n⸢optrev•extra⸥\\n\" "
       ":fields {note.model/id {:key \"id\" :placement :frontmatter} note.model/status {:key \"status\" :placement :frontmatter} "
       "dcterms/title {:key \"title\" :placement :title} note.model/body {:key \"body\" :placement :section :title \"Body\"} "
       "note.model/extra {:key \"extra\" :placement :section :title \"Extra\"}}})\n"))

(deftest a-projection-over-a-subclass-takes-the-fields-of-the-base-shape
  ;; SHACL: a shape whose sh:targetClass is Note applies to the instances of its subclasses
  (let [src (str (slurp (str fixture-root "/kimun/note.clj")) special-forms)
        s (session/open {:host host/host :sources [{:file "kimun/note.clj" :text src}]})
        db (:db (session/snapshot s))
        proj (get-in db [:projections "SpecialDoc"])
        paths (set (map :path (projection/projection-shape-fields db proj)))]
    (is (contains? paths "note.model/extra"))
    (is (contains? paths "note.model/body") "the base shape's property")
    (is (= "note.model/extra" (:path (first (projection/projection-shape-fields db proj)))) "own shape first")
    (testing "a required property of the base shape cannot be left out of the projection"
      (let [bad (str/replace src "note.model/body {:key \"body\" :placement :section :title \"Body\"} note.model/extra" "note.model/extra")]
        (is (thrown-with-msg? clojure.lang.ExceptionInfo #"omits it from :fields"
                              (session/open {:host host/host :sources [{:file "kimun/note.clj" :text bad}]})))))))

    (deftest a-section-is-read-with-or-without-its-prompt-and-its-absence-is-named
  ;; The guidance line a template puts under a heading (`_Name it._`) is text for the reader,
  ;; not a value: a document that leaves it out still extracts its section (2026-12-13). When
  ;; the section itself is gone, the failure names the section and the prompt.
  (let [tmp (ktu/temp-dir "kimun-prompt-")
        ;; A fixture copy (git 67e033c2^), not the live desk file: finished desk tasks are
        ;; deleted, and a test must not read whatever the desk happens to hold today.
        real (slurp "components/typed-document/test/kimun/typed_document/fixtures/task-remates.md")
        prompt "_Name the observable condition that makes the task complete._\n\n"
        doc (fs/path tmp "task.md")
        run (fn [] (:envelope (command/run ["extract" "TaskDoc" "--input" (str doc)]
                                       {"USER" "tester"} "." test-sdk/base)))]
    (testing "with the prompt, as the template writes it"
      (spit (str doc) real)
      (let [e (run)]
        (is (true? (:ok e)) (pr-str e))
        (is (re-find #"El residente refleja" (str (get-in e [:data :payload "done_when"]))))))
    (testing "without the prompt the section body is still read"
      (spit (str doc) (str/replace real prompt ""))
      (let [e (run)]
        (is (true? (:ok e)) (pr-str e))
        (is (re-find #"El residente refleja" (str (get-in e [:data :payload "done_when"]))))))
    (testing "a document without the section is `validate/missing`, and says which section"
      (spit (str doc) (str/replace real (str "## Done When\n\n" prompt
                                             "El residente refleja una edición de `kimun/**/*.clj` sin reiniciar, `doctor --compact` reporta `compacted? true`, `declare remove` falla en vez de escribir si el proyecto deja de evaluar, los helpers de los readers viven en un solo lugar, y el benchmark de ~2.500 documentos queda medido (eval inicial 33.310,6 ms; residente tibio 515,6 ms).\n") ""))
      (let [e (run)]
        (is (false? (:ok e)) (pr-str e))
        (is (= "validate/missing" (get-in e [:error :type])))
        (is (re-find #"done_when" (get-in e [:error :message])))
        (is (re-find #"prompt line" (get-in e [:error :message])) (get-in e [:error :message]))))))

(def ^:private linked-decls
  "(ns app.linked
  {:iri \"urn:kimun:test:linked:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.dcterms :as dcterms] [vocab.sh :as sh]))

(rdf/type app.linked/Note rdfs/Class)

(sh/NodeShape app.linked/NoteShape
  {sh/targetClass app.linked/Note
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path app.linked/owner sh/maxCount 1 sh/datatype xsd/string}
                {sh/path app.linked/goal sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection NoteDoc
  \"Note projection.\"
  {:class app.linked/Note
   :shape app.linked/NoteShape
   :template \"---\\nowner: ⸢rev•owner⸥\\n---\\n# ⸢rev•title⸥\\n\\n## Goal\\n\\n⸢rev•goal⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}
            app.linked/owner {:key \"owner\" :placement :frontmatter}
            app.linked/goal {:key \"goal\" :placement :section :title \"Goal\"}}})

(isa (files \"notes/*.md\") app.linked/Note)
")

(deftest extract-and-validate-follow-the-projection-that-reads-the-document
  (let [tmp (str (ktu/temp-dir "kimun-linked-"))
        doc "---\nid: x\n---\n# A\n\n## Goal\n\n"
        run (fn [command rel]
              (:envelope (command/run [command "NoteDoc" "--input" rel] {"USER" "tester"} tmp test-sdk/base)))]
    (fs/create-dirs (fs/path tmp "kimun"))
    (fs/create-dirs (fs/path tmp "notes"))
    (spit (str (fs/path tmp "kimun" "models.clj")) linked-decls)
    (spit (str (fs/path tmp "notes" "a.md")) doc)
    (spit (str (fs/path tmp "loose.md")) doc)
    (testing "on a document of the projection, an optional field may be absent and an empty section is a value"
      (let [e (run "extract" "notes/a.md")]
        (is (true? (:ok e)) (pr-str e))
        (is (= {"title" "A" "goal" ""} (get-in e [:data :payload]))))
      (is (true? (:ok (run "validate" "notes/a.md")))))
    (testing "a required field that is not there is still missing"
      (spit (str (fs/path tmp "notes" "b.md")) "# B\n")
      (let [e (run "extract" "notes/b.md")]
        (is (= "validate/missing" (get-in e [:error :type])) (pr-str e))
        (is (= ["goal"] (get-in e [:error :data :fields])))))
    (testing "a file no projection reads is measured by the markers of the model"
      (let [e (run "extract" "loose.md")]
        (is (= ["owner" "goal"] (get-in e [:error :data :fields])) (pr-str e))
        (is (str/includes? (get-in e [:error :message]) "its body is empty"))))))
