(ns kimun.command.commands.pkg2-test
  "Direct tests of `kimun.command.commands.pkg`: dispatch, `--ring` validation, the ok and
   `:pkg/check-failed` (exit 1) answers of `check`/`list`, and the usage rules and option
   mapping of `new`/`init`. `kimun.package-scaffold.create` is replaced at the boundary."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.pkg :as pkg-cmd]
            [kimun.package-scaffold.interface.package-scaffold :as ops-pkg]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(def ^:private ok-res
  {:ok true :packages [{:id "demo/a" :ring 1}] :by-ring {1 1} :by-origin {"bundled" 1}
   :order ["demo/a"] :findings []})

(def ^:private bad-res
  {:ok false :packages [] :findings [{:kind :pkg/ring-order :message "ring goes down"}]})

(deftest dispatch-answers-missing-and-unknown-subcommands
  (let [e (pkg-cmd/dispatch "nope" [] {} {})]
    (is (= "cli/usage" (get-in e [:error :type])))
    (is (= 6 (:exit e)))
    (is (= ["check" "init" "list" "new"] (get-in e [:error :data :known]))))
  (is (= 6 (:exit (pkg-cmd/dispatch nil [] {} {})))))

(deftest check-and-list-reject-a-bad-ring
  (is (= :cli/usage (err-type #(pkg-cmd/dispatch "check" [] {:ring "5"} {}))))
  (is (= :cli/usage (err-type #(pkg-cmd/dispatch "list" [] {:ring "abc"} {})))))

(deftest check-passes-ring-and-lean-and-maps-the-two-answers
  (let [seen (atom nil)]
    (with-redefs [ops-pkg/check-packages (fn [cwd ring lean?]
                                           (reset! seen [cwd ring lean?])
                                           ok-res)]
      (let [e (pkg-cmd/dispatch "check" [] {:ring "2" :lean true} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "pkg check" (:command e)))
        (is (= ok-res (:data e)))
        (is (= ["/p" 2 true] @seen)))))
  (with-redefs [ops-pkg/check-packages (fn [_ _ _] bad-res)]
    (let [e (pkg-cmd/dispatch "check" [] {} {})]
      (is (false? (:ok e)))
      (is (= "pkg/check-failed" (get-in e [:error :type])))
      (is (= 1 (:exit e)))
      (is (= "1 package violation(s) found" (get-in e [:error :message])))
      (is (= bad-res (get-in e [:error :data]))))))

(deftest list-takes-no-arguments-and-answers-counts-or-findings
  (with-redefs [ops-pkg/check-packages (fn [_ ring _] (is (= 1 ring)) ok-res)]
    (is (= :cli/usage (err-type #(pkg-cmd/dispatch "list" ["extra"] {} {}))))
    (let [e (pkg-cmd/dispatch "list" [] {:ring 1} {})]
      (is (true? (:ok e)))
      (is (= "pkg list" (:command e)))
      (is (= {:count 1 :ring-filter 1 :by-ring {1 1} :by-origin {"bundled" 1}
              :order ["demo/a"] :packages [{:id "demo/a" :ring 1}]}
             (:data e)))))
  (with-redefs [ops-pkg/check-packages (fn [_ _ _] bad-res)]
    (let [e (pkg-cmd/dispatch "list" [] {} {})]
      (is (= "pkg/check-failed" (get-in e [:error :type])))
      (is (= 1 (:exit e))))))

(deftest new-needs-ring-and-one-id-and-passes-its-options
  (let [seen (atom nil)]
    (with-redefs [ops-pkg/create-package! (fn [cwd spec]
                                            (reset! seen [cwd spec])
                                            {:id "demo/x" :ring 1 :files ["a"]})]
      (is (= :cli/usage (err-type #(pkg-cmd/dispatch "new" ["demo/x"] {} {})))
          "--ring is required")
      (is (= :cli/usage (err-type #(pkg-cmd/dispatch "new" [] {:ring "1"} {})))
          "the id is required")
      (is (= :cli/usage (err-type #(pkg-cmd/dispatch "new" ["a" "b"] {:ring "1"} {})))
          "one id, not two")
      (let [e (pkg-cmd/dispatch "new" ["demo/x"] {:ring "1" :dir "d" :prefix "p" :iri "http://i"
                                                  :quarantine true :retire-when "when"
                                                  :overwrite true}
                                 {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "pkg new" (:command e)))
        (is (= {:id "demo/x" :ring 1 :files ["a"]} (:data e)))
        (is (= ["/p" {:ring 1 :id "demo/x" :dir "d" :prefix "p" :iri "http://i"
                      :quarantine? true :retire-when "when" :force? true}]
               @seen))))))

(deftest init-needs-one-name-and-defaults-kind-and-lean
  (let [seen (atom nil)]
    (with-redefs [ops-pkg/init-plugin-repo! (fn [cwd spec]
                                              (reset! seen [cwd spec])
                                              {:root "/p/demo" :files []})]
      (is (= :cli/usage (err-type #(pkg-cmd/dispatch "init" [] {} {}))))
      (is (= :cli/usage (err-type #(pkg-cmd/dispatch "init" ["a" "b"] {} {}))))
      (let [e (pkg-cmd/dispatch "init" ["demo"] {} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "pkg init" (:command e)))
        (is (= {:root "/p/demo" :files []} (:data e)))
        (is (= ["/p" {:name "demo" :kind :clj :dir nil :lean? true :force? false}] @seen)))
      (pkg-cmd/dispatch "init" ["demo"] {:kind "ui" :dir "d" :no-lean true :overwrite true}
                         {:cwd "/p"})
      (is (= {:name "demo" :kind "ui" :dir "d" :lean? false :force? true} (second @seen))))))
