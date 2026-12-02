(ns kimun.face.cli.pkg-test
  "CLI and SDK tests for `kimun pkg check`, `kimun pkg list`, and `(pkg-check)`."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.test-util :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(deftest cli-pkg-check-and-list-on-repo
  (let [chk (run-cli repo "pkg" "check")]
    (is (true? (:ok chk)) (pr-str chk))
    (is (= 19 (get-in chk [:data :checked])))
    (is (= [] (get-in chk [:data :findings]))))

  (let [lst (run-cli repo "pkg" "list" "--ring" "1")]
    (is (true? (:ok lst)) (pr-str lst))
    (is (= 19 (get-in lst [:data :count])))
    (is (= 1 (get-in lst [:data :ring-filter]))))

  (let [empty-r3 (run-cli repo "pkg" "list" "--ring" "3")]
    (is (true? (:ok empty-r3)) (pr-str empty-r3))
    (is (= 0 (get-in empty-r3 [:data :count]))))

  (let [bad-flag (run-cli repo "pkg" "check" "--ring" "0")]
    (is (false? (:ok bad-flag)))
    (is (= "cli/usage" (get-in bad-flag [:error :type])))))

(deftest cli-pkg-check-fails-on-ring-violation
  (let [dir (ktu/temp-dir "kimun-pkg-cli-fail-")
        r1-dir (fs/path dir "kimun" "packages" "bad-r1")
        r3-dir (fs/path dir "kimun" "packages" "ok-r3")]
    (fs/create-dirs r1-dir)
    (fs/create-dirs r3-dir)
    (spit (str (fs/path r3-dir "pkg.edn"))
          (pr-str {:id 'demo/proj :ring 3 :version "0.1.0"}))
    (spit (str (fs/path r1-dir "pkg.edn"))
          (pr-str {:id 'demo/onto
                   :ring 1
                   :version "0.1.0"
                   :default-prefix "demo"
                   :iri "https://example.org/demo#"
                   :requires {'demo/proj "0.1.0"}}))
    (let [chk (run-cli dir "pkg" "check")]
      (is (false? (:ok chk)))
      (is (= "pkg/check-failed" (get-in chk [:error :type])))
      (is (some #(= :pkg/ring-violation (:code %))
                (get-in chk [:error :data :findings]))))))

(deftest sdk-pkg-check-eval
  (testing "`(pkg-check)` works in read-only eval"
    (let [res (run-cli repo "eval" "--read-only" "--memory" "--" "(pkg-check)")]
      (is (true? (:ok res)) (pr-str res))
      (is (true? (get-in res [:data :value :ok])))
      (is (= 19 (get-in res [:data :value :checked]))))))

(deftest cli-pkg-new-end-to-end
  (let [dir (ktu/temp-dir "kimun-pkg-new-cli-")
        r1 (run-cli dir "pkg" "new" "--ring" "1" "acme/onto" "--prefix" "acme" "--iri" "urn:kimun:acme:onto:")
        r3 (run-cli dir "pkg" "new" "--ring" "3" "acme/docs")
        r4 (run-cli dir "pkg" "new" "--ring" "4" "acme/migrate" "--quarantine" "--retire-when" "drop after cutover")
        chk (run-cli dir "pkg" "check")
        lst (run-cli dir "pkg" "list")
        bad (run-cli dir "pkg" "new" "--ring" "0" "acme/core")]
    (is (true? (:ok r1)) (pr-str r1))
    (is (true? (:ok r3)) (pr-str r3))
    (is (true? (:ok r4)) (pr-str r4))
    (is (true? (:ok chk)) (pr-str chk))
    (is (= 22 (get-in chk [:data :checked])))
    (is (= [] (get-in chk [:data :findings])))
    (is (true? (:ok lst)))
    (is (false? (:ok bad)))))
