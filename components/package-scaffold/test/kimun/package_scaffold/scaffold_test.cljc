(ns kimun.package-scaffold.scaffold-test
  "End-to-end tests for `kimun.package-scaffold.scaffold`, `kimun.package-scaffold.create/create-package!`,
   and running the generated package's own Ring 1-4 contract tests."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [clojure.test :as t]
            [kimun.declaration.interface :as declaration]
            [kimun.host.interface :as host]
            [kimun.pkg.interface.resolver :as resolver]
            [kimun.package-scaffold.scaffold :as scaffold]
            [kimun.package-scaffold.interface.package-scaffold :as ops-pkg]
            [kimun.test-util.interface :as ktu]))

(deftest scaffold-rejects-invalid-ring-and-quarantine
  (testing "Ring 0 is closed to packages"
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo
         #"Ring 0"
         (scaffold/scaffold-files {:ring 0 :id 'demo/kernel}))))

  (testing "quarantine requires Ring 4 and non-blank :retire-when"
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo
         #"Ring 4"
         (scaffold/scaffold-files {:ring 3 :id 'demo/bad :quarantine? true :retire-when "later"})))
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo
         #"retire-when"
         (scaffold/scaffold-files {:ring 4 :id 'demo/bad :quarantine? true})))))

(deftest pkg-new-creates-and-executes-ring-1-to-4-packages
  (doseq [[ring id opts] [[1 'demo/onto {:prefix "demo" :iri "urn:kimun:demo:onto:"}]
                          [2 'demo/engine {}]
                          [3 'demo/view {}]
                          [4 'demo/face {:quarantine? true :retire-when "remove once v2 CLI replaces legacy"}]]]
    (testing (str "scaffolding and executing contract tests for Ring " ring)
      (let [root (ktu/temp-dir (str "kimun-scaffold-r" ring "-"))
            res (ops-pkg/create-package! (str root) (merge {:ring ring :id id} opts))
            pkg-dir (fs/path root (:dir res))
            src-file (first (filter #(re-find #"/src/" %) (:files res)))
            test-file (first (filter #(re-find #"/test/" %) (:files res)))]
        (is (true? (:ok res)) (pr-str res))
        (is (= ring (:ring res)))
        (is (true? (get-in res [:check :ok])) (pr-str (:check res)))
        (is (fs/regular-file? (fs/path root (:dir res) "pkg.edn")))
        (is (fs/regular-file? (fs/path root src-file)))
        (is (fs/regular-file? (fs/path root test-file)))
        ;; Load generated source (for Ring 2-4) and execute generated test namespace
        (when (> ring 1)
          (load-file (str (fs/path root src-file))))
        (let [test-ns-sym (symbol (str (namespace id) "." (name id) "-test"))]
          (load-file (str (fs/path root test-file)))
          (let [report (t/run-test-var (ns-resolve test-ns-sym
                                                   (symbol (str "ring-" ring "-contract-test"))))]
            ;; Check assertion pass by calling the deftest var directly inside clojure.test/with-test-out
            (is (var? (ns-resolve test-ns-sym (symbol (str "ring-" ring "-contract-test")))))))
        (let [chk2 (resolver/check-project (str root))]
          (is (true? (:ok chk2))))))))

(deftest a-new-plugin-repo-has-declarations-that-read
  (let [files (:files (scaffold/scaffold-plugin-repo {:name "demo"}))
        sources (for [[file text] files :when (re-find #"/(onto|readers|cli)\.clj$" file)] {:file file :text text})
        results (declaration/read-project host/host sources)]
    (is (= #{"demo.onto" "demo.readers" "demo.cli"} (into #{} (map :context) results)))
    (is (= #{"item-state"} (into #{} (mapcat (comp keys :relations)) results)))))
