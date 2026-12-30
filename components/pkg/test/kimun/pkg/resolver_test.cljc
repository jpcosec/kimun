(ns kimun.pkg.resolver-test
  "Unit and integration tests for `kimun.pkg.resolver`: strict `1 -> 2 -> 3 -> 4`
   topological ordering, ring monotonicity violations, Ring 2-4 cycle rejection,
   mutual Ring 1 vocabulary SCCs, 3-origin discovery, `kimun.lock.edn`, entry hash
   verification, and live repository verification."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.pkg.resolver :as resolver]
            [kimun.test-util.interface :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- pkg-r1 [sym deps]
  {:id sym
   :ring 1
   :version "1.0.0"
   :default-prefix (name sym)
   :iri (str "https://example.org/" (namespace sym) "/" (name sym) "#")
   :requires (into {} (map (fn [d] [d "1.0.0"]) deps))
   :provides {:ontologies [sym]}})

(defn- pkg-r [ring sym deps]
  {:id sym
   :ring ring
   :version "1.0.0"
   :requires (into {} (map (fn [d] [d "1.0.0"]) deps))})

(deftest strict-ring-topological-load-order
  (testing "Loads Ring 1 -> Ring 2 -> Ring 3 -> Ring 4 respecting intra-ring deps"
    (let [manifests [(pkg-r 4 'app/cli ['app/views])
                     (pkg-r 3 'app/views ['app/docs 'app/index])
                     (pkg-r 3 'app/docs ['app/onto])
                     (pkg-r 2 'app/index ['app/onto])
                     (pkg-r1 'app/onto ['app/base])
                     (pkg-r1 'app/base [])]
          res (resolver/resolve-packages manifests)]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= ['app/base 'app/onto 'app/index 'app/docs 'app/views 'app/cli]
             (mapv :id (:order res))))
      (is (= ['app/base 'app/onto] (mapv :id (get-in res [:by-ring 1]))))
      (is (= ['app/index] (mapv :id (get-in res [:by-ring 2]))))
      (is (= ['app/docs 'app/views] (mapv :id (get-in res [:by-ring 3]))))
      (is (= ['app/cli] (mapv :id (get-in res [:by-ring 4])))))))

(deftest ring-monotonicity-violations
  (testing "Lower ring depending on higher ring fails with :pkg/ring-violation"
    (let [res1 (resolver/resolve-packages [(pkg-r1 'a/onto ['a/proj])
                                           (pkg-r 3 'a/proj [])])
          res2 (resolver/resolve-packages [(pkg-r 2 'a/eng ['a/cli])
                                           (pkg-r 4 'a/cli [])])]
      (is (false? (:ok res1)))
      (is (= :pkg/ring-violation (:code (first (:findings res1)))))
      (is (false? (:ok res2)))
      (is (= :pkg/ring-violation (:code (first (:findings res2))))))))

(deftest cycles-vs-mutual-ring1
  (testing "Cycles in Ring 2..4 and self-loops fail with :pkg/cycle"
    (let [r3-cycle (resolver/resolve-packages [(pkg-r 3 'c/a ['c/b])
                                               (pkg-r 3 'c/b ['c/a])])
          self-loop (resolver/resolve-packages [(pkg-r1 'c/self ['c/self])])]
      (is (false? (:ok r3-cycle)))
      (is (some #(= :pkg/cycle (:code %)) (:findings r3-cycle)))
      (is (false? (:ok self-loop)))
      (is (some #(= :pkg/cycle (:code %)) (:findings self-loop)))))

  (testing "Mutual Ring 1 vocab SCC (dc <-> dcterms) is permitted and recorded"
    (let [res (resolver/resolve-packages [(pkg-r1 'vocab/dc ['vocab/dcterms])
                                          (pkg-r1 'vocab/dcterms ['vocab/dc])
                                          (pkg-r 3 'app/docs ['vocab/dcterms])])]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= [['vocab/dc 'vocab/dcterms]] (:mutual-ring1 res)))
      (is (= ['vocab/dc 'vocab/dcterms 'app/docs] (mapv :id (:order res)))))))

(deftest duplicate-and-missing-dependency-detected
  (let [dup (resolver/resolve-packages [(pkg-r1 'a/x []) (pkg-r1 'a/x [])])
        miss (resolver/resolve-packages [(pkg-r 3 'a/y ['a/nonexistent])])]
    (is (some #(= :pkg/duplicate-id (:code %)) (:findings dup)))
    (is (some #(= :pkg/missing-dependency (:code %)) (:findings miss)))))

(deftest project-discovery-lock-and-entry-hashes
  (let [root (ktu/temp-dir "kimun-pkg-proj-")
        ext (ktu/temp-dir "kimun-pkg-ext-")
        onto-dir (fs/path root "kimun" "packages" "demo-onto")
        docs-dir (fs/path root "kimun" "packages" "demo-docs")
        ext-dir (fs/path ext "ext-view")]
    (fs/create-dirs onto-dir)
    (fs/create-dirs docs-dir)
    (fs/create-dirs ext-dir)
    (let [onto-clj "(ns demo.onto {:iri \"https://example.org/demo#\"})\n"
          onto-sha (host/sha256-str onto-clj)
          ext-sha (apply str (repeat 64 "b"))]
      (spit (str (fs/path onto-dir "onto.clj")) onto-clj)
      (spit (str (fs/path onto-dir "pkg.edn"))
            (pr-str {:id 'demo/onto
                     :ring 1
                     :version "0.1.0"
                     :default-prefix "demo"
                     :iri "https://example.org/demo#"
                     :entry "onto.clj"
                     :sha256 onto-sha
                     :requires {'vocab/dcterms "1.0.0"}
                     :provides {:ontologies ['demo/onto]}}))
      (spit (str (fs/path docs-dir "pkg.edn"))
            (pr-str {:id 'demo/docs
                     :ring 3
                     :version "0.1.0"
                     :requires {'demo/onto "0.1.0" 'ext/view "0.1.0"}
                     :provides {:projections ['demo/task]}}))
      (spit (str (fs/path ext-dir "pkg.edn"))
            (pr-str {:id 'ext/view
                     :ring 2
                     :version "0.1.0"
                     :sha256 ext-sha
                     :requires {'demo/onto "0.1.0"}
                     :provides {:indexes ['ext/idx]}}))
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'ext/view :path (str ext-dir) :sha256 ext-sha}]))
      (let [ok-res (resolver/check-project (str root))]
        (is (true? (:ok ok-res)) (pr-str (:findings ok-res)))
        (is (= 26 (:checked ok-res)))
        (is (= {:bundled 23 :project 2 :locked 1} (:by-origin ok-res))))

      (testing "modifying entry triggers :pkg/sha256-mismatch"
        (spit (str (fs/path onto-dir "onto.clj")) "; mutated\n" :append true)
        (let [bad-res (resolver/check-project (str root))]
          (is (false? (:ok bad-res)))
          (is (some #(= :pkg/sha256-mismatch (:code %)) (:findings bad-res))))
        ;; restore onto.clj
        (spit (str (fs/path onto-dir "onto.clj")) onto-clj))

      (testing "tampered lock sha256 triggers :pkg/lock-sha256-mismatch"
        (spit (str (fs/path root "kimun.lock.edn"))
              (pr-str [{:id 'ext/view :path (str ext-dir) :sha256 (apply str (repeat 64 "f"))}]))
        (let [bad-lock (resolver/check-project (str root))]
          (is (false? (:ok bad-lock)))
          (is (some #(= :pkg/lock-sha256-mismatch (:code %)) (:findings bad-lock))))))))

(defn- lock-rel-path
  "`dir` as a `kimun.lock.edn` `:path` relative to `root`, with forward slashes: the
   `../`-escaping form a host project uses for a sibling repository."
  [root dir]
  (str/replace (str (fs/normalize (fs/relativize (fs/path root) (fs/path dir)))) "\\" "/"))

(def ^:private plugin-fixtures
  "Minimal external plugin packages, shaped like a real `kimun-plugin-deskops`
   package: `fakeonto` is Ring 1, `fakereaders` is Ring 3 over it."
  (str (fs/path repo "test" "fixtures" "plugins")))

(deftest locked-packages-resolve-by-relative-path-escaping-the-root
  (let [root (ktu/temp-dir "kimun-pkg-rel-")
        onto (fs/path plugin-fixtures "fakeonto")
        readers (fs/path plugin-fixtures "fakereaders")
        onto-rel (lock-rel-path root onto)
        readers-rel (lock-rel-path root readers)]
    (testing "the lock path really escapes the host root"
      (is (str/starts-with? onto-rel "..") (str onto-rel))
      (is (not (fs/starts-with? (fs/normalize (fs/absolutize (fs/path root onto-rel)))
                                (fs/normalize (fs/absolutize root))))
          "the resolved package lives outside the host project"))
    (spit (str (fs/path root "kimun.lock.edn"))
          (pr-str [{:id 'fake/onto :path onto-rel}
                   {:id 'fake/readers :path readers-rel}]))
    (let [res (resolver/check-project (str root))]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= {:bundled 23 :project 0 :locked 2} (:by-origin res))
          "both external packages are discovered from kimun.lock.edn, none from the project"))
    (testing "the Ring 3 package resolves on the Ring 1 one, in ring order"
      (is (= ['fake/onto 'fake/readers]
             (mapv :id (:manifests (resolver/discover-locked (str root))))))
      (is (= ["locked:fake/onto/src/fake/onto.clj" "locked:fake/readers/src/fake/readers.clj"]
             (mapv :rel (resolver/locked-clj-entries (str root))))
          "both entry files are reachable for a session"))
    (testing "an id that does not match its pkg.edn is still a finding"
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'fake/wrong :path onto-rel}]))
      (let [bad (resolver/check-project (str root))]
        (is (false? (:ok bad)))
        (is (some #(= :pkg/lock-id-mismatch (:code %)) (:findings bad)))))
    (testing "a relative path that points nowhere is a finding, not a crash"
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'fake/onto :path "../does-not-exist/onto"}]))
      (let [gone (resolver/check-project (str root))]
        (is (false? (:ok gone)))
        (is (some #(= :pkg/lock-missing (:code %)) (:findings gone)))))))

(deftest the-lint-validates-packages
  (let [root (ktu/temp-dir "kimun-lint-pkg-")
        bad-dir (fs/path root "kimun" "packages" "bad")]
    (fs/create-dirs bad-dir)
    (spit (str (fs/path bad-dir "pkg.edn"))
          (pr-str {:id 'bad/p :ring 1 :version "0.1.0" :provides {:faces ['bad/f]}}))
    (let [{:keys [exit out]} (p/shell {:out :string :err :string :continue true :dir repo}
                                      "bb" (str (fs/path repo "scripts" "check_code.clj")) (str root))]
      (is (= 1 exit) out)
      (is (re-find #"CODE:.*disallowed" out)))))

(deftest live-repository-bundled-vocab-packages-pass
  (let [res (resolver/check-project repo)]
    (is (true? (:ok res)) (pr-str (:findings res)))
    (is (= 32 (:checked res)))
    (is (= {1 28 2 0 3 2 4 2} (:by-ring res)))
    (is (= {:bundled 23 :project 9 :locked 0} (:by-origin res)))
    (is (= [] (:findings res)))))

(deftest deduplicate-identical-manifests-and-detect-incompatible-iri-kind
  (let [sha-a (apply str (repeat 64 "a"))
        sha-b (apply str (repeat 64 "b"))]
    (testing "Identical [:id :iri :sha256] manifests deduplicate without :pkg/duplicate-id"
      (let [m {:id 'vocab/ex :ring 1 :version "1.0.0" :default-prefix "ex"
               :iri "https://example.org/" :sha256 sha-a}
            res (resolver/resolve-packages [m m])]
        (is (= [] (:findings res)))
        (is (= ['vocab/ex] (mapv :id (:order res))))))

    (testing "Same :id with different :sha256 or :iri still fails with :pkg/duplicate-id"
      (let [m1 {:id 'vocab/ex :ring 1 :version "1.0.0" :default-prefix "ex"
                :iri "https://example.org/" :sha256 sha-a}
            m2 (assoc m1 :sha256 sha-b)
            res (resolver/resolve-packages [m1 m2])]
        (is (some #(= :pkg/duplicate-id (:code %)) (:findings res))))))

  (testing "Incompatible :kind fails ONLY on same :iri and same local name, never on shared :default-prefix with distinct :iri"
    (is (= []
           (resolver/check-iri-kind-conflicts
            [{:pkg 'desk/a :default-prefix "desk" :iri "urn:a:" :relations {"link" {:kind :object}}}
             {:pkg 'desk/b :default-prefix "desk" :iri "urn:b:" :relations {"link" {:kind :datatype}}}])))
    (is (= []
           (resolver/check-iri-kind-conflicts
            [{:pkg 'desk/a :iri "urn:same:" :relations {"link" {:kind :object}}}
             {:pkg 'desk/b :iri "urn:same:" :relations {"link" {:kind :property}}}])))
    (let [conflicts (resolver/check-iri-kind-conflicts
                     [{:pkg 'desk/a :iri "urn:same:" :relations {"link" {:kind :object}}}
                      {:pkg 'desk/b :iri "urn:same:" :relations {"link" {:kind :datatype}}}])]
      (is (= 1 (count conflicts)))
      (is (= :pkg/incompatible-kind (:code (first conflicts))))
      (is (= "urn:same:" (:iri (first conflicts))))
      (is (= "link" (:local (first conflicts))))
      (is (= ['desk/a 'desk/b] (:packages (first conflicts)))))))

(deftest locked-package-files-lists-pkg-edn-and-entry-inside-or-outside-the-root
  (let [root (ktu/temp-dir "kimun-pkg-files-")
        ext (ktu/temp-dir "kimun-pkg-files-ext-")
        sha (apply str (repeat 64 "c"))]
    (try
      (spit (str (fs/path ext "pkg.edn"))
            (pr-str {:id 'ext/view :ring 1 :version "0.1.0" :entry "src/view.clj" :sha256 sha}))
      (fs/create-dirs (fs/path ext "src"))
      (spit (str (fs/path ext "src" "view.clj")) "(ns ext.view)\n")
      (spit (str (fs/path root "kimun.lock.edn"))
            (pr-str [{:id 'ext/view :path (str (fs/relativize (fs/path root) (fs/path ext))) :sha256 sha}]))
      (let [files (resolver/locked-package-files (str root))]
        (is (= #{"locked:ext/view/pkg.edn" "locked:ext/view/src/view.clj"}
               (set (map :rel files)))
            "the pkg.edn and the .clj entry of the lock entry, labeled locked:<id>/…")
        (is (every? #(fs/regular-file? (:abs %)) files))
        (is (some #(str/includes? (:abs %) "kimun-pkg-files-ext-") files)
            "the package lives outside the root and its files are absolute"))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))
