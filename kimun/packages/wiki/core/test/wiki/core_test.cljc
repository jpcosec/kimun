(ns wiki.core-test
  "`wiki/core`: the package keeps its contract, a corpus that says everything breaks no shape, breaking it
   breaks exactly the shape that was broken, and its views answer what is owed, also from `eval`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.package-contract.interface :as contracts]
            [kimun.semantic-engine.interface.semantic-engine :as engine]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.test-util.interface :as ktu]
            [kimun.vocabulary.interface.vocabulary :as vocabulary]))

(def root "kimun/packages/wiki/core")
(def file (str root "/src/wiki/core.clj"))

(deftest ring-1-contract-test
  (let [manifest (edn/read-string (slurp (str (fs/path root "pkg.edn"))))
        res (contracts/verify-ring1-package {:manifest manifest :sources [{:file file :text (slurp file)}]})]
    (is (true? (:ok res)) (pr-str (:findings res)))))

;; an invented bakery: nothing of any real wiki
(def corpus
  "(ns b
  (:require [vocab.rdf :as rdf] [vocab.rdfs :as rdfs] [vocab.skos :as skos] [vocab.dcterms :as dcterms]
            [vocab.prov :as prov] [wiki.core :as wiki]))

(relation needs \"A needs B.\" {:kind :object})
(rdf/type b/Dough rdfs/Class)
(rdf/type b/Leaven rdfs/Class)
(rdfs/domain needs b/Dough)
(rdfs/range needs b/Leaven)
(relation likes \"A goes with B.\" {:kind :object})

(rdf/type b/baking wiki/Context)

(rdf/type b/sourdough wiki/Concept)
(rdf/type b/sourdough b/Dough)
(skos/prefLabel b/sourdough \"sourdough\")
(skos/altLabel b/sourdough \"levain bread\")
(skos/inScheme b/sourdough b/baking)
(skos/definition b/sourdough \"a bread raised by a starter\")
(wiki/definedIn b/sourdough (at \"bread.md\" [\"Sourdough\"]))

(rdf/type b/starter wiki/Concept)
(rdf/type b/starter b/Leaven)
(skos/prefLabel b/starter \"starter\")
(skos/inScheme b/starter b/baking)
(skos/definition b/starter \"flour and water kept alive\")
(wiki/definedIn b/starter (at \"bread.md\" [\"Starter\"]))

(rdf/type b/c1 wiki/Claim)
(rdf/subject b/c1 b/sourdough)
(rdf/predicate b/c1 needs)
(rdf/object b/c1 b/starter)
(wiki/context b/c1 b/baking)
(wiki/statedIn b/c1 (at \"bread.md\" [\"Sourdough\"]))

(rdf/type b/e1 wiki/Evidence)
(wiki/about b/e1 b/c1)
(dcterms/description b/e1 \"no rise without it\")
(prov/wasAttributedTo b/e1 b/nora)
(dcterms/source b/e1 (at \"bread.md\" [\"Starter\"]))
(prov/value b/e1 \"supports\")

(rdf/type b/d1 wiki/Decision)
(dcterms/title b/d1 \"Feed the starter daily\")
(wiki/status b/d1 wiki/current)
(wiki/context b/d1 b/baking)
(wiki/uses b/d1 b/starter)
(prov/wasAttributedTo b/d1 b/nora)
(dcterms/date b/d1 \"2026-01-05\")
(dcterms/source b/d1 \"kitchen meeting\")

(rdf/type b/d0 wiki/Decision)
(dcterms/title b/d0 \"Feed the starter weekly\")
(wiki/status b/d0 wiki/replaced)
(wiki/context b/d0 b/baking)
(prov/wasAttributedTo b/d0 b/nora)
(dcterms/date b/d0 \"2025-11-02\")
(wiki/notApplicable b/d0 dcterms/source)
(dcterms/isReplacedBy b/d0 b/d1)
(rdfs/comment b/d0 \"it starved\")

(rdf/type b/r1 wiki/Rule)
(dcterms/title b/r1 \"Weigh, do not measure by volume\")
(wiki/status b/r1 wiki/current)
(wiki/context b/r1 b/baking)
(wiki/enforcedBy b/r1 wiki/test)
(wiki/verifiedBy b/r1 (at \"scale_test.py\" {:symbol \"test_weights\"}))

(rdf/type b/q1 wiki/Question)
(dcterms/title b/q1 \"Daily feeding?\")
(wiki/status b/q1 wiki/closed)
(wiki/context b/q1 b/baking)
(wiki/decider b/q1 b/nora)
(wiki/closedBy b/q1 b/d1)

(rdf/type b/g1 wiki/Guide)
(dcterms/title b/g1 \"First loaf\")
(wiki/status b/g1 wiki/proposed)
(wiki/context b/g1 b/baking)
(wiki/uses b/g1 b/sourdough)
")

(defn- without
  "The corpus without `form`, which it has."
  [text form]
  (assert (str/includes? text form) form)
  (str/replace text form ""))

(defn- changed [text form other]
  (assert (str/includes? text form) form)
  (str/replace text form other))

(defn- plus [text & forms]
  (str/join "\n" (cons text forms)))

(defn- violations
  "The codes (W1, W2…) of everything SHACL says of `text`."
  [text]
  (let [s (session/open {:host host/host :sources [{:file file :text (slurp file)} {:file "b/bakery.clj" :text text}]})
        res (shacl/validate-shapes host/host (:db (session/snapshot s)) (engine/engine) {:grammar-db (vocabulary/grammar-db)})]
    (into (sorted-set) (map #(or (re-find #"^W\d+" (str (:message %))) (pr-str %))) (:results res))))

(def other-context
  "A concept of another context, complete."
  "(rdf/type b/brewing wiki/Context)
(rdf/type b/yeast wiki/Concept)
(rdf/type b/yeast b/Leaven)
(skos/prefLabel b/yeast \"yeast\")
(skos/inScheme b/yeast b/brewing)
(skos/definition b/yeast \"the fungus of beer\")
(wiki/definedIn b/yeast (at \"beer.md\"))")

(defn- claim
  "A further claim, well formed but for what its parts say."
  [subject relation object]
  (str "(rdf/type b/c2 wiki/Claim)(rdf/subject b/c2 " subject ")(rdf/predicate b/c2 " relation ")(rdf/object b/c2 " object ")"
       "(wiki/context b/c2 b/baking)(wiki/statedIn b/c2 (at \"bread.md\"))"))

(deftest the-corpus-breaks-no-shape
  (is (= #{} (violations corpus))))

(deftest each-broken-thing-breaks-exactly-its-shape
  (doseq [[code what text]
          [["W1" "a concept without definition" (without corpus "(skos/definition b/starter \"flour and water kept alive\")")]
           ["W1" "a concept with two homes" (plus corpus "(wiki/definedIn b/starter (at \"other.md\"))")]
           ["W2" "a prefLabel that is another's altLabel"
            (changed corpus "(skos/altLabel b/sourdough \"levain bread\")" "(skos/altLabel b/sourdough \"starter\")")]
           ["W3" "a page without title" (without corpus "(dcterms/title b/g1 \"First loaf\")")]
           ["W3" "a page in a status of questions" (changed corpus "(wiki/status b/g1 wiki/proposed)" "(wiki/status b/g1 wiki/open)")]
           ["W4" "a claim stated nowhere" (without corpus "(wiki/statedIn b/c1 (at \"bread.md\" [\"Sourdough\"]))")]
           ["W5" "a subject outside the domain" (plus corpus (claim "b/starter" "needs" "b/starter"))]
           ["W5" "an object outside the range" (plus corpus (claim "b/sourdough" "needs" "b/sourdough"))]
           ["W5" "a concept of another context" (plus corpus other-context (claim "b/sourdough" "needs" "b/yeast"))]
           ["W6" "evidence without source" (without corpus "(dcterms/source b/e1 (at \"bread.md\" [\"Starter\"]))")]
           ["W6" "evidence that neither supports nor refutes" (changed corpus "\"supports\"" "\"maybe\"")]
           ["W7" "a decision without date" (without corpus "(dcterms/date b/d1 \"2026-01-05\")")]
           ["W8" "a rule that says nothing enforces it" (without corpus "(wiki/enforcedBy b/r1 wiki/test)")]
           ["W8" "a rule enforced by an unnamed test" (without corpus "(wiki/verifiedBy b/r1 (at \"scale_test.py\" {:symbol \"test_weights\"}))")]
           ["W9" "a question nobody decides" (without corpus "(wiki/decider b/q1 b/nora)")]
           ["W9" "a question closed by no decision" (without corpus "(wiki/closedBy b/q1 b/d1)")]
           ["W10" "a replaced page that does not say why" (without corpus "(rdfs/comment b/d0 \"it starved\")")]
           ["W11" "a field filled and marked notApplicable" (plus corpus "(wiki/notApplicable b/g1 wiki/uses)")]
           ["W12" "a claim with two scopes" (plus corpus "(wiki/scope b/c1 wiki/actual)(wiki/scope b/c1 wiki/prototype)")]
           ["W12" "a claim with two limits" (plus corpus "(wiki/limitedTo b/c1 \"a\")(wiki/limitedTo b/c1 \"b\")")]]]
    (testing (str code ": " what)
      (is (= #{code} (violations text))))))

(deftest a-relation-without-domain-or-range-takes-anything
  (is (= #{} (violations (plus corpus (claim "b/starter" "likes" "b/sourdough"))))))

(defn- project
  "A project that pins the package and says `text`, its files committed."
  [text]
  (let [dir (str (ktu/temp-dir "kimun-wiki-"))
        put (fn [rel content]
              (let [f (fs/path dir rel)]
                (fs/create-dirs (fs/parent f))
                (spit (str f) content)))]
    (put "kimun.lock.edn" (pr-str [{:id 'wiki/core :path (str (fs/absolutize root))}]))
    (put "kimun/bakery.clj" text)
    (put "bread.md" "# Sourdough\n\nRaised by a starter.\n\n# Starter\n\nFlour and water.\n")
    (put "scale_test.py" "def test_weights():\n    assert 500 + 350 == 850\n")
    (doseq [args [["init" "-q"] ["add" "-A"] ["-c" "user.name=t" "-c" "user.email=t@t" "commit" "-qm" "bakery"]]]
      (apply process/shell {:dir dir :out :string :err :string} "git" args))
    dir))

(defn- ask
  "The value of `expr` evaluated read-only in the project at `dir`."
  [dir expr]
  (let [res (:envelope (main/run ["eval" "--read-only" "--memory" "--" expr] {"USER" "tester"} dir))]
    (is (true? (:ok res)) (pr-str res))
    (get-in res [:data :value])))

(defn- rows [dir view]
  (set (ask dir (str "(:rows (view-data \"" view "\"))"))))

(def stale-anchors
  "[thing anchor status] of what stands on an anchor that moved: the view names the things, kimun's
   certainty judges their anchors."
  "(vec (for [x (distinct (map first (:rows (view-data \"wiki-anchors\"))))
             s (:supports (certainty x))
             :when (not= :resolved (:status s))]
         [x (:ref s) (:status s)]))")

(deftest the-views-answer-on-a-corpus-that-owes-nothing
  (let [dir (project corpus)]
    (is (= #{} (rows dir "wiki-missing")))
    (is (= #{} (rows dir "wiki-unsupported")))
    (is (= #{} (rows dir "wiki-conflicts")))
    (is (= #{["term:b/sourdough" "term:b/c1"] ["term:b/sourdough" "term:b/g1"]
             ["term:b/starter" "term:b/c1"] ["term:b/starter" "term:b/d1"]}
           (rows dir "wiki-uses-of")))
    (testing "nothing is stale until a file moves under its anchor"
      (is (= [] (ask dir stale-anchors)))
      (spit (str (fs/path dir "bread.md")) "# Sourdough\n\nRaised by a starter.\n\n# Starter\n\nFlour, water and time.\n")
      (is (= #{["term:b/starter" "at:bread.md#[[\"Starter\"]]" :changed]
               ["term:b/e1" "at:bread.md#[[\"Starter\"]]" :changed]}
             (set (ask dir stale-anchors)))))))

(deftest the-views-answer-what-is-owed
  (let [dir (project (-> corpus
                         (without "(skos/definition b/starter \"flour and water kept alive\")")
                         (without "(dcterms/date b/d1 \"2026-01-05\")")
                         (plus "(rdf/type b/q2 wiki/Question)(dcterms/title b/q2 \"Rye?\")(wiki/status b/q2 wiki/closed)"
                               "(wiki/context b/q2 b/baking)(wiki/notApplicable b/q2 wiki/decider)"
                               "(rdf/type b/e2 wiki/Evidence)(wiki/about b/e2 b/c1)(prov/value b/e2 \"refutes\")")))]
    (is (= #{["term:b/starter" "vocab.skos/definition"]
             ["term:b/d1" "vocab.dcterms/date"]
             ["term:b/q2" "wiki.core/closedBy"]
             ["term:b/e2" "vocab.dcterms/description"]
             ["term:b/e2" "vocab.prov/wasAttributedTo"]
             ["term:b/e2" "vocab.dcterms/source"]}
           (rows dir "wiki-missing")))
    (is (= #{["term:b/c1"]} (rows dir "wiki-conflicts")))
    (is (= #{} (rows dir "wiki-unsupported"))))
  (testing "invalidated evidence stops supporting, and stops conflicting"
    (let [dir (project (plus corpus "(prov/wasInvalidatedBy b/e1 b/nora)"))]
      (is (= #{["term:b/c1"]} (rows dir "wiki-unsupported")))
      (is (= #{} (rows dir "wiki-conflicts"))))))

(defn- clash-claim
  "A claim of b/sourdough over `rel` to `obj`, with optional :scope, :denied (true or false) and :limitedTo."
  [id rel obj {:keys [scope denied limitedTo]}]
  (str "(rdf/type " id " wiki/Claim)(rdf/subject " id " b/sourdough)(rdf/predicate " id " " rel ")"
       "(rdf/object " id " " obj ")(wiki/context " id " b/baking)(wiki/statedIn " id " (at \"bread.md\" [\"Sourdough\"]))"
       (when scope (str "(wiki/scope " id " " scope ")"))
       (when (some? denied) (str "(wiki/denied " id " " denied ")"))
       (when limitedTo (str "(wiki/limitedTo " id " \"" limitedTo "\")"))))

(deftest wiki-clashes-answers-only-the-pairs-that-clash
  (let [corpus (changed corpus "[vocab.prov :as prov] [wiki.core :as wiki]"
                        "[vocab.prov :as prov] [vocab.owl :as owl] [wiki.core :as wiki]")
        dir (project (plus corpus
                           "(relation bakes \"A bakes B.\" {:kind :object})(rdf/type bakes owl/FunctionalProperty)"
                           "(rdf/type b/rye wiki/Concept)(rdf/type b/rye b/Leaven)(skos/prefLabel b/rye \"rye\")"
                           "(skos/inScheme b/rye b/baking)(skos/definition b/rye \"the grain\")(wiki/definedIn b/rye (at \"bread.md\" [\"Rye\"]))"
                           ;; same scope, functional relation, distinct objects: clash (b/cb stated twice: one row per combination)
                           (clash-claim "b/ca" "bakes" "b/starter" {:scope "wiki/actual"})
                           (str (clash-claim "b/cb" "bakes" "b/rye" {:scope "wiki/actual"})
                                "(wiki/statedIn b/cb (at \"bread.md\" [\"Starter\"]))")
                           ;; another scope: no clash
                           (clash-claim "b/cc" "bakes" "b/rye" {:scope "wiki/prototype"})
                           ;; one without scope against scoped ones: no clash
                           (clash-claim "b/cd" "bakes" "b/rye" {})
                           ;; both without scope, functional, distinct objects: clash
                           (clash-claim "b/cj" "bakes" "b/starter" {})
                           ;; same object, exactly one denied, relation not functional: clash
                           (clash-claim "b/ce" "likes" "b/starter" {})
                           (clash-claim "b/cf" "likes" "b/starter" {:denied true})
                           ;; both denied: no clash (each denied clashes with the affirmed b/ce)
                           (clash-claim "b/cg" "likes" "b/starter" {:denied true})
                           ;; relation not functional, distinct objects: no clash
                           (clash-claim "b/ch" "likes" "b/rye" {})
                           ;; limited against general: no clash
                           (clash-claim "b/ci" "likes" "b/starter" {:limitedTo "only electric ovens"})))]
    (is (= #{["term:b/ca" "anchor:bread.md:[[\"Sourdough\"]]" "term:b/cb" "anchor:bread.md:[[\"Sourdough\"]]"]
             ["term:b/ca" "anchor:bread.md:[[\"Sourdough\"]]" "term:b/cb" "anchor:bread.md:[[\"Starter\"]]"]
             ["term:b/cd" "anchor:bread.md:[[\"Sourdough\"]]" "term:b/cj" "anchor:bread.md:[[\"Sourdough\"]]"]
             ["term:b/ce" "anchor:bread.md:[[\"Sourdough\"]]" "term:b/cf" "anchor:bread.md:[[\"Sourdough\"]]"]
             ["term:b/ce" "anchor:bread.md:[[\"Sourdough\"]]" "term:b/cg" "anchor:bread.md:[[\"Sourdough\"]]"]}
           (rows dir "wiki-clashes")))))

(deftest wiki-scope-mixes-answers-only-the-pairs-that-differ-in-scope
  (let [corpus (changed corpus "[vocab.prov :as prov] [wiki.core :as wiki]"
                        "[vocab.prov :as prov] [vocab.owl :as owl] [wiki.core :as wiki]")
        dir (project (plus corpus
                           "(relation bakes \"A bakes B.\" {:kind :object})(rdf/type bakes owl/FunctionalProperty)"
                           "(rdf/type b/rye wiki/Concept)(rdf/type b/rye b/Leaven)(skos/prefLabel b/rye \"rye\")"
                           "(skos/inScheme b/rye b/baking)(skos/definition b/rye \"the grain\")(wiki/definedIn b/rye (at \"bread.md\" [\"Rye\"]))"
                           ;; functional relation, distinct objects, different scopes: mix, not clash
                           (clash-claim "b/ma" "bakes" "b/starter" {:scope "wiki/actual"})
                           (clash-claim "b/mb" "bakes" "b/rye" {:scope "wiki/prototype"})
                           ;; one without scope against a scoped one: mix, the missing scope reads "unstated"
                           (clash-claim "b/mc" "bakes" "b/rye" {})
                           ;; same scope, functional, distinct objects: clash, no mix
                           (clash-claim "b/md" "bakes" "b/rye" {:scope "wiki/actual"})
                           ;; affirmed against denied, same object, different scopes: mix
                           (clash-claim "b/me" "likes" "b/starter" {:scope "wiki/actual"})
                           (clash-claim "b/mf" "likes" "b/starter" {:scope "wiki/prototype" :denied true})
                           ;; denied false does not count as denied: no clash against the affirmed same-scope,
                           ;; but it clashes against a real denied (exactly one denied)
                           (clash-claim "b/mg" "likes" "b/rye" {:scope "wiki/actual" :denied false})
                           (clash-claim "b/mh" "likes" "b/rye" {:scope "wiki/actual"})
                           (clash-claim "b/mi" "likes" "b/rye" {:scope "wiki/actual" :denied true})))
        anchor "anchor:bread.md:[[\"Sourdough\"]]"]
    (is (= #{["term:b/ma" "term:wiki.core/actual" anchor "term:b/mb" "term:wiki.core/prototype" anchor]
             ["term:b/ma" "term:wiki.core/actual" anchor "term:b/mc" "unstated" anchor]
             ["term:b/me" "term:wiki.core/actual" anchor "term:b/mf" "term:wiki.core/prototype" anchor]}
           (rows dir "wiki-scope-mixes")))
    (is (= #{["term:b/ma" anchor "term:b/md" anchor]
             ["term:b/mg" anchor "term:b/mi" anchor]
             ["term:b/mh" anchor "term:b/mi" anchor]}
           (rows dir "wiki-clashes")))
    (testing "no pair is in both views"
      (is (empty? (set/intersection (set (map (juxt first #(nth % 3)) (rows dir "wiki-clashes")))
                                    (set (map (juxt first #(nth % 3)) (rows dir "wiki-scope-mixes")))))))))

(deftest a-claim-corrected-with-replaces-no-longer-clashes-and-coming-back-does
  (let [corpus (changed corpus "[vocab.prov :as prov] [wiki.core :as wiki]"
                        "[vocab.prov :as prov] [vocab.owl :as owl] [wiki.core :as wiki]")
        object-id (fn [claim obj] (canon/digest host/host {:r "vocab.rdf/object"
                                                           :a {:term (str claim)} :b {:term (str obj)} :context "b"}))
        base (plus corpus
                   "(relation bakes \"A bakes B.\" {:kind :object})(rdf/type bakes owl/FunctionalProperty)"
                   "(rdf/type b/rye wiki/Concept)(rdf/type b/rye b/Leaven)(skos/prefLabel b/rye \"rye\")"
                   "(skos/inScheme b/rye b/baking)(skos/definition b/rye \"the grain\")(wiki/definedIn b/rye (at \"bread.md\" [\"Rye\"]))"
                   (clash-claim "b/ca" "bakes" "b/starter" {:scope "wiki/actual"})
                   (clash-claim "b/cb" "bakes" "b/rye" {:scope "wiki/actual"}))
        anchor "anchor:bread.md:[[\"Sourdough\"]]"
        pair ["term:b/ca" anchor "term:b/cb" anchor]
        correct (str "^{:replaces \"" (object-id "b/cb" "b/rye") "\"} (rdf/object b/cb b/starter)")]
    (testing "different objects of a functional relation in the same scope: they clash"
      (is (= #{pair} (rows (project base) "wiki-clashes"))))
    (testing "correcting the object of b/cb with :replaces: no clash, and the view says what was left out and why"
      (let [dir (project (plus base correct))
            left (ask dir "(:not-in-force (view-data \"wiki-clashes\"))")]
        (is (= #{} (rows dir "wiki-clashes")))
        (is (= #{} (rows dir "wiki-scope-mixes")))
        (is (= 1 (:count left)))
        (is (= (object-id "b/cb" "b/rye") (get-in left [:statements 0 :id])))
        (is (= :replaced (keyword (get-in left [:statements 0 :why :reason]))))
        (is (= (object-id "b/cb" "b/starter") (get-in left [:statements 0 :why :replaced-by])))))
    (testing "back to the previous object with another :replaces: the clash is back"
      (let [dir (project (plus base correct
                               (str "^{:replaces \"" (object-id "b/cb" "b/starter") "\"} (rdf/object b/cb b/rye)")))]
        (is (= #{pair} (rows dir "wiki-clashes")))))))
