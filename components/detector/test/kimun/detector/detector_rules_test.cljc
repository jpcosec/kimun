(ns kimun.detector.detector-rules-test
  "Tests for Point 10 and follow-up fixes #2-#5:
   - same-context SCXML undo/redo over content-addressed proposition IDs
   - SCXML functions exposed inside bare `session/open` + SDK `'fields-remove!`
   - projection git-blob cache hit & invalidation
   - closed `(mutation x class) -> action` rules + SHA-256 idempotency seals
   - resident `kimun.detector` (`:noop`, `:doc-edited`, `:file-changed` + `on_delete`,
     `:contract-changed`, `:declaration-broken`, `:anchor-changed`)
   - HTTP `/detector/status` & `/detector/tick` and CLI `stores heartbeat`"
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.action.interface.rules :as rules]
            [kimun.cli.main :as main]
            [kimun.detector.detector :as detector]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.http.support :refer [req with-server]]
            [kimun.session-command.interface :as plugin]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.scxml.interface :as sm]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [kimun.typed-document.interface :as typed-document]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group] []))

(defn- git! [dir & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- init-git! [dir]
  (git! dir "init")
  (git! dir "config" "user.email" "test@kimun.local")
  (git! dir "config" "user.name" "Kimun Test")
  (git! dir "add" "-A")
  (git! dir "commit" "-m" "init"))

(deftest same-context-undo-and-redo-preserve-replaces-history
  (let [s (session/open {:sources [{:file "kimun/lifecycle.clj"
                                    :text (slurp (io/resource "kimun/scxml/item_lifecycle.clj"))}]})
        d0 (:db (session/snapshot s))
        p-draft (first (filter #(and (= "lifecycle/state" (:r %)) (= {:term "lifecycle/item-d"} (:a %)))
                               (sm/standing d0)))
        ;; draft -> active
        d1 (db/transact d0 host/host [{:op :assert :r "lifecycle/state" :a {:term "lifecycle/item-d"}
                                       :b {:term "lifecycle/active"} :context "lifecycle"
                                       :replaces (:id p-draft) :reason "activate"}])
        _ (is (= "lifecycle/active" (:state (sm/current-state d1 "lifecycle/ItemLifecycle" "lifecycle/item-d"))))
        u1 (sm/undo d1 "lifecycle/ItemLifecycle" "lifecycle/item-d")
        _ (is (true? (:allowed? u1)))
        _ (is (= "lifecycle/draft" (:target u1)))
        ;; active -> draft (undo in the SAME context!)
        d2 (db/transact d1 host/host [{:op :assert :r "lifecycle/state" :a {:term "lifecycle/item-d"}
                                       :b {:term (:target u1)} :context "lifecycle"
                                       :replaces (:replaces u1) :reason "undo"}])
        _ (is (= "lifecycle/draft" (:state (sm/current-state d2 "lifecycle/ItemLifecycle" "lifecycle/item-d"))))
        chk-undo (sm/check-change d2 (assoc p-draft :replaces (:replaces u1)))
        _ (is (true? (:valid? chk-undo)))
        _ (is (= :undo (:kind chk-undo)))
        ;; draft -> active again (redo in the SAME context!)
        p-draft2 (first (filter #(and (= "lifecycle/state" (:r %)) (= {:term "lifecycle/item-d"} (:a %)))
                                (sm/standing d2)))
        d3 (db/transact d2 host/host [{:op :assert :r "lifecycle/state" :a {:term "lifecycle/item-d"}
                                       :b {:term "lifecycle/active"} :context "lifecycle"
                                       :replaces (:id p-draft2) :reason "redo"}])]
    (is (= "lifecycle/active" (:state (sm/current-state d3 "lifecycle/ItemLifecycle" "lifecycle/item-d")))
        "re-asserting state in same context must win over prior undo")
    (let [u2 (sm/undo d3 "lifecycle/ItemLifecycle" "lifecycle/item-d")]
      (is (true? (:allowed? u2)))
      (is (= "lifecycle/draft" (:target u2))))))

(deftest bare-session-exposes-scxml-and-sdk-exposes-fields-remove
  (let [s (session/open {:sources [{:file "kimun/lifecycle.clj"
                                    :text (slurp (io/resource "kimun/scxml/item_lifecycle.clj"))}]})
        mids (mapv :id (:value (session/eval! s "(scxml-machines)")))
        cur (:value (session/eval! s "(scxml-current-state \"lifecycle/ItemLifecycle\" \"lifecycle/item-d\")"))
        tr (:value (session/eval! s "(scxml-transition \"lifecycle/ItemLifecycle\" \"lifecycle/item-d\" \"start\")"))
        ret (:value (session/eval! s "(scxml-on-retract \"lifecycle/ItemLifecycle\" \"lifecycle/item-d\")"))]
    (is (= ["lifecycle/ItemLifecycle"] mids))
    (is (= "lifecycle/draft" (:state cur)))
    (is (true? (:allowed? tr)))
    (is (= "lifecycle/active" (:target tr)))
    (is (true? (:allowed? ret)))
    (is (= "lifecycle/closed" (:target ret))))

  (testing "SDK fields-remove! deletes an optional field from projection markdown"
    (let [root (str (ktu/temp-dir "kimun-fields-remove-"))]
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "notes.clj"))
            "(ns s.notes
  {:iri \"urn:kimun:test:notes:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.dcterms :as dcterms] [vocab.sh :as sh]))
(relation isa \"Binds file\" {:kind :object})
(rdf/type s.notes/Note rdfs/Class)
(sh/NodeShape s.notes/NoteShape
  {sh/targetClass s.notes/Note
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path dcterms/description sh/maxCount 1 sh/datatype xsd/string}]})
(def-projection NoteProj \"Note projection\"
  {:class s.notes/Note
   :shape s.notes/NoteShape
   :template \"# ⸢rev•title⸥\\n\\n## Summary\\n\\n⸢optrev•summary⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}
            dcterms/description {:key \"summary\" :placement :section :title \"Summary\"}}})
(isa (files \"notes/*.md\") s.notes/Note)\n")
      (fs/create-dirs (fs/path root "notes"))
      (spit (str (fs/path root "notes" "a.md")) "# Alpha\n\n## Summary\n\nTemporary summary.\n")
      (let [res (plugin/eval-command ["(fields-remove! \"notes/a.md\" \"summary\")"]
                                      {:sdk test-sdk :memory true}
                                      {:cwd root})]
        (is (true? (:ok res)))
        (is (not (str/includes? (slurp (str (fs/path root "notes" "a.md"))) "Temporary summary"))))
      (let [res2 (plugin/eval-command ["(scxml-machines)"] {:sdk test-sdk :memory true} {:cwd root})]
        (is (true? (:ok res2)))))))

(deftest projection-ingest-uses-and-invalidates-git-blob-cache
  (let [s (session/open {:sources [{:file "kimun/p.clj"
                                    :text "(ns s.p
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.dcterms :as dcterms] [vocab.sh :as sh]))
(relation isa \"Binds\" {:kind :object})
(rdf/type s.p/Doc rdfs/Class)
(sh/NodeShape s.p/DocShape
  {sh/targetClass s.p/Doc
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})
(def-projection DocP \"DocP\"
  {:class s.p/Doc :shape s.p/DocShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})
(isa (files \"docs/*.md\") s.p/Doc)\n"}]})
        db (:db (session/snapshot s))
        store (atom {})
        puts (atom 0)
        hits (atom 0)
        hashes (atom {"docs/a.md" "blob-1"})
        texts (atom {"docs/a.md" "# Hello\n"})
        cache-opt {:blob-hashes @hashes
                   :reader-key (fn [spec] (str "rk1:" spec))
                   :get (fn [k]
                          (when-let [v (get @store k)]
                            (swap! hits inc)
                            v))
                   :put! (fn [k v]
                           (swap! puts inc)
                           (swap! store assoc k v))}
        ing1 (typed-document/ingest-project db ["docs/a.md"] @texts {:roundtrip? false :cache cache-opt})
        puts-after-1 @puts
        ing2 (typed-document/ingest-project db ["docs/a.md"] @texts {:roundtrip? false :cache cache-opt})
        hits-after-2 @hits
        _ (swap! hashes assoc "docs/a.md" "blob-2")
        _ (swap! texts assoc "docs/a.md" "# Updated\n")
        ing3 (typed-document/ingest-project db ["docs/a.md"] @texts
                                        {:roundtrip? false
                                         :cache (assoc cache-opt :blob-hashes @hashes)})]
    (is (= 2 puts-after-1) "first ingest populates pass1 + pass2 cache entries")
    (is (= 2 hits-after-2) "second ingest hits both cached entries on matching blob hash")
    (is (= 4 @puts) "blob change invalidates cache and repopulates both entries")
    (is (= (:ops ing1) (:ops ing2)))
    (is (not= (:ops ing1) (:ops ing3)) "blob hash change invalidates cache and re-ingests")))

(deftest closed-rule-table-validates-matches-and-seals-idempotently
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"invalid mutation rule"
                        (rules/check-rule {:name "bad-mut" :mutation :unknown :action :reindex})))
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"invalid mutation rule"
                        (rules/check-rule {:name "bad-act" :mutation :doc-edited :action :arbitrary-eval})))
  (let [rule (rules/check-rule {:name "reindex-notes"
                                :mutation :doc-edited
                                :class "Note"
                                :action :reindex})
        ev {:mutation :doc-edited :subject "doc:notes/a.md" :path "notes/a.md"
            :state-hash "h1" :classes ["s.n/Note"]}
        p1 (rules/plan-actions host/host [rule] [ev] #{})
        p2 (rules/plan-actions host/host [rule] [ev] (:new-seals p1))]
    (is (= 1 (count (:actions p1))))
    (is (empty? (:actions p2)))
    (is (= 1 (count (:skipped-seals p2))))))

(defn- setup-detector-project []
  (let [dir (str (ktu/temp-dir "kimun-detector-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "lifecycle.clj"))
          (slurp (io/resource "kimun/scxml/item_lifecycle.clj")))
    (spit (str (fs/path dir "kimun" "project.clj"))
          "(ns s.proj
  {:iri \"urn:kimun:test:proj:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.dcterms :as dcterms] [vocab.sh :as sh] [lifecycle]))
(relation isa \"Binds\" {:kind :object})
(relation supports \"Supports\" {:kind :object})
(rdf/type s.proj/Spec rdfs/Class)
(sh/NodeShape s.proj/SpecShape
  {sh/targetClass s.proj/Spec
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})
(def-projection SpecProj \"Spec projection\"
  {:class s.proj/Spec :shape s.proj/SpecShape
   :template \"# ⸢rev•title⸥\\n\\n## Status\\n\\nopen\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})
(isa (files \"docs/*.md\") s.proj/Spec)
(supports claim (at \"docs/spec.md\" [\"Spec Alpha\" \"Status\"] {:type :paragraph :n 1}))\n")
    (spit (str (fs/path dir "docs" "spec.md")) "# Spec Alpha\n\n## Status\n\nopen\n")
    (init-git! dir)
    dir))

(deftest resident-detector-emits-all-mutation-kinds-and-respects-seals
  (let [dir (setup-detector-project)
        rules [{:name "on-edit" :mutation :doc-edited :class :* :action :reindex}
               {:name "on-anchor" :mutation :anchor-changed :class :* :action :revalidate}
               {:name "on-contract" :mutation :contract-changed :class :* :action :reindex}
               {:name "on-broken" :mutation :declaration-broken :class :* :action :needs-human}
               {:name "on-file" :mutation :file-changed :class :* :action :propose}]
        det (detector/open-detector dir {:rules rules :memory? true})]
    (try
      (testing "immediate repeat tick is a fast :noop"
        (let [t0 (detector/tick! det)]
          (is (= :noop (:mode t0)))
          (is (empty? (:events t0)))
          (is (empty? (:actions t0)))))

      (testing "editing docs/spec.md emits :doc-edited + :anchor-changed and fires rule once"
        ;; Move paragraph to line shift & edit content so anchor becomes loose/moved
        (spit (str (fs/path dir "docs" "spec.md")) "# Spec Alpha\n\nExtra intro line.\n\n## Status\n\nchanged-text\n")
        (let [t1 (detector/tick! det)
              t2 (detector/tick! det)
              t-full (detector/tick! det {:full? true})]
          (is (= :incremental-files (:mode t1)))
          (is (some #(= :doc-edited (:mutation %)) (:events t1)))
          (is (some #(= :anchor-changed (:mutation %)) (:events t1)))
          (is (seq (:actions t1)))
          (is (= :noop (:mode t2)))
          (is (seq (:skipped-seals t-full)) "same anchor state seal skips re-firing")))

      (testing "adding then deleting a file triggers :file-changed and on-retract SCXML lookup"
        (spit (str (fs/path dir "docs" "temp.md")) "# Temp Doc\n\n## Status\n\nopen\n")
        (let [t-add (detector/tick! det)]
          (is (= :incremental-files (:mode t-add)))
          (is (some #(and (= :file-changed (:mutation %)) (= :added (:change %))) (:events t-add))))
        (fs/delete (fs/path dir "docs" "temp.md"))
        (let [t-del (detector/tick! det)]
          (is (= :incremental-files (:mode t-del)))
          (is (some #(and (= :file-changed (:mutation %)) (= :deleted (:change %))) (:events t-del)))))

      (testing "editing a declaration file triggers :rebuild + :contract-changed; broken .clj emits :declaration-broken"
        (spit (str (fs/path dir "kimun" "extra.clj"))
              "(ns s.extra)\n(relation helper-rel \"helper relation\")\n")
        (let [t-decl (detector/tick! det)]
          (is (= :rebuild (:mode t-decl)))
          (is (some #(= :contract-changed (:mutation %)) (:events t-decl))))
        (spit (str (fs/path dir "kimun" "broken.clj")) "(ns s.broken\n(defn unclosed [")
        (let [t-brk (detector/tick! det)]
          (is (= :rebuild (:mode t-brk)))
          (is (some #(= :declaration-broken (:mutation %)) (:events t-brk)))
          (is (= 1 (count (:declaration-errors t-brk))))))
      (finally
        (detector/close-detector! det)))))

(deftest http-detector-routes-and-heartbeat-work-with-resident-detector
  (with-server
    (fn [proj]
      (fs/create-dirs (fs/path proj "kimun"))
      (spit (str (fs/path proj "doc.md")) "# Title\n\n## Body\n\nhi\n")
      (spit (str (fs/path proj "kimun" "rules.clj"))
            "(ns s.rules)\n(relation supports \"s\")\n(supports claim (at \"doc.md\" [\"Title\" \"Body\"] {:type :paragraph :n 1}))\n"))
    (fn [base proj]
      (let [st (req :get (str base "/detector/status"))
            _ (is (= 200 (:status st)))
            _ (is (true? (get-in st [:json :ok])))
            t1 (req :post (str base "/detector/tick") {})
            _ (is (= 200 (:status t1)))
            _ (is (= "noop" (get-in t1 [:json :data :mode])))
            _ (spit (str (fs/path proj "doc.md")) "# Title\n\n## Body\n\nupdated\n")
            t2 (req :post (str base "/detector/tick")
                    {:rules [{:name "r-edit" :mutation "doc-edited" :action "reindex"}]})
            _ (is (= 200 (:status t2)))
            _ (is (= "incremental-files" (get-in t2 [:json :data :mode])))
            _ (is (= 1 (count (get-in t2 [:json :data :actions]))))]
        (let [lines-out (with-out-str
                          (main/run ["stores" "heartbeat" "--interval" "0.1" "--beats" "2"]
                                    {"USER" "tester"} proj))
              parsed (mapv #(json/parse-string % true) (remove str/blank? (str/split-lines lines-out)))]
          (is (= ["started" "beat" "beat" "stopped"] (mapv :event parsed)))
          (is (= 1 (get-in (nth parsed 1) [:detector :ticks])))
          (is (= 2 (get-in (nth parsed 2) [:detector :ticks])))
          (is (= "noop" (get-in (nth parsed 2) [:detector :mode]))))))))
