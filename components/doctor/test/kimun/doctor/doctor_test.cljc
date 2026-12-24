(ns kimun.doctor.doctor-test
  "Tests for Point 6 and follow-up fixes #6-#7:
   - unified `kimun.doctor/diagnose` classifying `:expected | :repairable | :error`
   - CLI `kimun doctor [--strict] [--only ...]` and HTTP `GET /doctor`
   - HTTP `GET /lint` merging `links-lint` unresolved `[[links]]`
   - Markdown `:span` Web Annotation `oa:TextQuoteSelector` via `markdown/span-anchor`"
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as declared]
            [kimun.cli.main :as main]
            [kimun.doctor.doctor :as doctor]
            [kimun.host.interface :as host]
            [kimun.http.support :refer [req with-server]]
            [kimun.languages.interface.languages :as languages]
            [kimun.project-session.interface :as project-session]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.sdk.interface :as sdk-compose]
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
        rep (doctor/diagnose dir {:sdk test-sdk})
        cli-res (:envelope (main/run ["doctor"] {"USER" "tester"} dir))]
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
    (let [rep (doctor/diagnose dir {:sdk test-sdk})
          rep-codes (set (map :code (get-in rep [:by-severity :repairable])))
          cli-default (:envelope (main/run ["doctor"] {"USER" "tester"} dir))
          cli-strict (:envelope (main/run ["doctor" "--strict"] {"USER" "tester"} dir))]
      (is (= "repairable" (:verdict rep)))
      (is (true? (:ok? rep)))
      (is (contains? rep-codes "anchors/loose"))
      (is (contains? rep-codes "generated/missing"))
      (is (every? :repair (get-in rep [:by-severity :repairable])))
      (is (true? (:ok cli-default)))
      (is (false? (:ok cli-strict)))
      (is (= 3 (:exit cli-strict))))))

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
    (let [rep (doctor/diagnose dir {:sdk test-sdk})
          anchor-docs (->> (get-in rep [:by-severity :repairable])
                           (filter #(str/starts-with? (:code %) "anchors/"))
                           (map :doc))]
      (is (seq anchor-docs))
      (is (every? #(= "docs/beta.md" %) anchor-docs)))))

(deftest doctor-isolates-broken-declarations-and-reports-link-errors
  (let [dir (make-healthy-project)]
    (spit (str (fs/path dir "docs" "broken.md")) "# Broken\n\nLink to [[does-not-exist]].\n")
    (spit (str (fs/path dir "kimun" "broken.clj")) "(ns s.broken\n(relation bad")
    (let [rep (doctor/diagnose dir {:sdk test-sdk})
          only-err (doctor/diagnose dir {:sdk test-sdk :only :error})
          err-cats (set (map :category (get-in rep [:by-severity :error])))
          cli-res (:envelope (main/run ["doctor"] {"USER" "tester"} dir))]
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
    (let [rep (doctor/diagnose dir {:sdk test-sdk})
          link-errs (filter #(= :links (:category %)) (get-in rep [:by-severity :error]))]
      (is (= [["docs/v2/live.md" "falta"]] (mapv (juxt :doc :target) link-errs))
          "only the live document's link is reported")
      (is (not-any? #(re-find #"archive|runs/" (str (:doc %))) link-errs)))))

(deftest a-link-inside-code-is-not-a-broken-link
  (let [dir (make-healthy-project)]
    (spit (str (fs/path dir "docs" "code.md"))
          "# Code\n\nEl ejemplo `` `[[x]]` `` y una valla:\n\n```\n[[y]]\n```\n")
    (let [rep (doctor/diagnose dir {:sdk test-sdk})]
      (is (= [] (filter #(= :links (:category %)) (get-in rep [:by-severity :error])))))))

(deftest http-lint-includes-broken-links-and-doctor-route-responds
  (with-server
    (fn [proj]
      (fs/create-dirs (fs/path proj "kimun"))
      (fs/create-dirs (fs/path proj "docs"))
      (spit (str (fs/path proj "kimun" "rules.clj"))
            "(ns s.web)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\" [\"Title\"] {:type :paragraph :n 1}))\n")
      (spit (str (fs/path proj "docs" "a.md")) "# Title\n\nSee [[missing-target]].\n"))
    (fn [base _proj]
      (let [lint-res (req :get (str base "/lint"))
            problems (get-in lint-res [:json :data :problems])
            doc-res (req :get (str base "/doctor"))]
        (is (= 200 (:status lint-res)))
        (is (some #(and (= "links/unresolved" (:kind %))
                        (= "missing-target" (:target %)))
                  problems)
            "GET /lint surfaces unresolved Markdown [[links]]")
        (is (= 422 (:status doc-res)))
        (is (= "error" (get-in doc-res [:json :error :data :verdict])))))))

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
    (let [rep (doctor/diagnose dir {:sdk test-sdk})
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
        shapes #(filterv (fn [f] (= :shapes (:category f))) (:findings (doctor/diagnose dir {:sdk test-sdk})))]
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
    (let [missing (doctor/diagnose dir {:sdk test-sdk})]
      (is (contains? (set (map :code (get-in missing [:by-severity :error]))) "anchors/file-missing")))
    (let [moved (:envelope (main/run ["eval" "(reanchor! {:node \"claim\" :at \"at:docs/sub/a.md\" :reason \"moved\"})"]
                                     {"USER" "tester"} dir))
          rep (doctor/diagnose dir {:sdk test-sdk})]
      (is (true? (:ok moved)) (pr-str moved))
      (is (empty? (filter #(= :anchors (:category %)) (get-in rep [:by-severity :error]))) (pr-str (:findings rep)))
      (is (true? (:ok? rep))))))

(deftest doctor-compact-rebuilds-datalevin-store-v3
  (let [dir (str (ktu/temp-dir "kimun-doctor-compact-"))]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "rules.clj"))
          "(ns s.compact)\n(relation supports \"Supports\" {:kind :object})\n(supports claim (at \"docs/a.md\"))\n")
    (spit (str (fs/path dir "docs" "a.md")) "# A\n\nok\n")
    (init-git! dir)
    ;; Seed .kimun/datalevin store via eval --datalevin
    (let [ev (:envelope (main/run ["eval" "--datalevin" "(summary)"] {"USER" "tester"} dir))]
      (is (true? (:ok ev)) (pr-str ev)))
    (let [cli-res (:envelope (main/run ["doctor" "--compact"] {"USER" "tester"} dir))
          rep (:data cli-res)]
      (is (true? (:ok cli-res)) (pr-str cli-res))
      (is (= "ok" (:verdict rep)))
      (is (true? (get-in rep [:compact :compacted?])))
      (is (pos? (get-in rep [:compact :bytes-before])))
      (is (pos? (get-in rep [:compact :bytes-after])))
      (testing "`:reclaimed` is the difference and may be negative on a small store"
        (is (= (- (get-in rep [:compact :bytes-before])
                  (get-in rep [:compact :bytes-after]))
               (get-in rep [:compact :reclaimed]))
            (pr-str (:compact rep)))
        (is (integer? (get-in rep [:compact :reclaimed])))))))

(deftest a-document-that-cannot-be-written-back-is-a-finding
  ;; `models check` (and `projection-report`) know when a document cannot be read and written
  ;; back under its model; the doctor only looked at `:findings`, so it said ok (2026-12-13).
  (let [check-models (deref (requiring-resolve 'kimun.doctor.doctor/check-models))
        report {:findings []
                :roundtrips [{:path "desk/tasks/task-x.md" :exact? false
                              :error "projection `TaskDoc` requires field `done_when` (desk/done-when)"}
                             {:path "desk/reviews/r.md" :exact? false
                              :losses ["yaml-or-section-normalization"]}
                             {:path "desk/reviews/ok.md" :exact? true :losses []}]}
        findings (check-models {} (fn [_] "") report)
        roundtrip (filter #(= "models/roundtrip" (:code %)) findings)]
    (is (= 1 (count roundtrip)) (pr-str findings))
    (is (= "desk/tasks/task-x.md" (:doc (first roundtrip))))
    (is (= :error (:severity (first roundtrip))))
    (is (re-find #"done_when" (:detail (first roundtrip))))
    (is (not-any? #(= "desk/reviews/r.md" (:doc %)) roundtrip)
        "a loss the model declares is not a finding")))

(deftest doctor-names-the-ignored-declarations-and-the-marks-no-longer-needed
  (let [dir (make-healthy-project)
        found (fn [] (->> (vals (:by-severity (doctor/diagnose dir))) (apply concat)
                          (filter #(#{"include/ignored-declaration" "include/generated-unused"} (:code %)))
                          (map (juxt :severity :code :doc)) set))]
    (spit (str (fs/path dir ".gitignore")) "kimun/out/\n")
    (fs/create-dirs (fs/path dir "kimun/out"))
    (spit (str (fs/path dir "kimun/out/x.clj")) "(ns out.x)\n")
    (is (= #{[:repairable "include/ignored-declaration" "kimun/out/x.clj"]} (found)) "without kimun.include.edn")
    (spit (str (fs/path dir "kimun.include.edn"))
          (pr-str {:include/version 1 :models [] :documents [] :generated ["kimun/out/*.clj" "gone/*.edn"]}))
    (is (= #{[:expected "include/generated-unused" "gone/*.edn"]} (found)))))
