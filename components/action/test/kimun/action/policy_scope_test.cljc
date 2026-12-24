(ns kimun.action.policy-scope-test
  "Tests for Point 3: per-class and per-`def-projection` contribution & editing
   policies (`:decide` hooks scoped by `:class` or `:projection`, declarative
   `:edit-policy` on `def-projection`, precedence ordering, and ambiguity guards)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.action.hooks :as hooks]
            [kimun.contributor.interface.sdk :as contributor-sdk]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [contributor-sdk/group project-writer-sdk/group] []))

(defn- decide-hook
  "Builds a `:def-hook` `:decide` op with optional `:class` / `:projection` scope."
  [name scope-m run-fn]
  {:op :def-hook
   :name name
   :doc (str "Policy " name)
   :spec (merge {:on #{:contribution}
                 :effect :decide
                 :scope :calculate
                 :run run-fn}
                scope-m)})

(deftest scoped-policies-coexist-and-reject-same-scope-duplicates
  (let [d0 (db/empty-db)]
    (testing "Two `:decide` hooks for different classes coexist and route independently"
      (let [exec-map {"task-policy" (fn [_ _] {:decision :accept :reason "tasks auto-accept"})
                      "note-policy" (fn [_ _] {:decision :discard :reason "notes discard"})}
            exec-fn (fn [hook ctx] ((get exec-map (:name hook)) hook ctx))
            d1 (db/transact d0 host/host
                            [(decide-hook "task-policy" {:class 'TaskDoc} (fn [_] nil))
                             (decide-hook "note-policy" {:class 'NoteDoc} (fn [_] nil))
                             {:op :def-relation :relation "tag" :doc "Tag"}
                             {:op :assert :r "isa" :a 'T1 :b 'TaskDoc}
                             {:op :assert :r "isa" :a 'N1 :b 'NoteDoc}])]
        (is (nil? (hooks/check-policy! d1)))
        (is (= :accept (:decision (hooks/decide d1 {:r "tag" :a 'T1 :b "x"} {:execute exec-fn}))))
        (is (= :discard (:decision (hooks/decide d1 {:r "tag" :a 'N1 :b "x"} {:execute exec-fn}))))
        (is (= :propose (:decision (hooks/decide d1 {:r "tag" :a 'Unclassed :b "x"} {:execute exec-fn}))))))

    (testing "Two `:decide` hooks on the SAME class or SAME projection raise `:action/ambiguous-policy`"
      (let [d-same-class (db/transact d0 host/host
                                      [(decide-hook "p1" {:class "TaskDoc"} (fn [_] nil))
                                       (decide-hook "p2" {:class "TaskDoc"} (fn [_] nil))])]
        (is (= :action/ambiguous-policy
               (:type (ex-data (try (hooks/check-policy! d-same-class) nil (catch Exception e e)))))))
      (let [d-same-proj (db/transact d0 host/host
                                     [(decide-hook "p1" {:projection "task-proj"} (fn [_] nil))
                                      (decide-hook "p2" {:projection "task-proj"} (fn [_] nil))])]
        (is (= :action/ambiguous-policy
               (:type (ex-data (try (hooks/check-policy! d-same-proj) nil (catch Exception e e))))))))))

(deftest policy-precedence-projection-gt-class-gt-edit-policy-gt-global
  (let [proj-op (fn [pname cname ep]
                  {:op :def-projection
                   :name pname
                   :doc (str "Projection " pname)
                   :spec (cond-> {:class cname
                                  :shape (str cname "Shape")
                                  :template "# ⸢rev•title⸥\n"
                                  :fields {}}
                           ep (assoc :edit-policy ep))})
        d0 (db/transact (db/empty-db) host/host
                        [{:op :def-relation :relation "title" :doc "Title"}
                         (proj-op "p-edit" "EditClass" {:decision :accept :reason "projection auto-accept" :allow-direct? false})
                         (proj-op "p-hook" "BothClass" {:decision :propose :reason "declarative fallback"})
                         (decide-hook "global-p" {} (fn [_] nil))
                         (decide-hook "class-p" {:class "BothClass"} (fn [_] nil))
                         (decide-hook "proj-p" {:projection "p-hook"} (fn [_] nil))
                         {:op :assert :r "isa" :a 'X1 :b 'BothClass}
                         {:op :assert :r "isa" :a 'X2 :b 'EditClass}
                         {:op :assert :r "isa" :a 'X3 :b 'OtherClass}
                         {:op :assert :r "isa" :a 'Multi :b 'TaskA}
                         {:op :assert :r "isa" :a 'Multi :b 'TaskB}
                         (decide-hook "ta" {:class 'TaskA} (fn [_] nil))
                         (decide-hook "tb" {:class 'TaskB} (fn [_] nil))])
        exec-fn (fn [hook _]
                  (case (:name hook)
                    "proj-p" {:decision :discard :reason "proj hook wins"}
                    "class-p" {:decision :accept :reason "class hook"}
                    "global-p" {:decision :discard :reason "global hook"}
                    {:decision :propose :reason "other"}))]
    (testing "1. Projection hook > Class hook > Projection :edit-policy > Global hook"
      (is (= "hook proj-p (declared by sin autor)"
             (:decided-by (hooks/decide d0 {:r "title" :a 'X1 :b "t"} {:execute exec-fn}))))
      (is (= :accept
             (:decision (hooks/decide d0 {:r "title" :a 'X2 :b "t"} {:execute exec-fn}))))
      (is (= "projection p-edit"
             (:decided-by (hooks/decide d0 {:r "title" :a 'X2 :b "t"} {:execute exec-fn}))))
      (is (= "hook global-p (declared by sin autor)"
             (:decided-by (hooks/decide d0 {:r "title" :a 'X3 :b "t"} {:execute exec-fn})))))
    (testing "Conflicting classes on one subject fail safe to `:propose`"
      (is (= :propose
             (:decision (hooks/decide d0 {:r "title" :a 'Multi :b "t"} {:execute exec-fn})))))))

(deftest sdk-scoped-policy-contribute-and-allow-direct-guard
  (let [root (ktu/temp-dir "kimun-policy-scope-")]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "tasks"))
    (spit (str (fs/path root "kimun" "model.clj"))
          (str "(ns demo.tasks\n"
               "  (:require [vocab.rdf :as rdf]\n"
               "            [vocab.rdfs :as rdfs]\n"
               "            [vocab.sh :as sh]))\n"
               "(relation isa \"Binds entity A to class B.\")\n"
               "(relation title \"Title\" {:kind :datatype})\n"
               "(rdf/type demo.tasks/TaskDoc rdfs/Class)\n"
               "(sh/NodeShape demo.tasks/TaskShape\n"
               "  {sh/targetClass demo.tasks/TaskDoc\n"
               "   sh/property [{sh/path demo.tasks/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})\n"
               "(def-projection task-card \"Task card\"\n"
               "  {:class demo.tasks/TaskDoc :shape demo.tasks/TaskShape :template \"# ⸢rev•title⸥\\n\"\n"
               "   :fields {\"demo.tasks/title\" {:placement :title :key \"title\"}}\n"
               "   :edit-policy {:decision :accept :reason \"auto-accept task cards\" :allow-direct? false}})\n"
               "(def-hook note-policy \"Discard NoteDoc contributions\"\n"
               "  {:on #{:contribution} :effect :decide :scope :calculate :class \"NoteDoc\"\n"
               "   :run (fn [_] {:decision :discard :reason \"notes ignored\"})})\n"
               "(isa T1 demo.tasks/TaskDoc)\n"
               "(isa N1 NoteDoc)\n"))
    (let [{:keys [session]} (project-session/open-project-session root {:sdk test-sdk :memory true})]
      (try
        (testing "SDK `policy-for`, `projection-rules`, and `contribute!` honor `:edit-policy` and `:class` hooks"
          (let [pf (:value (session/eval! session "(policy-for {:a 'T1})"))
                rules (:value (session/eval! session "(projection-rules \"task-card\")"))
                c1 (:value (session/eval! session "(contribute! {:r \"demo.tasks/title\" :a 'T1 :b \"Fix bug\" :by \"llm 1\" :why \"w\"})"))
                c2 (:value (session/eval! session "(contribute! {:r \"demo.tasks/title\" :a 'N1 :b \"Noise\" :by \"llm 1\" :why \"w\"})"))]
            (is (= :projection-policy (:kind pf)))
            (is (= {:decision :accept :reason "auto-accept task cards" :allow-direct? false}
                   (:edit-policy rules)))
            (is (= :accept (:decision c1)))
            (is (= :discard (:decision c2)))))

        (testing "`write-projection!` rejects direct write when `:allow-direct? false`, unless `:force? true`"
          (is (= :projection/policy-denied
                 (try
                   (session/eval! session "(write-projection! \"tasks/t1.md\" {\"title\" \"Blocked\"} {:projection \"task-card\"})")
                   nil
                   (catch clojure.lang.ExceptionInfo e (:type (ex-data e))))))
          (let [forced (:value (session/eval! session "(write-projection! \"tasks/t1.md\" {\"title\" \"Allowed\"} {:projection \"task-card\" :force? true})"))]
            (is (= "tasks/t1.md" (:path forced)))
            (is (fs/regular-file? (fs/path root "tasks" "t1.md")))))
        (finally
          (session/close! session))))))
