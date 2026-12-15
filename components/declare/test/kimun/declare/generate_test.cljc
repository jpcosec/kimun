(ns kimun.declare.generate-test
  "Generated documents (docs/v2/drafts/diseno-generar.md): the vocabulary `(generated path
   recipe)` of the evaluator and the pure running of the recipes of `kimun.lib.declare.generate`."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.declare.declare :as declare]
            [kimun.declare.generate :as generate]))

(defn- project [& files]
  (declare/read-project host/host (mapv (fn [[f t]] {:file f :text t}) (partition 2 files))))

(defn- sans-projection
  "Preview entries `xs` without the `:projection` that preview adds to what `run` answers."
  [xs]
  (mapv #(dissoc % :projection) xs))

(defn- failure [& files]
  (try (apply project files) nil
       (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))

(defn- run-all
  "Texts by path of every recipe of `results`, asking `ctx` (default: its propositions)."
  ([results] (run-all results {}))
  ([results ctx] (run-all results ctx {}))
  ([results ctx opts]
   (into {} (map (juxt :path :text))
         (generate/run host/host (declare/recipes results)
                       (merge {:propositions (vec (mapcat :propositions results)) :paths [] :read-now (constantly nil)} ctx)
                       opts))))

(def example
  "The example of diseno-generar.md §2, in two files (the base and the views)."
  ["kimun/base.clj" "(ns proyecto.base)\n(relation isa \"A es de la clase B.\")\n"
   "kimun/vistas.clj"
   "(ns proyecto.vistas (:require [proyecto.base :refer [isa]]))

(isa uno decision)
(isa dos decision)
(isa tres otra)

(defn decisiones [ask]
  (str \"# Decisiones\\n\\n\"
       (apply str (for [p ((:about ask) 'decision)]
                    (str \"- \" (:term (:other p)) \"\\n\")))))

(isa (generated \"docs/decisiones.md\" decisiones) doc.indice)
"])

(deftest the-example-of-the-design-gives-the-hand-written-text
  (let [rs (apply project example)]
    (is (= {"docs/decisiones.md" "# Decisiones\n\n- uno\n- dos\n"} (run-all rs)))
    (testing "the file is a node of a proposition like any other"
      (is (= [{:r "proyecto.base/isa" :a {:generated {:path "docs/decisiones.md"}} :b {:term "doc.indice"}
               :context "proyecto.vistas" :at {:file "kimun/vistas.clj" :line 12} :how :declared :by nil}]
             (map #(dissoc % :id) (filter #(:generated (:a %)) (:propositions (second rs)))))))
    (testing "a recipe written as a symbol is named in the rules of its preview"
      (is (= "receta decisiones en kimun/vistas.clj:12"
             (get-in (generate/preview host/host (declare/recipes rs)
                                       {:propositions (vec (mapcat :propositions rs)) :paths [] :read-now (constantly nil)})
                     [0 :projection :rules]))))
    (testing "the data of evaluating carries the path and the position, never the function"
      (is (= [] (:generated (first rs))))
      (is (= [{:path "docs/decisiones.md" :at {:file "kimun/vistas.clj" :line 12} :context "proyecto.vistas"}]
             (:generated (second rs)))))))

(deftest the-id-does-not-depend-on-the-recipe
  (let [id (fn [body] (-> (project "k/a.clj" (str "(ns a)\n(relation r \"d\")\n(r (generated \"out.md\" (fn [_] " body ")) x)"))
                          first :propositions first :id))]
    (is (string? (id "\"one\"")))
    (is (= (id "\"one\"") (id "(str \"completely\" \" other\")")) "same path, other recipe: same id")
    (is (not= (id "\"one\"") (-> (project "k/a.clj" "(ns a)\n(relation r \"d\")\n(r (generated \"other.md\" (fn [_] \"one\")) x)")
                                 first :propositions first :id))
        "another path: another id")))

(deftest evaluating-runs-no-recipe
  (let [calls (atom 0)]
    (with-redefs [generate/run-one (fn [& _] (swap! calls inc) "x")]
      (apply project example))
    (is (zero? @calls) "evaluation does not even look at run-one")
    (let [rs (project "k/a.clj" "(ns a)\n(def counter (atom 0))\n(generated \"o.md\" (fn [_] (swap! counter inc) \"x\"))\n(generated \"p.md\" (fn [_] (throw (Exception. \"never\"))))")]
      (is (= 2 (count (:generated (first rs)))) "registered, not run: the throwing one did not throw"))))

(deftest ask-answers-with-each-function
  (let [rs (project "k/a.clj"
                    "(ns a)
(relation isa \"d\")
(relation anchors \"d\")
(isa x UI.view)
(isa y UI.view.dash)
(anchors x (at \"docs/s.md\"))
(isa (files \"src/**/*.py\") Python)
(generated \"o.md\" (fn [ask] (pr-str {:about (mapv (juxt :via :matched :side :other) ((:about ask) 'UI.view))
                                      :exact (mapv :matched ((:about ask) \"UI.view\" {:exact true}))
                                      :path (mapv (juxt :via :pattern) ((:about-path ask) \"src/m/x.py\"))
                                      :members ((:members ask) \"src/**/*.py\")
                                      :terms (mapv (juxt :term :count) ((:terms ask)))
                                      :n (count ((:propositions ask)))
                                      :rs (sort (distinct (map (comp :r :proposition) ((:about ask) \"x\"))))})))")
        out (read-string (get (run-all rs {:paths ["src/a.py" "src/m/x.py" "README.md"]}) "o.md"))]
    (is (= [[:term "UI.view" :b {:term "x"}] [:term "UI.view.dash" :b {:term "y"}]] (:about out))
        "the rows of props/about (not its wrapper), with `:term` as strings; a symbol asks like a string")
    (is (= ["UI.view"] (:exact out)))
    (is (= [[:files "src/**/*.py"]] (:path out)))
    (is (= ["src/a.py" "src/m/x.py"] (:members out)))
    (is (= [["Python" 1] ["UI" 0] ["UI.view" 1] ["UI.view.dash" 1] ["x" 2] ["y" 1]] (:terms out)))
    (is (= (count (mapcat :propositions rs)) (:n out))
        "`(:propositions ask)` is the whole project, the same data `:about` queries")
    (is (= ["a/anchors" "a/isa"] (:rs out)) "and the rows `about` gives come from it")))

(deftest ask-text-reads-the-region-an-anchor-names
  (let [doc "# Spec\n\nPrimer parrafo.\n\n## Caché\n\nLa caché no es una fuente.\n"
        rs (project "k/a.clj"
                    "(ns a)
(generated \"o.md\" (fn [ask]
  (pr-str [((:text ask) (at \"docs/spec.md\" [\"Spec\" \"Caché\"] {:type :paragraph :n 1}))
           ((:text ask) (at \"docs/spec.md\" [\"Spec\" \"Caché\"]))
           ((:text ask) (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1} [0 6]))
           ((:text ask) (at \"docs/spec.md\"))
           ((:text ask) (at \"docs/spec.md\" [\"Nope\"] {:type :paragraph :n 1}))
           ((:text ask) (at \"docs/gone.md\"))])))")
        [para section span whole nope gone] (read-string (get (run-all rs {:read-now {"docs/spec.md" doc}} {}) "o.md"))]
    (is (= "La caché no es una fuente." para))
    (is (= "## Caché\n\nLa caché no es una fuente." section))
    (is (= "Primer" span))
    (is (= doc whole))
    (is (nil? nope) "does not resolve")
    (is (nil? gone) "the file is not there")))

(deftest a-bad-recipe-is-a-declared-error
  (let [rs (fn [body] (project "k/a.clj" (str "(ns a)\n\n(generated \"o.md\" (fn [ask] " body "))")))
        err (fn [body & [opts]]
              (try (run-all (rs body) {} (or opts {})) nil
                   (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))]
    (testing "not a string"
      (let [e (err "42")]
        (is (= [:declare/bad-recipe "o.md" "k/a.clj" 3] ((juxt :type :path :file :line) e)))
        (is (re-find #"^k/a\.clj:3: .*o\.md.*string" (:message e)))))
    (testing "a nil result (the common mistake) is not a string either"
      (is (= :declare/bad-recipe (:type (err "nil")))))
    (testing "it throws"
      (let [e (err "(throw (ex-info \"boom\" {}))")]
        (is (= [:declare/recipe "o.md" 3] ((juxt :type :path :line) e)))
        (is (re-find #"boom" (:message e)))))
    (testing "it does not end"
      (let [t0 (System/nanoTime)
            e (err "(loop [] (recur))" {:timeout-ms 300})]
        (is (= [:declare/timeout "o.md" 3 300] ((juxt :type :path :line :timeout-ms) e)))
        (is (< (/ (- (System/nanoTime) t0) 1e6) 5000))))))

(deftest timeout-error-names-the-member-and-ask-queries-are-memoized
  ;; tutor_apoe finding (3): hundreds of recipes re-scanning every proposition
  ;; made the timeout opaque. :about/:terms answer from one memo per run, and
  ;; a by-members entry's timeout names its member.
  (let [ask (generate/ask-for host/host {:propositions [] :paths [] :read-now (constantly nil)})]
    (is (identical? ((:about ask) 'x) ((:about ask) 'x)) "about is computed once per term")
    (is (identical? ((:terms ask)) ((:terms ask))) "terms is computed once")
    (let [e (try (generate/run-one {:path "out/x.md" :at {:file "kimun/v.clj" :line 3}
                                    :member "docs/a.md"
                                    :fn (fn [_] (loop [] (recur)))}
                                   ask 100)
                 nil
                 (catch clojure.lang.ExceptionInfo ex (ex-data ex)))]
      (is (= :declare/timeout (:type e)))
      (is (= "docs/a.md" (:member e)) "the timeout names the member being generated"))))

(deftest recipes-are-isolated-to-ask
  ;; sci resolves the symbols of a `fn` when the file is evaluated, so what the host has is
  ;; refused there (`unresolved`); either way nothing of the host is reached
  (doseq [body ["(slurp \"/etc/hostname\")" "(spit \"/tmp/never-written-by-a-recipe\" \"x\")" "(System/exit 3)"
                "(java.io.File. \"x\")" "(require 'clojure.java.shell)"]]
    (let [e (try (run-all (project "k/a.clj" (str "(ns a)\n(generated \"o.md\" (fn [ask] " body "))"))) nil
                 (catch clojure.lang.ExceptionInfo e (ex-data e)))]
      (is (contains? #{:declare/unresolved :declare/recipe :declare/eval} (:type e)) (str body " -> " (:type e)))))
  (is (not (.exists (java.io.File. "/tmp/never-written-by-a-recipe"))))
  (testing "a recipe only sees `ask`: the host functions it gets are the ones in the map"
    (is (= #{:about :about-path :members :terms :propositions :text}
           (set (keys (generate/ask-for host/host {:propositions [] :paths [] :read-now (constantly nil)})))))))

(deftest a-recipe-called-after-the-evaluation-and-from-another-namespace-works
  ;; the function is a sci fn made while the file evaluated; it is called later, outside that eval,
  ;; with *ns* bound to something else (the trap of cut 1)
  (let [rs (project "k/a.clj" "(ns a)\n(defn helper [x] (str \"<\" x \">\"))\n(generated \"o.md\" (fn [ask] (helper (count ((:terms ask))))))")]
    (binding [*ns* (create-ns 'some.other.ns)]
      (is (= {"o.md" "<0>"} (run-all rs))))))

(deftest the-same-path-needs-the-same-recipe
  (testing "two different recipes: conflict with both positions"
    (let [e (failure "k/a.clj" "(ns a)\n(generated \"o.md\" (fn [_] \"a\"))\n"
                     "k/b.clj" "(ns b)\n\n(generated \"./o.md\" (fn [_] \"b\"))\n")]
      (is (= [:declare/generated-conflict "k/b.clj" 3 "o.md"] ((juxt :type :file :line :path) e)))
      (is (= [{:file "k/a.clj" :line 2} {:file "k/b.clj" :line 3}] (:positions e)))
      (is (re-find #"^k/b\.clj:3: .*k/a\.clj:2" (:message e))))
    (is (= :declare/generated-conflict (:type (failure "k/a.clj" "(ns a)\n(generated \"o.md\" (fn [_] \"a\"))\n(generated \"o.md\" (fn [_] \"b\"))")))
        "also inside one file"))
  (testing "the same function named twice (loose and inside a proposition) is one registration"
    (let [rs (project "k/a.clj" "(ns a)\n(relation isa \"d\")\n(defn r [_] \"x\")\n(generated \"o.md\" r)\n(isa (generated \"o.md\" r) doc)\n")]
      (is (= 1 (count (declare/recipes rs))))
      (is (= [4] (map (comp :line :at) (declare/recipes rs))) "the first declaration")
      (is (= {"o.md" "x"} (run-all rs))))))

(deftest many-documents-of-a-class-are-declared-with-code
  (let [rs (project "k/a.clj"
                    "(ns a)
(relation isa \"d\")
(doseq [n [\"uno\" \"dos\" \"tres\"]]
  (isa n modulo)
  (isa (generated (str \"gen/\" n \".md\") (fn [_] (str \"# \" n))) doc.modulo))")]
    (is (= {"gen/uno.md" "# uno" "gen/dos.md" "# dos" "gen/tres.md" "# tres"} (run-all rs)))
    (is (= 3 (count (:generated (first rs)))))))

(deftest a-generated-path-has-the-shape-of-a-project-path
  (doseq [[p line] [["\"/etc/x\"" 2] ["\"../x\"" 2] ["\"a/../x\"" 2] ["\"a//x\"" 2] ["\"dir/\"" 2] ["\"\"" 2] ["42" 2] ["\"a\\\\b\"" 2]]]
    (let [e (failure "k/a.clj" (str "(ns a)\n(generated " p " (fn [_] \"\"))"))]
      (is (= [:declare/bad-generated "k/a.clj" line] ((juxt :type :file :line) e)) p)))
  (testing "the recipe has to be a function"
    (doseq [r ["\"text\"" "nil" "{:a 1}" ":kw"]]
      (is (= :declare/bad-generated (:type (failure "k/a.clj" (str "(ns a)\n(generated \"o.md\" " r ")")))) r)))
  (testing "arity"
    (is (= :declare/bad-generated (:type (failure "k/a.clj" "(ns a)\n(generated \"o.md\")")))))
  (testing "a leading ./ is dropped"
    (is (= "o.md" (-> (project "k/a.clj" "(ns a)\n(generated \"./o.md\" (fn [_] \"\"))") first :generated first :path)))))

(deftest forbidden-places
  (is (every? generate/forbidden ["kimun/x.md" ".git/hooks/x" ".kimun/x" "kimun/sub/x.clj" ".git"]))
  (is (not-any? generate/forbidden ["docs/kimun/x.md" "kimunx/y" ".github/x" ".gitignore" "docs/.git/x" "docs/x.md"])))

(deftest preview-runs-selected-recipes-and-validates-paths
  (let [calls (atom [])
        rs (project "k/a.clj"
                    "(ns a)
(relation isa \"d\")
(isa uno decision)
(isa dos decision)
(generated \"gen/uno.md\" (fn [ask] (str \"# Uno\\n\" (count ((:about ask) 'decision)))))
(generated \"gen/dos.md\" (fn [_] \"# Dos\\n\"))
(generated \"gen/tres.md\" (fn [_] \"# Tres\\n\"))")
        recipes (mapv (fn [r]
                        (update r :fn (fn [f] (fn [ask] (swap! calls conj (:path r)) (f ask)))))
                      (declare/recipes rs))
        ctx {:propositions (vec (mapcat :propositions rs)) :paths [] :read-now (constantly nil)}
        expected-all (generate/run host/host recipes ctx {})]
    (testing "nil or empty paths previews every recipe, matching generate/run"
      (doseq [opts [nil {} {:paths nil} {:paths []} {:paths #{}} [] #{}]]
        (reset! calls [])
        (is (= expected-all
               (sans-projection
                (if (nil? opts)
                  (generate/preview host/host recipes ctx)
                  (generate/preview host/host recipes ctx opts)))))
        (is (= ["gen/dos.md" "gen/tres.md" "gen/uno.md"] @calls))))
    (testing "subset filtering deduplicates, stays in path order, and only invokes selected recipes"
      (reset! calls [])
      (is (= [{:path "gen/dos.md" :text "# Dos\n" :declared-at {:file "k/a.clj" :line 6}}
              {:path "gen/uno.md" :text "# Uno\n2" :declared-at {:file "k/a.clj" :line 5}}]
             (sans-projection (generate/preview host/host recipes ctx {:paths ["gen/uno.md" "gen/dos.md" "gen/uno.md"]}))))
      (is (= ["gen/dos.md" "gen/uno.md"] @calls))
      (reset! calls [])
      (is (= ["gen/tres.md"]
             (mapv :path (generate/preview host/host recipes ctx #{"gen/tres.md"}))))
      (is (= ["gen/tres.md"] @calls))
      (reset! calls [])
      (is (= ["gen/uno.md"]
             (mapv :path (generate/preview host/host recipes ctx ["gen/uno.md"] {:timeout-ms 5000}))))
      (is (= ["gen/uno.md"] @calls)))
    (testing "unselected broken recipe does not affect previewing a healthy subset"
      (let [mixed (project "k/a.clj"
                           "(ns a)
(generated \"gen/ok.md\" (fn [_] \"ok\"))
(generated \"gen/boom.md\" (fn [_] (throw (Exception. \"boom\"))))")]
        (is (= [{:path "gen/ok.md" :text "ok" :declared-at {:file "k/a.clj" :line 2}}]
               (sans-projection
                (generate/preview host/host (declare/recipes mixed) {:propositions [] :paths [] :read-now (constantly nil)}
                                  {:paths ["gen/ok.md"]}))))))
    (testing "unknown requested path raises :declare/unknown-generated before running any recipe"
      (reset! calls [])
      (let [e (try (generate/preview host/host recipes ctx {:paths ["gen/uno.md" "gen/nope.md"]})
                   nil
                   (catch clojure.lang.ExceptionInfo ex (ex-data ex)))]
        (is (= :declare/unknown-generated (:type e)))
        (is (= "gen/nope.md" (:path e)))
        (is (= ["gen/dos.md" "gen/tres.md" "gen/uno.md"] (:declared e)))
        (is (empty? @calls)))
      (let [e (try (generate/preview host/host [] ctx {:paths ["gen/missing.md"]})
                   nil
                   (catch clojure.lang.ExceptionInfo ex (ex-data ex)))]
        (is (= {:type :declare/unknown-generated :path "gen/missing.md" :declared []}
               (select-keys e [:type :path :declared])))))
    (testing "recipe errors propagate from preview"
      (let [bad-err (fn [body & [opts]]
                      (let [r (declare/recipes (project "k/a.clj" (str "(ns a)\n(generated \"o.md\" (fn [ask] " body "))")))]
                        (try (generate/preview host/host r {:propositions [] :paths [] :read-now (constantly nil)} (or opts {}))
                             nil
                             (catch clojure.lang.ExceptionInfo ex (ex-data ex)))))]
        (is (= :declare/bad-recipe (:type (bad-err "42"))))
        (is (= :declare/recipe (:type (bad-err "(throw (ex-info \"boom\" {}))"))))
        (is (= :declare/timeout (:type (bad-err "(loop [] (recur))" {:timeout-ms 300}))))))))

(deftest assemble-blocks-joins-with-blank-lines-and-trailing-newline
  (is (= "uno\n" (generate/assemble-blocks [{:id "a" :text "uno"}])))
  (is (= "uno\n" (generate/assemble-blocks [{:id "a" :text "uno\n\r\n"}])))
  (is (= "# Title\n\nLine 1\n\nA\n\nB\n"
         (generate/assemble-blocks [{:id "a" :text "# Title\n\n"}
                                    {:id "b" :text "Line 1\r\n"}
                                    {:id "c" :text "A\n\nB\r\n\r\n"}])))
  (is (= "\n" (generate/assemble-blocks [{:id "a" :text ""}]))))

(deftest block-recipes-resolve-provenance-and-omit-blocks-for-strings
  (let [spec "# Spec\n\nPrimer parrafo.\n\n## Caché\n\nLa caché no es una fuente.\n"
        reads (atom [])
        read-now (fn [p]
                   (swap! reads conj p)
                   (get {"docs/spec.md" spec
                         "notes.txt" "nota plana\n"} p))
        rs (project "kimun/a.clj"
                    "(ns a)
(generated \"docs/plain.md\" (fn [_] \"# Plain\\n\"))
(generated \"docs/composed.md\"
  (fn [ask]
    (let [a1 (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1})
          a2 (at \"docs/spec.md\" [\"Spec\" \"Caché\"] {:type :paragraph :n 1})
          sp (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1} [0 6])
          missing-h (at \"docs/spec.md\" [\"NoExiste\"])]
      [{:id \"intro\" :text ((:text ask) a1) :anchor a1}
       {:id \"cache-1\" :text ((:text ask) a2) :anchor a2}
       {:id \"cache-2\" :text (str \"Nota: \" ((:text ask) a2)) :anchor a2}
       {:id \"synthetic\" :text \"## Nota\\n\\nSintética.\\n\\n\"}
       {:id \"explicit-nil\" :text \"Sin ancla\" :anchor nil}
       {:id \"unresolved\" :text (or ((:text ask) missing-h) \"Fallback\") :anchor missing-h}
       {:id \"span-ok\" :text ((:text ask) sp) :anchor sp}
       {:id \"whole-file\" :text ((:text ask) (at \"notes.txt\")) :anchor (at \"notes.txt\")}
       {:id \"unsupported\" :text \"Texto\" :anchor (at \"notes.txt\" [\"Sec\"])}
       {:id \"file-missing\" :text \"Ausente\" :anchor (at \"docs/gone.md\" [\"Sec\"])}])))")
        ctx {:propositions [] :paths [] :read-now read-now}
        recipes (declare/recipes rs)
        run-out (generate/run host/host recipes ctx {})
        _ (reset! reads [])
        prev-out (generate/preview host/host recipes ctx {})
        by-path (into {} (map (juxt :path identity)) run-out)
        plain (get by-path "docs/plain.md")
        composed (get by-path "docs/composed.md")
        blocks-by-id (into {} (map (juxt :id identity)) (:blocks composed))]
    (is (= run-out (sans-projection prev-out)) "run and preview produce identical entries including :blocks")
    (testing "preview says the rules of each file and counts the blocks without origin"
      (is (= {"docs/composed.md" {:rules "receta anónima en kimun/a.clj:3" :conserves :part :check :origin-per-block
                                  :lost {:blocks-without-origin 2}}
              "docs/plain.md" {:rules "receta anónima en kimun/a.clj:2" :conserves :part :check :origin-per-block
                               :lost {:blocks-without-origin 1}}}
             (into {} (map (juxt :path :projection)) prev-out))
          "the synthetic and the explicit-nil blocks have no origin; a string is one block without origin"))
    (is (not (contains? plain :blocks)) "string recipe omits :blocks")
    (is (= "# Plain\n" (:text plain)))
    (is (= (generate/assemble-blocks (:blocks composed)) (:text composed)))
    (is (= 10 (count (:blocks composed))))
    (is (= ["intro" "cache-1" "cache-2" "synthetic" "explicit-nil"
            "unresolved" "span-ok" "whole-file" "unsupported" "file-missing"]
           (mapv :id (:blocks composed))))
    (testing "two distinct anchors in the same markdown file"
      (is (= {:path "docs/spec.md"
              :locator [["Spec"] {:type :paragraph :n 1}]
              :kind :block
              :status :resolved
              :lines [2 3]
              :ref "at:docs/spec.md#[[\"Spec\"] {:type :paragraph, :n 1}]"}
             (:origin (get blocks-by-id "intro"))))
      (is (= {:path "docs/spec.md"
              :locator [["Spec" "Caché"] {:type :paragraph :n 1}]
              :kind :block
              :status :resolved
              :lines [6 7]
              :ref "at:docs/spec.md#[[\"Spec\" \"Caché\"] {:type :paragraph, :n 1}]"}
             (:origin (get blocks-by-id "cache-1")))))
    (testing "one anchor reused across two different blocks shares identical origin"
      (is (= (:origin (get blocks-by-id "cache-1"))
             (:origin (get blocks-by-id "cache-2"))))
      (is (not= (:text (get blocks-by-id "cache-1"))
                (:text (get blocks-by-id "cache-2")))))
    (testing "synthetic blocks without anchor or with nil anchor have :origin nil"
      (is (nil? (:origin (get blocks-by-id "synthetic"))))
      (is (nil? (:origin (get blocks-by-id "explicit-nil")))))
    (testing "unresolved heading, span without :lines, whole file, unsupported, and missing file"
      (is (= {:path "docs/spec.md"
              :locator [["NoExiste"]]
              :kind :section
              :status :unresolved
              :ref "at:docs/spec.md#[[\"NoExiste\"]]"}
             (:origin (get blocks-by-id "unresolved"))))
      (is (= {:path "docs/spec.md"
              :locator [["Spec"] {:type :paragraph :n 1} [0 6]]
              :kind :span
              :status :resolved
              :ref "at:docs/spec.md#[[\"Spec\"] {:type :paragraph, :n 1} [0 6]]"}
             (:origin (get blocks-by-id "span-ok"))))
      (is (not (contains? (:origin (get blocks-by-id "span-ok")) :lines)))
      (is (= {:path "notes.txt" :locator [] :kind :file :status :resolved :ref "at:notes.txt"}
             (:origin (get blocks-by-id "whole-file"))))
      (is (= {:path "notes.txt" :locator [["Sec"]] :kind :section :status :unsupported
              :ref "at:notes.txt#[[\"Sec\"]]"}
             (:origin (get blocks-by-id "unsupported"))))
      (is (= {:path "docs/gone.md" :locator [["Sec"]] :kind :section :status :file-missing
              :ref "at:docs/gone.md#[[\"Sec\"]]"}
             (:origin (get blocks-by-id "file-missing")))))
    (testing "read-now is memoized per path across (:text ask) and provenance resolution"
      (is (= {"docs/spec.md" 1 "notes.txt" 1 "docs/gone.md" 1} (frequencies @reads))))
    (testing "run-one directly returns {:text s} for strings and {:text :blocks} for vectors"
      (let [ask (generate/ask-for host/host ctx)
            [composed-r plain-r] (sort-by :path recipes)]
        (is (= {:text "# Plain\n"} (generate/run-one plain-r ask 5000)))
        (let [r (generate/run-one composed-r ask 5000)]
          (is (= (:text composed) (:text r)))
          (is (= (:blocks composed) (:blocks r))))))))

(deftest block-recipe-validation-rejects-bad-shapes
  (let [err (fn [body]
              (let [rs (project "k/a.clj" (str "(ns a)\n\n(generated \"o.md\" (fn [_] " body "))"))
                    recipes (declare/recipes rs)
                    ctx {:propositions [] :paths [] :read-now (constantly nil)}]
                (try (generate/run host/host recipes ctx {}) nil
                     (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e))))))]
    (doseq [[label body]
            [["empty vector" "[]"]
             ["list instead of vector" "'({:id \"a\" :text \"ok\"})"]
             ["non-map element" "[\"hello\"]"]
             ["missing :id" "[{:text \"ok\"}]"]
             ["non-string :id" "[{:id :a :text \"ok\"}]"]
             ["blank :id" "[{:id \"   \" :text \"ok\"}]"]
             ["duplicate :id" "[{:id \"a\" :text \"1\"} {:id \"a\" :text \"2\"}]"]
             ["missing :text" "[{:id \"a\"}]"]
             ["nil :text" "[{:id \"a\" :text nil}]"]
             ["non-string :text" "[{:id \"a\" :text 42}]"]
             ["string :anchor" "[{:id \"a\" :text \"ok\" :anchor \"docs/spec.md\"}]"]
             ["unwrapped :anchor map" "[{:id \"a\" :text \"ok\" :anchor {:path \"docs/spec.md\" :locator []}}]"]
             ["non-string :anchor path" "[{:id \"a\" :text \"ok\" :anchor {:anchor {:path 123 :locator []}}}]"]
             ["missing :locator" "[{:id \"a\" :text \"ok\" :anchor {:anchor {:path \"docs/spec.md\"}}}]"]
             ["bad locator type" "[{:id \"a\" :text \"ok\" :anchor (at \"docs/spec.md\" [\"S\"] {:type :nope :n 1})}]"]
             ["escaping path" "[{:id \"a\" :text \"ok\" :anchor (at \"../outside.md\")}]"]]]
      (let [e (err body)]
        (is (= [:declare/bad-recipe "o.md" "k/a.clj" 3]
               ((juxt :type :path :file :line) e))
            (str label ": " (pr-str e)))
        (is (re-find #"^k/a\.clj:3: " (:message e)) label)))))
