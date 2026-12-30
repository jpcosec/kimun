(ns kimun.doctor.base-test
  "The diagnosis of the knowledge base (`kimun check` with no name):
   - `kimun.doctor.base/check` classifying `:expected | :repairable | :error`, by part
   - CLI `kimun check [--strict] [--only ...]`
   - Markdown `:span` Web Annotation `oa:TextQuoteSelector` via `markdown/span-anchor`"
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as declared]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.doctor.base :as doctor]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.project-session.interface :as project-session]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.sdk :as shacl-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [shacl-sdk/group] []))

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

(defn- make-healthy-project []
  (let [dir (str (ktu/temp-dir "kimun-doctor-ok-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          ;; the paragraph carries a [[link]] (outside the SLDB-MD profile), so it is an :opaque block
          "(ns s.rules)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\" [\"Intro\"] {:type :opaque :n 1}))\n")
    (spit (str (fs/path dir "docs" "target.md")) "# Target\n\nok\n")
    (spit (str (fs/path dir "docs" "a.md")) "# Intro\n\nSee [[target]].\n")
    (init-git! dir)
    dir))

(deftest doctor-reports-ok-on-healthy-git-project
  (let [dir (make-healthy-project)
        rep (doctor/check dir {:sdk test-sdk})
        cli-res (:envelope (command/run ["check"] {"USER" "tester"} dir test-sdk/base))]
    (is (= "ok" (:verdict rep)))
    (is (true? (:ok? rep)))
    ;; Without kimun.include.edn, only an :expected informational finding may appear
    (is (zero? (get-in rep [:summary :error])))
    (is (zero? (get-in rep [:summary :repairable])))
    (is (true? (:ok cli-res)))
    (is (= "ok" (get-in cli-res [:data :verdict])))))

(deftest doctor-classifies-repairable-anchors-and-generated-docs
  (let [dir (str (ktu/temp-dir "kimun-doctor-rep-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.rep)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/spec.md\" [\"Spec\" \"Status\"] {:type :paragraph :n 1}))\n(generated \"out/summary.md\" (fn [_] \"# Generated v1\\n\"))\n")
    (spit (str (fs/path dir "docs" "spec.md")) "# Spec\n\n## Status\n\nopen\n")
    (init-git! dir)
    ;; Change the anchored paragraph -> its only support no longer resolves the
    ;; same, the node is :loose (:repairable); out/summary.md missing -> :repairable
    (spit (str (fs/path dir "docs" "spec.md")) "# Spec\n\n## Status\n\nclosed\n")
    (let [rep (doctor/check dir {:sdk test-sdk})
          rep-codes (set (map :code (get-in rep [:by-severity :repairable])))
          cli-default (:envelope (command/run ["check"] {"USER" "tester"} dir test-sdk/base))
          cli-strict (:envelope (command/run ["check" "--strict"] {"USER" "tester"} dir test-sdk/base))]
      (is (= "repairable" (:verdict rep)))
      (is (true? (:ok? rep)))
      (is (contains? rep-codes "anchors/loose"))
      (is (contains? rep-codes "generated/missing"))
      (is (every? :repair (get-in rep [:by-severity :repairable])))
      (is (true? (:ok cli-default)))
      (is (false? (:ok cli-strict)))
      (is (= 3 (:exit cli-strict))))))

(deftest an-anchor-to-a-deleted-file-is-one-finding
  (let [dir (str (ktu/temp-dir "kimun-doctor-gone-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          (str "(ns s.gone)\n(relation supports \"Supports\" {:kind :object})\n"
               "(supports claim (at \"docs/gone.md\"))\n"
               "(supports other (at \"docs/gone.md\"))\n"
               "(supports other (at \"docs/kept.md\" [\"Kept\"] {:type :paragraph :n 1}))\n"))
    (spit (str (fs/path dir "docs" "kept.md")) "# Kept\n\nuno\n")
    (init-git! dir)
    (spit (str (fs/path dir "docs" "kept.md")) "# Kept\n\nchanged\n")
    (let [rep (doctor/check dir {:sdk test-sdk :full true})
          found (filter #(= :anchors (:category %)) (:findings rep))]
      (testing "the gone file is only file-missing, with a remedy"
        (is (= [["anchors/file-missing" "docs/gone.md"] ["anchors/file-missing" "docs/gone.md"]]
               (->> found (filter #(= :error (:severity %))) (filter #(= "docs/gone.md" (:doc %)))
                    (map (juxt :code :doc)))))
        (is (every? :repair (filter #(= "anchors/file-missing" (:code %)) found))))
      (testing "the node with another anchor still says that one changed"
        (is (= [["docs/kept.md"]]
               (->> found (filter #(= :repairable (:severity %))) (map (juxt :doc)))))))))

(deftest doctor-names-the-file-whose-anchor-changed-when-a-node-has-several
  ;; one node anchored in two files; only beta.md changes -> the finding names
  ;; beta.md, never gamma.md (found by sldb's tests/eval on 2026-12-07)
  (let [dir (str (ktu/temp-dir "kimun-doctor-multi-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          (str "(ns s.multi)\n(relation supports \"Supports\" {:kind :object})\n"
               "(supports claim (at \"docs/beta.md\" [\"Beta\"] {:type :paragraph :n 1}))\n"
               "(supports claim (at \"docs/gamma.md\" [\"Gamma\"] {:type :paragraph :n 1}))\n"))
    (spit (str (fs/path dir "docs" "beta.md")) "# Beta\n\nuno\n")
    (spit (str (fs/path dir "docs" "gamma.md")) "# Gamma\n\ndos\n")
    (init-git! dir)
    (spit (str (fs/path dir "docs" "beta.md")) "# Beta\n\notro\n")
    (let [rep (doctor/check dir {:sdk test-sdk})
          anchor-docs (->> (get-in rep [:by-severity :repairable])
                           (filter #(str/starts-with? (:code %) "anchors/"))
                           (map :doc))]
      (is (seq anchor-docs))
      (is (every? #(= "docs/beta.md" %) anchor-docs)))))

(deftest doctor-isolates-broken-declarations-and-reports-link-errors
  (let [dir (make-healthy-project)]
    (spit (str (fs/path dir "docs" "broken.md")) "# Broken\n\nLink to [[does-not-exist]].\n")
    (spit (str (fs/path dir "kimun" "broken.clj")) "(ns s.broken\n(relation bad")
    (let [rep (doctor/check dir {:sdk test-sdk})
          only-err (doctor/check dir {:sdk test-sdk :only :error})
          err-cats (set (map :category (get-in rep [:by-severity :error])))
          cli-res (:envelope (command/run ["check"] {"USER" "tester"} dir test-sdk/base))]
      (is (= "error" (:verdict rep)))
      (is (false? (:ok? rep)))
      (is (contains? err-cats :declarations))
      (is (contains? err-cats :links))
      (is (every? #(= :error (:severity %)) (:findings only-err)))
      (is (false? (:ok cli-res)))
      (is (= 3 (:exit cli-res))))))

(deftest links-in-archive-and-runs-are-history-and-not-broken-links
  ;; 138 of the 145 link errors of this repo were `[[links]]` of archived material and of
  ;; session evidence (2026-12-13); neither is live documentation.
  (let [dir (make-healthy-project)]
    (fs/create-dirs (fs/path dir "docs" "archive"))
    (fs/create-dirs (fs/path dir "docs" "v2"))
    (fs/create-dirs (fs/path dir "runs" "subagents" "2026-01-01-x"))
    (spit (str (fs/path dir "docs" "archive" "old.md")) "# Old\n\nVer [[no-existe]].\n")
    (spit (str (fs/path dir "runs" "subagents" "2026-01-01-x" "REPORT.md")) "# R\n\nVer [[tampoco]].\n")
    (spit (str (fs/path dir "docs" "v2" "live.md")) "# Live\n\nVer [[falta]].\n")
    (let [rep (doctor/check dir {:sdk test-sdk})
          link-errs (filter #(= :links (:category %)) (get-in rep [:by-severity :error]))]
      (is (= [["docs/v2/live.md" "falta"]] (mapv (juxt :doc :target) link-errs))
          "only the live document's link is reported")
      (is (not-any? #(re-find #"archive|runs/" (str (:doc %))) link-errs)))))

(deftest an-anchor-to-a-paragraph-with-a-link-says-which-block-is-there
  ;; the paragraph carries a [[link]] (outside the SLDB-MD profile), so it reads as
  ;; :opaque: anchoring it as :paragraph is :unresolved, and the finding says the
  ;; block at that place is the :opaque one
  (let [dir (make-healthy-project)]
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.rules)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\" [\"Intro\"] {:type :paragraph :n 1}))\n")
    (let [rep (doctor/check dir {:sdk test-sdk})
          rows (filter #(= :anchors (:category %)) (get-in rep [:by-severity :error]))]
      (is (= ["anchors/unresolved"] (mapv :code rows)))
      (is (str/includes? (:detail (first rows)) "opaque")
          "the detail names the type of block at that section and number"))))

(deftest links-of-documents-the-project-excludes-are-not-broken-and-are-counted
  ;; a wiki keeps copies of external sources in Markdown; `:exclude` of
  ;; kimun.include.edn declares them, and their [[links]] are not the project's to judge
  (let [dir (make-healthy-project)]
    (fs/create-dirs (fs/path dir "docs" "externas"))
    (spit (str (fs/path dir "docs" "externas" "copia.md")) "# Copia\n\nVer [[one-page]].\n")
    (spit (str (fs/path dir "docs" "broken.md")) "# Broken\n\nVer [[falta]].\n")
    (spit (str (fs/path dir "kimun.include.edn"))
          (pr-str {:include/version 1 :models [] :documents [] :exclude ["docs/externas/**"]}))
    (let [rep (doctor/check dir {:sdk test-sdk})
          link-errs (filter #(= :links (:category %)) (get-in rep [:by-severity :error]))]
      (is (= [["docs/broken.md" "falta"]] (mapv (juxt :doc :target) link-errs))
          "the excluded copy is not a broken link; the live document still is")
      (is (= 1 (:links-excluded rep)) "the report says how many documents :exclude left out")
      (is (not-any? #(str/includes? (str (:doc %)) "externas") link-errs)))))

(deftest a-link-inside-code-is-not-a-broken-link
  (let [dir (make-healthy-project)]
    (spit (str (fs/path dir "docs" "code.md"))
          "# Code\n\nEl ejemplo `` `[[x]]` `` y una valla:\n\n```\n[[y]]\n```\n")
    (let [rep (doctor/check dir {:sdk test-sdk})]
      (is (= [] (filter #(= :links (:category %)) (get-in rep [:by-severity :error])))))))

(deftest markdown-span-anchor-exports-web-annotation-text-quote-selector
  (let [text "# Intro\n\nHello world from kimun.\n"
        src "(ns s.span)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\" [\"Intro\"] {:type :paragraph :n 1} [6 11]))\n"
        db (:db (session/snapshot (session/open {:sources [{:file "kimun/span.clj" :text src}]})))
        texts {"docs/a.md" text}
        rows (declared/states host/host (:propositions db)
                              {:read-now #(get texts %) :languages languages/default})
        res (turtle/resolved-anchors rows texts)
        span-ref (:ref (first rows))
        compiled (turtle/compile-db db {:format :trig :anchors res})]
    (is (= :span (:kind (first rows))))
    (is (= "world" (:text (first rows))))
    (is (= {span-ref {:exact "world"}} res))
    (is (str/includes? (:text compiled) "rdf:type oa:TextQuoteSelector"))
    (is (str/includes? (:text compiled) "oa:exact \"world\""))
    (is (not (str/includes? (:text compiled) "rdf:type oa:FragmentSelector"))
        "Markdown :span emits TextQuoteSelector without enclosing block line range")
    (is (empty? (filter #(= :anchor-selector (:what %)) (:lost compiled)))
        ":span anchor is no longer dropped into :lost")))

(deftest doctor-reports-shacl-violations-as-errors
  (let [dir (str (ktu/temp-dir "kimun-doctor-shacl-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs" "good.md")) "# Good\n\nDetailed description here.\n")
    (spit (str (fs/path dir "docs" "short.md")) "tiny")
    (spit (str (fs/path dir "kimun" "shapes.clj"))
          (str "(ns demo.shapes\n"
               "  (:require [vocab.sh :as sh]))\n"
               "(sh/NodeShape DirectDocShape\n"
               "  {sh/targetClass DirectDoc\n"
               "   sh/property [{sh/path kimun/text sh/minCount 1 sh/pattern \"^# \"}]})\n"
               "(type-of (at \"docs/good.md\") DirectDoc)\n"
               "(type-of (at \"docs/short.md\") DirectDoc)\n"))
    (init-git! dir)
    (let [rep (doctor/check dir {:sdk test-sdk})
          shacl (filterv #(= :shapes (:category %)) (:findings rep))]
      (is (= "error" (:verdict rep)))
      (is (= 1 (count shacl)))
      (is (= {:severity :error :code "shapes/Violation" :doc "at:docs/short.md"}
             (select-keys (first shacl) [:severity :code :doc]))))))

(deftest doctor-validates-shacl-over-the-standing-propositions
  ;; A state declared and then advanced (the new proposition :replaces the old one,
  ;; principle 7) has one standing value, so sh:maxCount 1 holds.
  (let [dir (str (ktu/temp-dir "kimun-doctor-standing-"))
        file (str (fs/path dir "kimun" "domain.clj"))
        base (str "(ns demo.domain\n"
                  "  (:require [vocab.sh :as sh]))\n"
                  "(relation estado \"State\" {:kind :object})\n"
                  "(sh/NodeShape OneState\n"
                  "  {sh/targetSubjectsOf estado\n"
                  "   sh/property [{sh/path estado sh/maxCount 1}]})\n"
                  "(estado op-ok por-implementar)\n")
        shapes #(filterv (fn [f] (= :shapes (:category f))) (:findings (doctor/check dir {:sdk test-sdk})))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit file base)
    (init-git! dir)
    (let [s (:session (project-session/open-project-session dir {:sdk test-sdk :memory true}))
          old (try (->> (:propositions (:db (session/snapshot s)))
                        (filter #(= {:term "por-implementar"} (:b %)))
                        first :id)
                   (finally (session/close! s)))]
      (is (string? old))
      (spit file (str base "(estado op-ok implementado)\n"))
      (is (= ["shapes/Violation"] (mapv :code (shapes))))
      (spit file (str base "^{:reason \"implement\" :replaces " (pr-str old) "}\n(estado op-ok implementado)\n"))
      (is (= [] (shapes))))))

(deftest doctor-does-not-report-an-anchor-that-was-re-anchored
  ;; A file moved with `git mv` and re-anchored with (reanchor! …): the old anchor stays
  ;; declared (principle 7) but another proposition :replaces it, so it is not a finding.
  (let [dir (str (ktu/temp-dir "kimun-doctor-moved-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.moved)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\"))\n")
    (spit (str (fs/path dir "docs" "a.md")) "# A\n\nok\n")
    (init-git! dir)
    (fs/create-dirs (fs/path dir "docs" "sub"))
    (git! dir "mv" "docs/a.md" "docs/sub/a.md")
    (let [missing (doctor/check dir {:sdk test-sdk})]
      (is (contains? (set (map :code (get-in missing [:by-severity :error]))) "anchors/file-missing")))
    (let [moved (:envelope (command/run ["eval" "(reanchor! {:node \"claim\" :at \"at:docs/sub/a.md\" :reason \"moved\"})"]
                                     {"USER" "tester"} dir test-sdk/base))
          rep (doctor/check dir {:sdk test-sdk})]
      (is (true? (:ok moved)) (pr-str moved))
      (is (empty? (filter #(= :anchors (:category %)) (get-in rep [:by-severity :error]))) (pr-str (:findings rep)))
      (is (true? (:ok? rep))))))

(deftest the-store-is-of-the-installation-not-of-the-base
  ;; `store/obsolete` and `store/not-written` are what `kimun doctor` says (installation_test)
  (let [dir (str (ktu/temp-dir "kimun-doctor-store-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "rules.clj")) "(ns s.store)\n(relation supports \"Supports\")\n")
    (fs/create-dirs (fs/path dir ".kimun" "datalevin"))
    (let [rep (doctor/check dir {:sdk test-sdk})]
      (is (empty? (filter #(= :store (:category %)) (:findings rep))) (pr-str (:findings rep)))
      (is (true? (:ok? rep))))))

(deftest every-finding-says-its-part-and-the-parts-are-counted
  (let [f (fn [category code] (doctor/part-of {:category category :code code}))]
    (is (= :structure (f :declarations "declare/error") (f :packages "pkg/invalid") (f :include "include/absent")
           (f :models "types/undeclared") (f :models "models/roundtrip") (f :generated "generated/stale")))
    (is (= :backing (f :anchors "anchors/moved") (f :links "links/unresolved")))
    (is (= :rules (f :shapes "shapes/Violation") (f :shapes "shapes/engine-error") (f :models "types/invalid"))))
  (let [dir (make-healthy-project)
        rep (doctor/check dir {:sdk test-sdk})]
    (is (true? (:project? rep)))
    (is (= [] (:unchecked rep)))
    (is (= [:structure :backing :rules] (map first doctor/parts)))
    (is (= #{:structure :backing :rules} (set (keys (:parts rep)))))
    (is (= (get-in rep [:summary :total]) (reduce + (map :total (vals (:parts rep))))))
    (is (every? #(= (doctor/part-of %) (:part %)) (:findings rep)))
    (is (= [:structure] (distinct (map :part (:findings rep)))) "only include/absent here")))

(deftest a-rule-engine-that-is-not-installed-is-not-a-finding-of-the-base
  (let [dir (str (ktu/temp-dir "kimun-doctor-noengine-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "shapes.clj"))
          (str "(ns demo.shapes\n"
               "  (:require [vocab.sh :as sh] [vocab.rdf :as rdf]))\n"
               "(relation title \"Title\")\n"
               "(sh/NodeShape NoteShape\n"
               "  {sh/targetClass Note\n"
               "   sh/property [{sh/path title sh/minCount 1}]})\n"
               "(rdf/type a Note)\n"))
    (init-git! dir)
    (let [env (assoc (into {} (System/getenv)) "KIMUN_SEMANTIC_PYTHON" "/no/such/python")
          ;; the engine of this process, started by another test, would answer
          _ (semantic/close (semantic/engine))
          rep (host/call-with env dir #(doctor/check dir {:sdk test-sdk}))
          cli (host/call-with env dir #(:envelope (command/run ["check"] env dir test-sdk/base)))]
      (is (empty? (filter #(= :shapes (:category %)) (:findings rep))) (pr-str (:findings rep)))
      (is (= [:rules] (map :part (:unchecked rep))))
      (is (str/includes? (:why (first (:unchecked rep))) "/no/such/python"))
      (is (= "kimun doctor" (:see (first (:unchecked rep)))))
      (is (true? (:ok? rep)) (pr-str (:findings rep)))
      (testing "the command exits with 7, not with the 3 of a rule that does not hold"
        (is (= "check/unavailable" (get-in cli [:error :type])))
        (is (= 7 (:exit cli)))))))

(deftest a-document-that-cannot-be-written-back-is-a-finding
  ;; `models check` (and `projection-report`) know when a document cannot be read and written
  ;; back under its model; the doctor only looked at `:findings`, so it said ok (2026-12-13).
  (let [check-models (deref (requiring-resolve 'kimun.doctor.base/check-models))
        report {:findings []
                :roundtrips [{:path "desk/tasks/task-x.md" :exact? false
                              :error "projection `TaskDoc` requires field `done_when` (desk/done-when)"}
                             {:path "desk/reviews/r.md" :exact? false
                              :losses ["yaml-or-section-normalization"]}
                             {:path "desk/reviews/ok.md" :exact? true :losses []}]}
        findings (check-models {} (fn [_] "") [] report)
        roundtrip (filter #(= "models/roundtrip" (:code %)) findings)]
    (is (= 1 (count roundtrip)) (pr-str findings))
    (is (= "desk/tasks/task-x.md" (:doc (first roundtrip))))
    (is (= :error (:severity (first roundtrip))))
    (is (re-find #"done_when" (:detail (first roundtrip))))
    (is (not-any? #(= "desk/reviews/r.md" (:doc %)) roundtrip)
        "a loss the model declares is not a finding")))

(deftest doctor-names-the-ignored-declarations-and-the-marks-no-longer-needed
  (let [dir (make-healthy-project)
        found (fn [] (->> (vals (:by-severity (doctor/check dir))) (apply concat)
                          (filter #(#{"include/ignored-declaration" "include/generated-unused"} (:code %)))
                          (map (juxt :severity :code :doc)) set))]
    (spit (str (fs/path dir ".gitignore")) "kimun/out/\n")
    (fs/create-dirs (fs/path dir "kimun/out"))
    (spit (str (fs/path dir "kimun/out/x.clj")) "(ns out.x)\n")
    (is (= #{[:repairable "include/ignored-declaration" "kimun/out/x.clj"]} (found)) "without kimun.include.edn")
    (spit (str (fs/path dir "kimun.include.edn"))
          (pr-str {:include/version 1 :models [] :documents [] :generated ["kimun/out/*.clj" "gone/*.edn"]}))
    (is (= #{[:expected "include/generated-unused" "gone/*.edn"]} (found)))))

(deftest lint-problems-joins-anchors-and-links
  (let [dir (str (ktu/temp-dir "kimun-doctor-lint-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.lint)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"gone.md\"))\n")
    (spit (str (fs/path dir "a.md")) "# A\n\nSee [[nowhere]].\n")
    (is (= [["anchors/missing" "error" "at:gone.md"] ["anchors/loose" "warning" "claim"] ["links/unresolved" "error" "a.md"]]
           (map (juxt :kind :severity (comp str :doc)) (doctor/lint-problems dir {:sdk (command/sdk-of (:sdk test-sdk/base))}))))
    (testing "declarations that do not read are a problem, not a failure"
      (spit (str (fs/path dir "kimun" "rules.clj")) "(ns s.lint)\n(supports claim\n")
      (let [[broken link] (doctor/lint-problems dir {:sdk (command/sdk-of (:sdk test-sdk/base))})]
        (is (= ["error" nil] ((juxt :severity :doc) broken)))
        (is (string? (:detail broken)))
        (is (= "links/unresolved" (:kind link)))))))

(deftest a-class-nobody-declared-is-one-warning-and-bind-type-to-one-is-an-error
  (let [dir (str (ktu/temp-dir "kimun-doctor-undeclared-"))
        base (str "(ns demo.classes)\n"
                  "(relation isa \"A is an instance of the class B.\")\n"
                  "(isa alpha Widget)\n"
                  "(isa beta Widget)\n")
        file (str (fs/path dir "kimun" "domain.clj"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit file base)
    (init-git! dir)
    (let [rep (doctor/check dir {:sdk test-sdk})
          [f & more] (filter #(= "types/undeclared" (:code %)) (:findings rep))
          full (doctor/check dir {:sdk test-sdk :full true})
          cli (:envelope (command/run ["check"] {"USER" "tester"} dir test-sdk/base))]
      (is (nil? more))
      (is (= {:severity :expected :count 2 :examples ["alpha" "beta"] :doc nil}
             (select-keys f [:severity :count :examples :doc])))
      (is (str/includes? (:detail f) "`Widget`"))
      (is (true? (:ok? rep)))
      (is (true? (:ok cli)) "warnings alone exit 0")
      (is (= ["alpha" "beta"] (map :doc (filter #(= "types/undeclared" (:code %)) (:findings full)))))
      (is (= (dissoc (:summary rep) :groups) (dissoc (:summary full) :groups))
          "the summary counts cases either way")
      (is (= 1 (- (get-in rep [:summary :expected]) (get-in rep [:summary :groups :expected])))))
    (spit file (str base "(type-of gamma Gadget)\n"))
    (let [rep (doctor/check dir {:sdk test-sdk})]
      (is (= ["types/invalid"] (map :code (get-in rep [:by-severity :error]))))
      (is (false? (:ok? rep))))))

(deftest shape-violations-of-one-cause-are-one-finding
  (let [dir (str (ktu/temp-dir "kimun-doctor-grouped-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "shapes.clj"))
          (str "(ns demo.shapes\n"
               "  (:require [vocab.sh :as sh] [vocab.rdf :as rdf]))\n"
               "(relation title \"Title\")\n"
               "(sh/NodeShape NoteShape\n"
               "  {sh/targetClass Note\n"
               "   sh/property [{sh/path title sh/minCount 1}]})\n"
               (str/join (for [n ["a" "b" "c" "d"]] (str "(rdf/type " n " Note)\n")))))
    (init-git! dir)
    (let [shapes #(filter (fn [f] (= :shapes (:category f))) (:findings %))
          rep (doctor/check dir {:sdk test-sdk})
          [f & more] (shapes rep)]
      (is (nil? more))
      (is (= {:code "shapes/Violation" :count 4 :doc nil} (select-keys f [:code :count :doc])))
      (is (= 3 (count (:examples f))))
      (is (= (str "class Note, field demo.shapes/title: expected sh:minCount 1 (shape NoteShape): 4 cases, e.g. "
                  (first (:examples f)))
             (:detail f)))
      (is (= 4 (get-in rep [:summary :error])))
      (is (= 1 (get-in rep [:summary :groups :error])))
      (is (= 4 (count (shapes (doctor/check dir {:sdk test-sdk :full true}))))))))
