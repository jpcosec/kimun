(ns kimun.declaration.tolerant-load-test
  "Tests for Point 7: tolerant loading of broken/duplicate/cyclic `.clj`
   declaration files and missing `:include-files` across `declare/read-project-tolerant`,
   `session/open`, `project-session/open-project-session`, and strict opt-out checks."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.declaration.core :as declare]
            [kimun.session.interface.session :as session]
            [kimun.project-session.interface :as project-session]
            [kimun.test-util.interface :as ktu]))

(deftest read-project-tolerant-isolates-broken-and-dependents
  (let [sources [{:file "kimun/healthy.clj"
                  :text "(ns p.healthy)\n(relation owns \"Owns\")\n(owns team svc)\n"}
                 {:file "kimun/broken.clj"
                  :text "(ns p.broken)\n(relation rel \"Rel\")\n(undeclared-rel a b)\n"}
                 {:file "kimun/dependent.clj"
                  :text "(ns p.dependent (:require [p.broken :refer [rel]]))\n(rel x y)\n"}
                 {:file "kimun/cyc_a.clj"
                  :text "(ns p.cyca (:require [p.cycb]))\n(relation ra \"A\")\n"}
                 {:file "kimun/cyc_b.clj"
                  :text "(ns p.cycb (:require [p.cyca]))\n(relation rb \"B\")\n"}
                 {:file "kimun/syntax_bad.clj"
                  :text "(ns p.syntax)\n(unclosed-paren "}]]
    (testing "Tolerant read keeps healthy file and isolates broken, dependent, cyclic, and syntax-broken files"
      (let [res (declare/read-project-tolerant host/host sources {})]
        (is (= ["kimun/healthy.clj"] (mapv :file (:results res))))
        (is (= #{"kimun/broken.clj" "kimun/dependent.clj" "kimun/cyc_a.clj" "kimun/cyc_b.clj" "kimun/syntax_bad.clj"}
               (:broken-files res)))
        (is (some #(and (= "kimun/dependent.clj" (:file %))
                        (= :declare/blocked-by-dependency (:kind %))
                        (= "p.broken" (:blocked-by %)))
                  (:errors res)))
        (is (some #(and (= :declare/require-cycle (:kind %))
                        (contains? #{"kimun/cyc_a.clj" "kimun/cyc_b.clj"} (:file %)))
                  (:errors res)))))
    (testing "Strict `declare/read-project` still throws on broken input"
      (is (thrown? clojure.lang.ExceptionInfo
                   (declare/read-project host/host sources {}))))))

(deftest session-tolerant-mode-and-missing-includes
  (let [root (ktu/temp-dir "kimun-tolerant-sess-")
        good-inc "extra/good.clj"
        _ (fs/create-dirs (fs/path root "extra"))
        _ (spit (str (fs/path root good-inc))
                "(ns inc.good)\n(relation tag \"Tag\")\n(tag doc alpha)\n")
        sources [{:file "kimun/ok.clj"
                  :text "(ns proj.ok)\n(relation depends-on \"Deps\")\n(depends-on web api)\n"}
                 {:file "kimun/bad.clj"
                  :text "(ns proj.bad)\n(relation r \"R\")\n(missing-fn x y)\n"}
                 {:file "kimun/dep.clj"
                  :text "(ns proj.dep (:require [proj.bad :refer [r]]))\n(r a b)\n"}]]
    (testing "Tolerant session loads healthy source + existing include while recording broken files and missing includes"
      (let [s (session/open {:host host/host
                             :root root
                             :sources sources
                             :include-files [good-inc "extra/missing.clj"]
                             :tolerant? true})]
        (try
          (let [snap (session/snapshot s)
                rels (set (keys (db/relations (:db snap))))
                errs (:declaration-errors snap)]
            (is (contains? rels "proj.ok/depends-on"))
            (is (contains? rels "inc.good/tag"))
            (is (not (contains? rels "proj.bad/r")))
            (is (some #(= :include/missing (:kind %)) errs))
            (is (some #(and (= "kimun/bad.clj" (:file %))) errs))
            (is (some #(and (= "kimun/dep.clj" (:file %))
                            (= "proj.bad" (:blocked-by %)))
                      errs))
            (is (= (count errs) (count (:value (session/eval! s "(declaration-errors)"))))))
          (finally
            (session/close! s)))))

    (testing "Strict session (`:tolerant? false` default) still raises on broken declaration"
      (is (thrown? clojure.lang.ExceptionInfo
                   (session/open {:host host/host :root root :sources sources}))))

    (testing "Strict session raises on missing include when `:tolerant? false`"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"included file not found"
                            (session/open {:host host/host
                                           :root root
                                           :include-files ["extra/missing.clj"]}))))))

(deftest plugins-open-project-session-tolerant-and-strict
  (let [proj (ktu/temp-dir "kimun-tolerant-proj-")]
    (fs/create-dirs (fs/path proj "kimun"))
    (fs/create-dirs (fs/path proj "docs"))
    (spit (str (fs/path proj "docs" "a.md")) "# A\n@SvcOne\n")
    (spit (str (fs/path proj "kimun" "good.clj"))
          (str "(ns good.model)\n"
               "(relation mentions \"Mentions\")\n"
               "(mentions web api)\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [{:keys [path text]}]\n"
               "    (doseq [[_ t] (re-seq #\"@([A-Za-z0-9_-]+)\" text)]\n"
               "      (mentions path (symbol t)))))\n"))
    (spit (str (fs/path proj "kimun" "bad.clj"))
          "(ns bad.model)\n(relation nope \"Bad\")\n(undefined-symbol foo bar)\n")
    (testing "Strict default in `open-project-session` raises on broken declarations"
      (is (thrown? clojure.lang.ExceptionInfo
                   (project-session/open-project-session proj {:memory true}))))
    (testing "`:tolerant? true` loads healthy files and readers while isolating broken file"
      (let [{:keys [session declaration-errors]} (project-session/open-project-session proj {:memory true :tolerant? true})]
        (try
          (let [snap (session/snapshot session)
                rels (set (keys (db/relations (:db snap))))]
            (is (contains? rels "good.model/mentions"))
            (is (not (contains? rels "bad.model/nope")))
            (is (some #(= "kimun/bad.clj" (:file %)) declaration-errors))
            (is (some #(= "docs/a.md" (or (:term (:a %)) (:a %)))
                      (:propositions (:db snap)))))
          (finally
            (session/close! session)))))
    (testing "`kimun eval --tolerant` returns healthy query result and `:declaration-errors` in envelope"
      (let [env (:envelope (command/run ["eval" "--tolerant" "--memory" "--" "(declaration-errors)"] {} (str proj) test-sdk/base))]
        (is (true? (:ok env)) (pr-str env))
        (is (some #(= "kimun/bad.clj" (:file %)) (get-in env [:data :declaration-errors])))
        (is (some #(= "kimun/bad.clj" (:file %)) (get-in env [:data :value])))))))
