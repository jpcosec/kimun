(ns kimun.session.session-test
  "Tests for `kimun.lib.session.session`: live `sci` Kernel REPL sessions, dynamic
   `defn`/macro DB transactions, plugin/command dispatch, governed source
   loading, sandbox enforcement, and caller namespace isolation."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.session.session :as session]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.kernel.interface.canon :as canon]
            [kimun.test-util.interface :as ktu]))

(deftest live-eval-relations-defn-types-and-queries
  (let [s (session/open)]
    (is (= {:relations 0 :propositions 0 :types 0 :type-bindings 0 :plugins 0 :commands 0}
           (db/summary (:db (session/snapshot s)))))
    (session/eval! s "(def-relation depends-on \"A depends on B.\")")
    (session/eval! s "(def-relation uses \"A uses B.\")")
    (session/eval! s "(def-type Service {:kind :code :doc \"Service component\"})")
    (session/eval! s "(defn register-svc [svc deps]
                        (type-of svc Service.api)
                        (doseq [d deps] (depends-on svc d))
                        (depends-on svc (at \"docs/arch.md\" [\"Services\"])))")
    (session/eval! s "(register-svc 'gateway ['auth.jwt 'cache.redis])")
    (let [snap (session/snapshot s)
          d (:db snap)
          sum (:value (session/eval! s "(summary)"))]
      ;; 1 "isa" from type-of + 2 depends-on + 1 anchor depends-on = 4
      (is (= {:relations 2 :propositions 4 :types 1 :type-bindings 1 :plugins 0 :commands 0} sum))
      (is (= 3 (count (:value (session/eval! s "(q {:r \"depends-on\" :a 'gateway})")))))
      (is (= #{["gateway" "auth.jwt"] ["gateway" "cache.redis"]}
             (:value (session/eval! s "(q [:find ?a ?b :where [?p :prop/r \"depends-on\"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]])"))))
      (is (= "term:gateway"
             (:entity/id (:value (session/eval! s "(d-pull [*] [:entity/id \"term:gateway\"])")))))
      (is (= :memory (:value (session/eval! s "(d-backend)"))))
      (is (= 1 (count (:value (session/eval! s "(typed {:type \"Service\"})")))))
      (is (= 1 (count (:results (:value (session/eval! s "(about-path \"docs/arch.md\")"))))))
      (let [about-auth (:value (session/eval! s "(about \"auth\")"))
            p-auth (get-in about-auth [:results 0 :proposition])]
        (is (= 1 (count (:results about-auth))))
        (session/eval! s (list 'assert-prop 'uses 'reviewer {:proposition (:id p-auth)}))
        (let [about-prop (:value (session/eval! s (list 'about {:proposition (:id p-auth)})))]
          (is (= p-auth (:proposition-record about-prop)))
          (is (= 1 (count (:results about-prop)))))))))

(deftest q-joins-a-vector-of-patterns-in-a-live-session
  (let [s (session/open)]
    (session/eval! s "(def-relation uses \"A uses B.\")")
    (session/eval! s "(assert-prop uses gateway auth)")
    (session/eval! s "(assert-prop uses gateway cache)")
    (session/eval! s "(assert-prop uses reviewer gateway)")
    (testing "a vector of maps joins on the shared variable and brings the supporting propositions"
      (let [rows (:value (session/eval! s "(q [{:r \"uses\" :a '?a :b '?b} {:r \"uses\" :a '?b :b '?c}])"))]
        (is (= 2 (count rows)))
        (is (= #{"auth" "cache"} (set (map #(get-in % [:row '?c :term]) rows))))
        (is (every? #(= "reviewer" (get-in % [:row '?a :term])) rows))
        (is (every? #(= 2 (count (:propositions %))) rows))
        (is (every? #(contains? % :id) (mapcat :propositions rows)))))
    (testing "a variable in :r is not an unknown relation"
      (let [rows (:value (session/eval! s "(q [{:a 'gateway :r '?r :b '?b}])"))]
        (is (= #{"uses"} (set (map #(get-in % [:row '?r]) rows))))
        (is (= #{"auth" "cache"} (set (map #(get-in % [:row '?b :term]) rows))))))
    (testing "an unknown literal relation in a pattern of the vector is still reported"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"no relation \"nope\""
                            (session/eval! s "(q [{:r \"uses\"} {:r \"nope\" :a '?x}])"))))
    (testing "the patterns of a vector must agree on :as-of"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"disagree on :as-of"
                            (session/eval! s "(q [{:r \"uses\" :as-of \"2026-01-01\"} {:r \"uses\" :as-of \"2026-01-02\"}])"))))
    (testing "a map pattern and Datalog answer as before"
      (is (= 3 (count (:value (session/eval! s "(q {:r \"uses\"})")))))
      (is (= #{["gateway" "auth"] ["gateway" "cache"] ["reviewer" "gateway"]}
             (:value (session/eval! s "(q [:find ?a ?b :where [?p :prop/r \"uses\"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]])")))))
    (testing "a query sees what was just written"
      (session/eval! s "(assert-prop uses auth db)")
      (let [rows (:value (session/eval! s "(q [{:r \"uses\" :a '?a :b '?b} {:r \"uses\" :a '?b :b '?c}])"))]
        (is (= 3 (count rows)))
        (is (some #(= "db" (get-in % [:row '?c :term])) rows))))))

(deftest dynamic-plugin-and-command-dispatch
  (let [s (session/open {:base-plugins [{:name "core"
                                         :doc "Built-in base plugin"
                                         :commands {"ping" {:doc "Ping"
                                                            :handler (fn [ctx] {:pong true :args (:args ctx)})}}}]})]
    (is (= {:pong true :args ["a"]} (session/dispatch! s "core" "ping" ["a"] {} {})))
    (session/eval! s "(def-plugin greet {:doc \"Greeting plugin\"})")
    (session/eval! s "(defn status [args opts ctx] {:status :ok :args args})")
    (session/eval! s "(def-command greet status {:doc \"Handler named same as cmd\"} status)")
    (session/eval! s "(def-command greet hello {:doc \"3-arg handler\"} (fn [args opts ctx] {:msg (str \"hello \" (first args)) :opts opts :ctx ctx}))")
    (session/eval! s "(def-command greet/whoami {:doc \"1-arg ctx handler\"} (fn [ctx] {:user (:user ctx) :props (count (:propositions (:db ctx)))}))")
    (let [snap (session/snapshot s)]
      (is (= #{"core/ping" "greet/status" "greet/hello" "greet/whoami"} (:handlers snap)))
      (is (= {:status :ok :args ["x"]} (session/dispatch! s "greet" "status" ["x"] {} {})))
      (is (nil? (get-in (db/commands (:db snap)) ["greet/hello" :spec :handler])))
      (is (= {:msg "hello world" :opts {:loud true} :ctx {:env "dev"}}
             (session/dispatch! s "greet" "hello" ["world"] {:loud true} {:env "dev"})))
      (is (= {:user "alice" :props 0}
             (session/dispatch! s "greet" "whoami" [] {} {:user "alice"})))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"no handler registered"
                            (session/dispatch! s "greet" "missing" [] {} {}))))))

(deftest load-sources-and-include-files-with-helpers
  (let [dir (ktu/temp-dir "kimun-sess-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/base.clj"))
          "(ns base)\n(relation isa \"A is B\")\n(defn tag-sym [x] (symbol (str \"t.\" x)))\n")
    (spit (str (fs/path dir "kimun/app.clj"))
          "(ns app (:require [base :refer [isa tag-sym]]))\n(def-type Module {:kind :code})\n(isa (tag-sym \"ui\") Module)\n(type-of (files \"src/*.clj\") Module.src)\n")
    (let [s (session/open {:root (str dir) :include-files ["kimun/base.clj" "kimun/app.clj"]})
          snap (session/snapshot s)]
      (is (= 2 (count (filter #(= :declared (:how %)) (:propositions (:db snap))))))
      (is (= 1 (count (filter #(= "kimun dotted-hierarchy" (:by %)) (:propositions (:db snap))))))
      (is (= [{:term "Module.src"}] (mapv :a (db/q (:db snap) {:r "vocab.rdfs/subClassOf"}))))
      (is (= [{:term "t.ui"}] (mapv :a (db/q (:db snap) {:r "base/isa"}))))
      ;; the `type-of` binding and the `isa` assertion: several classes/bindings per node
      (is (= 2 (count (db/typed-nodes (:db snap) {:type "Module"}))))
      (is (contains? (into #{} (map :target) (db/typed-nodes (:db snap) {:type "Module"})) {:term "t.ui"})))
    (testing "load-sources! fails atomically on broken batch"
      (let [s (session/open)]
        (session/eval! s "(def-relation keep-me \"kept\")")
        (is (thrown? clojure.lang.ExceptionInfo
                     (session/load-sources! s [{:file "bad.clj" :text "(ns bad)\n(unresolved-fn 1)"}])))
        (is (contains? (db/relations (:db (session/snapshot s))) "keep-me"))))))

(deftest load-sources-accepts-stdlib-require-and-generated-by-members
  ;; tutor_apoe alert (2026-12-15): what declare accepts must load in session —
  ;; [clojure.string :as str] is a namespace import, not a required context,
  ;; and the (generated (files …) path-fn recipe) form has arity 3.
  (let [dir (ktu/temp-dir "kimun-sess-stdlib-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/app.clj"))
          (str "(ns app (:require [clojure.string :as str]))\n"
               "(def y (str/upper-case \"a\"))\n"
               "(generated (files \"docs/*.md\") (fn [m] (str \"out/\" m)) (fn [ask] \"x\"))\n"))
    (let [s (session/open {:root (str dir) :include-files ["kimun/app.clj"]})]
      (is (some? s) "stdlib require and 3-arity generated load without source-error"))))

(deftest isa-is-a-builtin-in-loaded-files
  ;; owner, 2026-12-16: isa usable in a declaration file without declaring it
  (let [dir (ktu/temp-dir "kimun-sess-isa-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun/app.clj")) "(ns app)\n(isa alice Agent)\n")
    (let [s (session/open {:root (str dir) :include-files ["kimun/app.clj"]})]
      (is (= 1 (count (filter #(= "isa" (:r %)) (:propositions (:db (session/snapshot s))))))))))

(deftest sandbox-rejects-host-and-pins-namespace
  (let [s (session/open)]
    (doseq [bad ["(slurp \"/etc/hostname\")"
                 "(spit \"/tmp/kimun-sess-nofile\" \"x\")"
                 "(load-file \"/etc/hostname\")"
                 "(load-string \"1\")"
                 "(require 'clojure.java.io)"
                 "(System/exit 2)"
                 "(java.io.File. \"/tmp\")"]]
      (is (thrown? clojure.lang.ExceptionInfo (session/eval! s bad)) bad))
    (let [other (create-ns 'session.caller.isolated.ns)
          res (binding [*ns* other]
                (let [r (session/eval! s "(def local-x 99) (+ local-x 1)")]
                  {:val (:value r) :caller (ns-name *ns*)}))]
      (is (= 100 (:val res)))
      (is (= 'session.caller.isolated.ns (:caller res)))
      (is (nil? (ns-resolve other 'local-x))))))

(deftest typed-literals-in-a-live-session
  (let [s (session/open)]
    (session/eval! s "(def-relation nace \"A nace en B.\")")
    (session/eval! s "(def-relation nombre \"A se llama B.\")")
    (session/eval! s "(nace ana #xsd/date \"2026-11-30\")")
    (session/eval! s "(nace bea #inst \"2026-11-30T10:00:00Z\")")
    (session/eval! s "(nace eva #xsd/decimal \"37.5\")")
    (session/eval! s "(nombre ana #lang/es \"creadora\")")
    (session/eval! s "(let [d #xsd/duration \"P3D\"] (nace luz d))")
    (testing "the tags read as typed literals and are stored with their type"
      (is (= [{:literal "2026-11-30" :datatype "xsd:date"}
              {:literal "2026-11-30T10:00:00Z" :datatype "xsd:dateTime"}
              {:literal "37.5" :datatype "xsd:decimal"}
              {:literal "P3D" :datatype "xsd:duration"}]
             (mapv :b (:value (session/eval! s "(q {:r \"nace\"})")))))
      (is (= [{:literal "creadora" :lang "es"}] (mapv :b (:value (session/eval! s "(q {:r \"nombre\"})"))))))
    (testing "Datalog by type and by language"
      (is (= #{["ana" "2026-11-30"]}
             (:value (session/eval! s "(q [:find ?a ?v :where [?p :prop/b ?b] [?b :literal/datatype \"xsd:date\"] [?b :literal/lexical ?v] [?p :prop/a ?ae] [?ae :term/name ?a]])"))))
      (is (= #{["creadora"]}
             (:value (session/eval! s "(q [:find ?v :where [?b :literal/lang \"es\"] [?b :literal/lexical ?v]])")))))
    (testing "a bad form is :graph/bad-literal, naming datatype and form"
      (doseq [code ["(nace ana #xsd/date \"30/11/2026\")" "(nace ana #xsd/foo \"x\")" "(nombre ana #lang/e_s \"x\")"
                    "(nace ana #inst \"2026\")"]]
        (let [e (try (session/eval! s code) nil (catch clojure.lang.ExceptionInfo e e))]
          (is (= :graph/bad-literal (:type (ex-data e))) code)
          (is (contains? (ex-data e) :datatype) code)
          (is (contains? (ex-data e) :lexical) code))))
    (testing "a map written by hand goes through the same check"
      (let [e (try (session/eval! s "(nace ana {:literal \"x\" :datatype \"xsd:integer\"})") nil
                   (catch clojure.lang.ExceptionInfo e e))]
        (is (= {:type :graph/bad-literal :datatype "xsd:integer" :lexical "x"} (ex-data e)))))
    (is (= 5 (:propositions (db/summary (:db (session/snapshot s))))) "the bad ones left nothing")))

(deftest typed-literals-in-session-sources
  (let [s (session/open {:sources [{:file "kimun/fechas.clj"
                                    :text "(ns fechas)\n(relation nace \"A nace en B.\")\n(nace ana #xsd/gYear \"1990\")\n(nace bea #lang/en \"spring\")\n"}]})]
    (is (= [{:literal "1990" :datatype "xsd:gYear"} {:literal "spring" :lang "en"}]
           (mapv :b (db/q (:db (session/snapshot s)) {:r "fechas/nace"})))))
  (let [e (try (session/open {:sources [{:file "kimun/mal.clj"
                                         :text "(ns mal)\n(relation nace \"A nace en B.\")\n(nace ana #xsd/gYear \"90\")\n"}]})
               nil
               (catch clojure.lang.ExceptionInfo e e))]
    (is (= :graph/bad-literal (:type (ex-data e))))
    (is (= "90" (:lexical (ex-data e))))))

(deftest relation-kinds-collections-aliases-and-vocab-ns-provenance
  (let [s (session/open
           {:sources [{:file "resources/kimun/vocab/ex.clj"
                       :text "(ns vocab.ex \"Ex.\" {:iri \"http://example.org/\" :how :observed :by \"W3C\"})\n(relation rel \"Obj.\" {:kind :object})\n(relation tag \"Ann.\" {:kind :annotation})\n(rel Term [One \"two\"])\n"}
                      {:file "kimun/app.clj"
                       :text "(ns app (:require [vocab.ex :as ex]))\n(ex/rel my-term ex/Other)\n"}]})
        db (:db (session/snapshot s))
        ps (:propositions db)]
    (is (= :object (get-in (db/relations db) ["vocab.ex/rel" :kind])))
    (is (= :observed (get-in (db/relations db) ["vocab.ex/rel" :how])))
    (is (= "W3C" (get-in (db/relations db) ["vocab.ex/rel" :by])))
    (is (= [{:term "One"} "two"] (:b (first ps))))
    (is (= [:observed "W3C"] ((juxt :how :by) (first ps))))
    (is (= {:term "vocab.ex/Other"} (:b (second ps))))
    (is (= [:declared nil] ((juxt :how :by) (second ps))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"requires a non-literal object"
                          (session/eval! s "(d-transact! [{:op :assert :r \"vocab.ex/rel\" :a (quote a) :b \"lit\" :context \"vocab.ex\"}])")))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"requires a literal object"
                          (session/eval! s "(d-transact! [{:op :assert :r \"vocab.ex/tag\" :a (quote a) :b (quote b) :context \"vocab.ex\"}])")))))

(deftest listing-forms-answer-what-was-declared
  (let [s (session/open)]
    (session/eval! s "(def-relation depends-on \"A depends on B.\")")
    (session/eval! s "(def-type UI.view {:kind :markdown})")
    (session/eval! s "(def-plugin docs {:doc \"Docs plugin\"})")
    (session/eval! s "(def-command docs check {:doc \"Check docs\"})")
    (session/eval! s "(def-command docs/status {:doc \"Status docs\"})")
    (session/eval! s "(do (depends-on svc.api db.core) (type-of (files \"docs/*.md\") Doc))")
    (let [value #(:value (session/eval! s %))]
      (testing "`do` leaves every form in the db and answers the last one"
        (is (= 1 (count (value "(do (def-relation uses \"A uses B.\") (q {:r \"depends-on\"}))")))))
      (is (contains? (value "(relations)") "depends-on"))
      (is (contains? (value "(types)") "UI.view"))
      (is (contains? (value "(plugins)") "docs"))
      (is (= #{"docs/check" "docs/status"} (set (keys (value "(commands \"docs\")")))))
      (is (= 1 (count (value "(typed {:kind :files})"))))
      (is (= [:files] (mapv :via (:results (value "(about-path \"docs/spec.md\")")))))
      (is (some #(= "svc" (:term %)) (value "(terms)")))
      (is (some #(= "(def-relation r doc)" (:form %)) (value "(help)")))
      (is (= :db.type/ref (get-in (value "(d-schema)") [:prop/a :db/valueType])))
      (is (= ["db.core"] (vec (value "(d-q [:find [?t ...] :where [?p :prop/b ?b] [?b :term/name ?t] [?p :prop/r \"depends-on\"]])")))))))

(deftest what-others-ask-a-session-without-looking-inside
  (let [s (session/open)]
    (is (session/open? s))
    (is (some? (session/sci-context s)))
    (is (= {} (session/remembered s)))
    (session/remember! s {:projection-ids {"a" "a.md"}} {:files-read 1})
    (is (= {:projection-ids {"a" "a.md"} :last-sync {:files-read 1}} (session/remembered s)))
    (session/close! s)
    (is (not (session/open? s)))))


(deftest q-and-about-with-standing-answer-only-what-stands
  (let [t (fn [x] {:term (str x)})
        fase-id (fn [b] (canon/digest host/host {:r "t/fase" :a (t "t1") :b (t b) :context "t"}))
        rep (fn [b old] (str "^{:replaces \"" (fase-id old) "\"} (fase t1 " b ")"))
        text (str "(ns t)\n(relation fase \"A esta en B.\")\n(relation uses \"A uses B.\")\n"
                  "(fase t1 abierta)\n"
                  (rep "haciendo" "abierta") "\n"
                  (rep "cerrada" "haciendo") "\n"
                  (rep "abierta" "cerrada") "\n"
                  "(fase t1 gateway)\n"
                  (rep "cache" "gateway") "\n"
                  "(uses t1 gateway)\n(uses t1 cache)\n")
        s (session/open {:host host/host :sources [{:file "d.clj" :text text}]})
        v (fn [form] (:value (session/eval! s form)))
        a (fase-id "abierta") h (fase-id "haciendo") z (fase-id "cerrada") g (fase-id "gateway")]
    (testing "without the option the answer is the one of today, byte to byte: no metadata"
      (let [r (v "(q {:r \"t/fase\"})")]
        (is (= 5 (count r)))
        (is (nil? (meta r)))))
    (testing "one, two and back to the first :replaces: only what stands is answered, with the count and why of what was left out"
      (let [r (v "(q {:r \"t/fase\" :standing true})")
            left (:not-in-force (meta r))]
        (is (= #{"abierta" "cache"} (set (map (comp :term :b) r))))
        (is (= #{h z g} (set (map :id (:statements left)))))
        (is (= 3 (:count left)))
        (is (= :replaced (keyword (get-in left [:statements 0 :why :reason]))))
        (is (contains? #{h z g} (get-in left [:statements 0 :why :replaced-by])))))
    (testing "a join cannot lean on a statement that does not stand: no row keeps an out proposition"
      (let [plain (v "(q [{:r \"t/uses\" :a 't1 :b '?x} {:r \"t/fase\" :a 't1 :b '?x}])")
            r (v "(q [{:r \"t/uses\" :a 't1 :b '?x :standing true} {:r \"t/fase\" :a 't1 :b '?x :standing true}])")
            left (:not-in-force (meta r))]
        (is (= #{"gateway" "cache"} (set (map #(get-in % [:row '?x :term]) plain))))
        (is (= #{"cache"} (set (map #(get-in % [:row '?x :term]) r)))
            "gateway is no longer the fase of t1, so its row does not hold")
        (is (not-any? #(contains? #{h z g} (:id %)) (mapcat :propositions r)))
        (is (= 1 (:count left)))
        (is (= [g] (map :id (:statements left))))))
    (testing "what lapses while the graph does not change is left out at once"
      (let [now (atom {})
            s2 (session/open {:host host/host :sources [{:file "d.clj" :text text}]
                              :extra-fns {'statement-validity (fn [_] {:at "x" :statements @now :unread []})}})
            ask #(set (map (comp :term :b) (:value (session/eval! s2 "(q {:r \"t/fase\" :standing true})"))))]
        (is (= #{"abierta" "cache"} (ask)))
        (reset! now {(fase-id "cache") {:reason :valid-until :until "2026-01-01" :property "p"}})
        (is (= #{"abierta"} (ask)))
        (session/close! s2)))
    (testing "the patterns of a vector must agree on :standing"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"disagree on :standing"
                            (session/eval! s "(q [{:r \"t/uses\" :standing true} {:r \"t/uses\" :standing false}])"))))
    (testing "about with :standing keeps only what stands and says what was left out"
      (let [plain (v "(about \"t1\")")
            r (v "(about \"t1\" {:standing true})")
            left (:not-in-force r)]
        (is (< (count (:results r)) (count (:results plain))))
        (is (pos? (:count left)))
        (is (every? #(= :replaced (keyword (get-in % [:why :reason]))) (:statements left)))
        (is (not-any? #(contains? #{h z g} (get-in % [:proposition :id])) (:results r)))))
    (session/close! s)))
