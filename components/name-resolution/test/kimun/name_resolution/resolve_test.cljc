(ns kimun.name-resolution.resolve-test
  "Unit and integration tests for scoped 4-step lexical namespace resolution
   across `kimun.name-resolution.resolve`, `kimun.declaration.core`, and
   `kimun.lib.session.session`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.declaration.interface :as declare]
            [kimun.name-resolution.resolve :as resolve]
            [kimun.session.interface.session :as session]))

(defn- ex-type-and-data [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e
         (assoc (ex-data e) :message (ex-message e)))))

(deftest pure-resolve-name-four-steps
  (let [scope (resolve/build-scope
               {:context 'my.app
                :local #{"own"}
                :refer {"refRel" "other.ctx"}
                :aliases {"dc" "vocab.dcterms"}
                :vocab 'vocab.schema
                :required {"vocab.dcterms" #{"title" "creator" "Agent"}
                           "vocab.schema" #{"title" "Person" "headline"}
                           "vocab.foaf" #{"knows"}
                           "desk.a" #{"task"}
                           "desk.b" #{"note"}
                           "other.ctx" #{"refRel"}}
                :pkg-prefixes {"vocab.dcterms" "dcterms"
                               "vocab.schema" "schema"
                               "vocab.foaf" "foaf"
                               "desk.a" "desk"
                               "desk.b" "desk"}
                :active-canon #{"creator" "license" "Person"}})]
    (testing "Step 1: explicit ctx, alias, unambiguous default-prefix, and ambiguous prefix"
      (is (= "my.app/own" (resolve/resolve-name scope 'my.app/own)))
      (is (= "vocab.dcterms/title" (resolve/resolve-name scope 'dc/title)))
      (is (= "vocab.foaf/knows" (resolve/resolve-name scope 'vocab.foaf/knows)))
      (is (= "vocab.foaf/knows" (resolve/resolve-name scope 'foaf/knows)))
      (is (= "ext/Unknown" (resolve/resolve-name scope 'ext/Unknown)))
      (let [err (ex-type-and-data #(resolve/resolve-name scope 'desk/task))]
        (is (= :declare/ambiguous-prefix (:type err)))
        (is (= ["desk.a" "desk.b"] (:candidates err)))))

    (testing "Step 2: local declaration and :refer win over :vocab and :required"
      (is (= "my.app/own" (resolve/resolve-name scope 'own)))
      (is (= "other.ctx/refRel" (resolve/resolve-name scope 'refRel))))

    (testing "Step 3: active :vocab resolves tie when multiple required contexts define symbol"
      (is (= "vocab.schema/title" (resolve/resolve-name scope 'title)))
      (is (= "vocab.schema/Person" (resolve/resolve-name scope 'Person))))

    (testing "Step 4: unique in :required, else ambiguity error, else vocab.canon fallback"
      (is (= "vocab.foaf/knows" (resolve/resolve-name scope 'knows)))
      (is (= "vocab.dcterms/creator" (resolve/resolve-name scope 'creator)))
      (is (= "vocab.canon/license" (resolve/resolve-name scope 'license)))
      (is (nil? (resolve/resolve-name scope 'Alice)))))

  (testing "Step 4 raises :declare/ambiguous-name with exact candidates when no :vocab breaks tie"
    (let [amb-scope (resolve/build-scope
                     {:context 'my.app
                      :required {"vocab.dcterms" #{"title"}
                                 "vocab.schema" #{"title"}}
                      :active-canon #{"title"}})
          err (ex-type-and-data #(resolve/resolve-name amb-scope 'title))]
      (is (= :declare/ambiguous-name (:type err)))
      (is (= ["vocab.dcterms/title" "vocab.schema/title"] (:candidates err))))))

(deftest scoped-resolution-in-declare-and-session
  (let [src-unique
        "(ns app.unique
           (:require [vocab.foaf]))
         (knows Alice Bob)
         (type-of Alice Agent)
         (creator Guide Alice)"

        src-vocab
        "(ns app.tie
           {:vocab vocab.foaf}
           (:require [vocab.dcterms]
                     [vocab.foaf]))
         (title Book \"Structured\")
         (dcterms/title Book \"Dublin\")
         (type-of Alice Agent)"

        src-dual-qualified
        "(ns app.dual
           (:require [vocab.dc]
                     [vocab.dcterms]))
         (dc/title Book \"Dublin\")
         (dcterms/title Book \"Terms\")"

        src-ambiguous
        "(ns app.amb
           (:require [vocab.dc]
                     [vocab.dcterms]))
         (title Book \"Which one?\")"]

    (testing "Unique in scope + implicit default-prefix + vocab.canon fallback in declare"
      (let [res (declare/read-declarations src-unique "unique.clj")
            ps (:propositions res)]
        (is (some #(and (= "vocab.foaf/knows" (:r %))
                        (= {:term "Alice"} (:a %))
                        (= {:term "Bob"} (:b %)))
                  ps))
        (is (some #(and (= "isa" (:r %))
                        (= {:term "vocab.foaf/Agent"} (:b %)))
                  ps))
        (is (some #(= "vocab.canon/creator" (:r %)) ps))))

    (testing ":vocab active language resolves ambiguity while default-prefix still qualifies the other"
      (let [res (declare/read-declarations src-vocab "tie.clj")
            rs (set (map :r (:propositions res)))]
        (is (contains? rs "vocab.foaf/title"))
        (is (contains? rs "vocab.dcterms/title"))
        (is (some #(and (= "isa" (:r %))
                        (= {:term "vocab.foaf/Agent"} (:b %)))
                  (:propositions res)))))

    (testing "Mixing two vocabularies without :vocab succeeds using default-prefixes and only fails on unqualified overlap"
      (let [ok-res (declare/read-declarations src-dual-qualified "dual.clj")
            err (ex-type-and-data #(declare/read-declarations src-ambiguous "amb.clj"))]
        (is (= #{"vocab.dc/title" "vocab.dcterms/title"}
               (set (map :r (:propositions ok-res)))))
        (is (= :declare/ambiguous-name (:type err)))
        (is (= ["vocab.dc/title" "vocab.dcterms/title"] (:candidates err)))))

    (testing "Custom :default-prefix on project namespaces works when unique and traps when shared"
      (let [a-src {:file "da.clj" :text "(ns desk.a {:default-prefix \"desk\"})\n(relation ping \"Ping\")\n"}
            b-src {:file "db.clj" :text "(ns desk.b {:default-prefix \"desk\"})\n(relation pong \"Pong\")\n"}
            ok-use {:file "use.clj" :text "(ns app.use (:require [desk.a]))\n(desk/ping X Y)\n"}
            bad-use {:file "bad.clj" :text "(ns app.bad (:require [desk.a] [desk.b]))\n(desk/ping X Y)\n"}
            ok-res (last (declare/read-project [a-src ok-use]))
            bad-err (ex-type-and-data #(declare/read-project [a-src b-src bad-use]))]
        (is (some #(= "desk.a/ping" (:r %)) (:propositions ok-res)))
        (is (= :declare/ambiguous-prefix (:type bad-err)))
        (is (= ["desk.a" "desk.b"] (:candidates bad-err)))))

    (testing "Same 4-step rules and query {:vocab ...} in session/open"
      (let [s (session/open {:sources [{:file "unique.clj" :text src-unique}
                                       {:file "tie.clj" :text src-vocab}]})
            sdb (:db (session/snapshot s))
            amb-err (ex-type-and-data #(session/open {:sources [{:file "amb.clj" :text src-ambiguous}]}))]
        (is (= :declare/ambiguous-name (:type amb-err)))
        (is (= ["vocab.dc/title" "vocab.dcterms/title"] (:candidates amb-err)))
        (is (some #(= "vocab.foaf/knows" (:r %)) (:propositions sdb)))
        (let [foaf-hits (:value (session/eval! s "(q {:r \"title\" :vocab vocab.foaf})"))
              dcterms-hits (:value (session/eval! s "(q {:r \"title\" :vocab vocab.dcterms})"))
              q-amb (ex-type-and-data #(session/eval! s "(q {:r \"title\" :requires [vocab.dcterms vocab.foaf]})"))]
          (is (= #{"vocab.foaf/title"} (set (map :r foaf-hits))))
          (is (= #{"vocab.dcterms/title"} (set (map :r dcterms-hits))))
          (is (= :declare/ambiguous-name (:type q-amb))))))))
