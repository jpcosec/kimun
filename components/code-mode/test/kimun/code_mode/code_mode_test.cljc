(ns kimun.code-mode.code-mode-test
  "Pure tests of `kimun.face.code-mode`: read-only SDK catalog, SCI sandbox
   isolation, pinned `kimun.code` namespace across calls and foreign caller
   namespaces, security denials, syntax/eval errors, 64 KiB JSON cap, and
   dependency-injected `sdk/*` queries."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.code-mode.code-mode :as code-mode]))

(defn- eval-err [code & [sdk-fns]]
  (try
    (code-mode/eval-code {:code code :sdk-fns (or sdk-fns {})})
    ::no-error
    (catch clojure.lang.ExceptionInfo e
      {:type (:type (ex-data e))
       :message (ex-message e)
       :data (ex-data e)})))

(deftest catalog-lists-only-the-eleven-read-only-functions
  (is (= 65536 code-mode/max-output-bytes))
  (is (= 5000 code-mode/default-timeout-ms))
  (is (= "sdk" (:namespace code-mode/catalog)))
  (is (= "kimun.code" (:eval-namespace code-mode/catalog)))
  (is (true? (:read-only code-mode/catalog)))
  (let [names (mapv :name (:functions code-mode/catalog))]
    (is (= ["sdk/catalog" "sdk/read" "sdk/anchors" "sdk/terms"
            "sdk/about" "sdk/about-path" "sdk/members"
            "sdk/changed" "sdk/seen" "sdk/health" "sdk/grep"]
           names))
    (is (not-any? #(or (str/includes? % "add") (str/includes? % "generate")) names))
    (doseq [f (:functions code-mode/catalog)]
      (is (string? (:signature f)))
      (is (string? (:doc f)))
      (is (string? (:example f)))))
  (let [res (code-mode/eval-code {:code "(mapv :name (:functions (sdk/catalog)))"})]
    (is (= "kimun.code" (:ns res)))
    (is (= 11 (count (:result res))))))

(deftest namespace-is-pinned-to-kimun-code-across-calls-and-callers
  (let [before-ns *ns*
        foreign (create-ns 'kimun.test.foreign-caller)
        r1 (binding [*ns* foreign]
             (code-mode/eval-code {:code "(def secret-x 41) [(str *ns*) (inc secret-x)]"}))
        r2 (code-mode/eval-code {:code "(str *ns*)"})
        r3 (eval-err "secret-x")]
    (is (= before-ns *ns*) "caller *ns* was not mutated")
    (is (= ["kimun.code" 42] (:result r1)))
    (is (= "kimun.code" (:ns r1)))
    (is (= "kimun.code" (:result r2)))
    (is (= :code-mode/eval (:type r3)) "state from call 1 does not leak to call 2")))

(deftest sdk-functions-and-grouping-mutated-anchors
  (let [recorded (atom [])
        sdk-fns {:read (fn ([] (swap! recorded conj [:read nil]) {:summary {:propositions 2}})
                         ([opts] (swap! recorded conj [:read opts]) {:opts opts}))
                 :anchors (fn ([] {:anchors [{:proposition "p1" :status :mutated :anchor {:path "docs/a.md"}}
                                             {:proposition "p2" :status :anchored :anchor {:path "docs/a.md"}}
                                             {:proposition "p3" :status :mutated :anchor {:path "docs/b.md"}}
                                             {:proposition "p4" :status :mutated :anchor {:path "docs/a.md"}}]})
                            ([opts] (swap! recorded conj [:anchors opts]) {:anchors []}))
                 :terms (fn ([] {:terms [{:term "UI.view" :count 2}]})
                          ([opts] (swap! recorded conj [:terms opts]) {:terms []}))
                 :about (fn ([t] (swap! recorded conj [:about t nil]) {:term t})
                          ([t opts] (swap! recorded conj [:about t opts]) {:term t :opts opts}))
                 :about-path (fn ([p] (swap! recorded conj [:about-path p nil]) {:path p})
                               ([p opts] (swap! recorded conj [:about-path p opts]) {:path p :opts opts}))
                 :members (fn [pat] (swap! recorded conj [:members pat]) {:members [pat]})
                 :changed (fn ([] {:changed []})
                            ([opts] (swap! recorded conj [:changed opts]) {:changed [opts]}))
                 :seen (fn [] {:commit "abc123"})
                 :grep (fn ([p] (swap! recorded conj [:grep p nil]) {:matches []})
                         ([p opts] (swap! recorded conj [:grep p opts]) {:matches []}))
                 :health (fn ([] {:status :ok})
                           ([opts] (swap! recorded conj [:health opts]) {:status :ok}))}]
    (testing "group :mutated anchors by :path"
      (let [res (code-mode/eval-code
                 {:code "(->> (:anchors (sdk/anchors))
                              (filter #(= :mutated (:status %)))
                              (group-by #(get-in % [:anchor :path]))
                              (reduce-kv (fn [m k v] (assoc m k (mapv :proposition v))) {}))"
                  :sdk-fns sdk-fns})]
        (is (= {"docs/a.md" ["p1" "p4"]
                "docs/b.md" ["p3"]}
               (:result res)))))
    (testing "all sdk functions forward their arguments cleanly"
      (let [res (code-mode/eval-code
                 {:code "[(sdk/read)
                          (sdk/read {:declared-only true})
                          (sdk/anchors {:since \"HEAD~1\"})
                          (sdk/terms {:files [\"a.clj\"]})
                          (sdk/about \"UI\")
                          (sdk/about \"UI\" {:exact true})
                          (sdk/about-path \"src/x.clj\")
                          (sdk/about-path \"src/x.clj\" {:files [\"a.clj\"]})
                          (sdk/members \"src/**/*.clj\")
                          (sdk/changed {:since \"HEAD\"})
                          (sdk/seen)
                          (sdk/health {:full true})
                          (sdk/grep \"needle\" {:glob \"src/**\" :limit 3})]"
                  :sdk-fns sdk-fns})]
        (is (= 13 (count (:result res))))
        (is (= [[:read nil]
                [:read {:declared-only true}]
                [:anchors {:since "HEAD~1"}]
                [:terms {:files ["a.clj"]}]
                [:about "UI" nil]
                [:about "UI" {:exact true}]
                [:about-path "src/x.clj" nil]
                [:about-path "src/x.clj" {:files ["a.clj"]}]
                [:members "src/**/*.clj"]
                [:changed {:since "HEAD"}]
                [:health {:full true}]
                [:grep "needle" {:glob "src/**" :limit 3}]]
               @recorded))))))

(deftest sandbox-rejects-writes-interop-eval-and-mutating-sdk-names
  (doseq [code ["(spit \"/tmp/kimun-nope.txt\" \"x\")"
                "(slurp \"/etc/passwd\")"
                "(java.io.File. \"/tmp\")"
                "(System/exit 1)"
                "(babashka.process/shell \"echo\" \"hi\")"
                "(clojure.java.io/file \"/tmp\")"
                "(clojure.java.shell/sh \"echo\" \"hi\")"
                "(eval '(+ 1 2))"
                "(load-string \"(+ 1 2)\")"
                "(read-string \"(+ 1 2)\")"
                "(load-file \"bb.edn\")"
                "(alter-var-root #'inc (constantly dec))"
                "(intern 'kimun.code 'x 1)"
                "(ns-resolve 'kimun.code 'x)"
                "(resolve 'spit)"
                "(requiring-resolve 'babashka.fs/exists?)"
                "(require '[babashka.fs :as fs])"
                "(use 'clojure.set)"
                "(import 'java.io.File)"
                "(in-ns 'user)"
                "(ns other.ns)"
                "(sdk/add {:to \"a.clj\" :form \"(r a b)\"})"
                "(sdk/generate)"
                "(fn [] 1)"
                "(atom 1)"
                "#\"abc\""
                "(/ 0.0 0.0)"]]
    (let [err (eval-err code)]
      (is (= :code-mode/eval (:type err)) (str "expected :code-mode/eval for " code ", got " (pr-str err)))))
  (let [reader-err (eval-err "#=(slurp \"/etc/passwd\")")]
    (is (contains? #{:code-mode/eval :code-mode/syntax} (:type reader-err)))))

(deftest syntax-and-output-size-cap
  (is (= :code-mode/syntax (:type (eval-err "(+ 1"))))
  (is (= :code-mode/syntax (:type (eval-err 42))))
  (let [ok-res (code-mode/eval-code {:code "(apply str (repeat 60000 \"a\"))"})]
    (is (= 60000 (count (:result ok-res))))
    (is (<= (:bytes ok-res) code-mode/max-output-bytes)))
  (let [too-big (eval-err "(apply str (repeat 65537 \"a\"))")]
    (is (= :code-mode/output-too-large (:type too-big))))
  (let [inf (eval-err "(range)")]
    (is (= :code-mode/output-too-large (:type inf)))))
