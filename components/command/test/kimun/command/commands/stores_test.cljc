(ns kimun.command.commands.stores-test
  "Direct tests of `kimun.face.cli.commands.stores`: dispatch, seen/changed validation and
   delegation, and the health verdict from certainty + anchors."
  (:require [clojure.test :refer [deftest is]]
            [kimun.command.commands.stores :as stores-cmd]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.seen.interface :as ops-stores]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-rejects-unknown-subcommands-and-lists-the-five
  (let [e (stores-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type]))))
  (is (= #{"seen" "changed" "sense" "health" "heartbeat"}
         (set (keys stores-cmd/commands)))))

(deftest seen-reads-or-sets-the-pointer-and-checks-arguments
  (let [seen-call (atom nil)]
    (with-redefs [project-session/project-root identity
                  ops-stores/seen-dir (fn [_ _ _] "/seen")
                  ops-stores/pointer (fn [root sdir] (reset! seen-call [:pointer root sdir])
                                       {:commit "abc" :head "abc" :behind false})
                  ops-stores/set-pointer! (fn [root sdir target] (reset! seen-call [:set root sdir target])
                                            {:previous "old" :commit target :head target :behind false})]
      (let [e (stores-cmd/dispatch "seen" [] {} {:cwd "/p" :env {}})]
        (is (true? (:ok e)))
        (is (= "stores seen" (:command e)))
        (is (= [:pointer "/p" "/seen"] @seen-call))
        (is (= {:commit "abc" :head "abc" :behind false} (:data e))))
      (let [e (stores-cmd/dispatch "seen" [] {:set ["def"]} {:cwd "/p" :env {}})]
        (is (= [:set "/p" "/seen" "def"] @seen-call))
        (is (= "def" (get-in e [:data :commit]))))
      (is (= :cli/usage (err-type #(stores-cmd/dispatch "seen" ["extra"] {} {:cwd "/p" :env {}}))))
      (is (= :cli/usage (err-type #(stores-cmd/dispatch "seen" [] {:set ["a" "b"]} {:cwd "/p" :env {}})))))))

(deftest changed-passes-the-since-and-rejects-a-bad-one
  (let [call (atom nil)]
    (with-redefs [project-session/project-root identity
                  ops-stores/seen-dir (fn [_ _ _] "/seen")
                  ops-stores/changed-data (fn [_ root sdir since] (reset! call [root sdir since])
                                            {:since since :files []})]
      (let [e (stores-cmd/dispatch "changed" [] {:since "HEAD~1"} {:cwd "/p" :env {}})]
        (is (true? (:ok e)))
        (is (= "stores changed" (:command e)))
        (is (= ["/p" "/seen" "HEAD~1"] @call))
        (is (= {:since "HEAD~1" :files []} (:data e))))
      (is (= :cli/usage (err-type #(stores-cmd/dispatch "changed" [] {:since 42} {:cwd "/p" :env {}})))))))

(defn- with-health
  "Runs `(f)` with a project whose session answers `cert` and `ancs`, with the documents
   of `rows` unread."
  [cert ancs rows f]
  (with-redefs [project-session/project-root identity
                project-session/with-project-session (fn [_ _ g] (g {:session :s}))
                project-session/projection-problems (fn [_] [{:path "field.md" :field "priority"}])
                session/remembered (fn [_] {:reading-rows rows})
                session/eval! (fn [_ form] {:value (if (= '(certainty) form) cert ancs)})]
    (f)))

(deftest health-verdict-from-certainty-anchors-and-unread-documents
  (with-health {:a :moved :b :loose :c :ok} [{:ref "x" :status :stale} {:ref "a" :status :moved}] []
    (fn []
      (let [e (stores-cmd/dispatch "health" [] {} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "stores health" (:command e)))
        (is (= {:verdict "needs-human" :status "needs-human"
                :moved [:a] :loose [:b] :missing ["a" "x"] :unreadable 0} (:data e))))))
  (with-health {:b :loose :c :ok} [{:ref "c" :status :resolved}] []
    #(let [e (stores-cmd/health [] {} {:cwd "/p"})]
       (is (= "degraded" (get-in e [:data :verdict])))
       (is (= [:b] (get-in e [:data :loose])))))
  (with-health {:c :ok} [{:ref "c" :status :resolved}] []
    #(is (= "ok" (get-in (stores-cmd/health [] {} {:cwd "/p"}) [:data :verdict]))))
  (with-health {:c :ok} [] [{:path "a.md"} {:path "a.md"} {:path "b.md"}]
    #(let [data (:data (stores-cmd/health [] {} {:cwd "/p"}))]
       (is (= "degraded" (:verdict data)))
       (is (= 2 (:unreadable data))))))

(deftest ingest-is-an-unknown-subcommand
  (is (= "cli/usage" (get-in (stores-cmd/dispatch "ingest" [] {} {:cwd "/p"}) [:error :type]))))
