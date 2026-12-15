(ns kimun.lib.declare.reading-cache-test
  "Unit and git-backed integration tests for `kimun.lib.declare.reading-cache`,
   `kimun.kernel.ports.git/blob-hashes`, and `:cache` support in
   `kimun.lib.declare.reading/run`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.default :as host]
            [kimun.ports.interface.git :as git]
            [kimun.lib.declare.declare :as declare]
            [kimun.lib.declare.reading :as reading]
            [kimun.lib.declare.reading-cache :as reading-cache]
            [kimun.test-util :as ktu]))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(def ^:private base-decl
  "(ns desk.r)
(relation isa \"A is a B.\")
(reading (files \"docs/*.md\")
  (fn [doc]
    (isa (symbol (get (:front doc) \"id\"))
         (symbol (or (get (:front doc) \"kind\") \"Doc\")))))")

(defn- setup-repo! []
  (let [root (str (ktu/temp-dir "kimun-rcache-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "kimun" "r.clj")) base-decl)
    (spit (str (fs/path root "docs" "a.md")) "---\nid: doc-a\nkind: Note\n---\n# A\n")
    (spit (str (fs/path root "docs" "b.md")) "---\nid: doc-b\nkind: Spec\n---\n# B\n")
    (git! root "init" "-q")
    (git! root "config" "user.email" "t@e")
    (git! root "config" "user.name" "tester")
    (git! root "add" "-A")
    (git! root "commit" "-qm" "init")
    root))

(defn- canonical-emitted [out]
  (mapv #(select-keys % [:id :r :a :b :context :source]) (:emitted out)))

(deftest cold-warm-dirty-and-decl-invalidation
  (let [root (setup-repo!)]
    (try
      (testing "storeless project (no .kimun/) does not create .kimun/ on read"
        (let [sources [{:file "kimun/r.clj" :text base-decl}]
              rs (declare/readers (declare/read-project host/host sources {}))
              rc (reading-cache/open-cache root sources)
              out (reading/run rs ["docs/a.md" "docs/b.md"]
                               {:read-now #(slurp (str (fs/path root %)))
                                :cache (:cache-opt rc)})]
          (is (false? ((:flush! rc))))
          (is (not (fs/exists? (fs/path root ".kimun"))))))

      (testing "with .kimun/ present, cold run persists and warm run skips read-now completely"
        (fs/create-dirs (fs/path root ".kimun"))
        (let [sources [{:file "kimun/r.clj" :text base-decl}]
              rs (declare/readers (declare/read-project host/host sources {}))
              paths ["docs/a.md" "docs/b.md"]
              uncached (reading/run rs paths {:read-now #(slurp (str (fs/path root %)))})
              opened1 (atom [])
              rc1 (reading-cache/open-cache root sources)
              cold (reading/run rs paths {:read-now (fn [p] (swap! opened1 conj p) (slurp (str (fs/path root p))))
                                          :cache (:cache-opt rc1)})]
          (is (true? ((:flush! rc1))))
          (is (fs/regular-file? (fs/path root ".kimun" "reading-cache" "v2.edn.gz")))
          (is (= paths @opened1))
          (is (= (canonical-emitted uncached) (canonical-emitted cold)))
          (is (= [{:cache-hits 0 :cache-misses 2}]
                 (map #(select-keys % [:cache-hits :cache-misses]) (:readings cold))))

          (let [opened2 (atom [])
                rc2 (reading-cache/open-cache root sources)
                warm (reading/run rs paths {:read-now (fn [p] (swap! opened2 conj p) (slurp (str (fs/path root p))))
                                            :cache (:cache-opt rc2)})]
            (is (false? ((:flush! rc2))) "no new misses to persist")
            (is (= [] @opened2) "cached files were never read or parsed")
            (is (= (canonical-emitted uncached) (canonical-emitted warm)))
            (is (= [{:cache-hits 2 :cache-misses 0}]
                   (map #(select-keys % [:cache-hits :cache-misses]) (:readings warm)))))))

      (testing "dirty tracked file bypasses blob-hash cache while clean siblings still hit"
        (spit (str (fs/path root "docs" "a.md")) "---\nid: doc-a-edited\nkind: Note\n---\n# A2\n")
        (let [sources [{:file "kimun/r.clj" :text base-decl}]
              rs (declare/readers (declare/read-project host/host sources {}))
              opened (atom [])
              rc (reading-cache/open-cache root sources)
              out (reading/run rs ["docs/a.md" "docs/b.md"]
                               {:read-now (fn [p] (swap! opened conj p) (slurp (str (fs/path root p))))
                                :cache (:cache-opt rc)})]
          (is (= ["docs/a.md"] @opened) "only the dirty file is re-read")
          (is (= ["doc-a-edited" "doc-b"] (mapv #(get-in % [:a :term]) (:emitted out))))
          (is (= [{:cache-hits 1 :cache-misses 1}]
                 (map #(select-keys % [:cache-hits :cache-misses]) (:readings out))))
          (git! root "checkout" "--" "docs/a.md")))

      (testing "editing declaration text invalidates reader signature"
        (let [new-decl (str/replace base-decl "\"Doc\"" "\"UpdatedDoc\"")]
          (spit (str (fs/path root "kimun" "r.clj")) new-decl)
          (let [sources [{:file "kimun/r.clj" :text new-decl}]
                rs (declare/readers (declare/read-project host/host sources {}))
                opened (atom [])
                rc (reading-cache/open-cache root sources)
                out (reading/run rs ["docs/a.md" "docs/b.md"]
                                 {:read-now (fn [p] (swap! opened conj p) (slurp (str (fs/path root p))))
                                  :cache (:cache-opt rc)})]
            (is (= ["docs/a.md" "docs/b.md"] @opened))
            (is (= [{:cache-hits 0 :cache-misses 2}]
                   (map #(select-keys % [:cache-hits :cache-misses]) (:readings out))))
            (git! root "checkout" "--" "kimun/r.clj"))))

      (testing "corrupt cache file and KIMUN_NO_READING_CACHE=1 degrade safely"
        (let [cache-path (fs/path root ".kimun" "reading-cache" "v2.edn.gz")]
          (spit (str cache-path) "not-gzip-bytes")
          (let [sources [{:file "kimun/r.clj" :text base-decl}]
                rs (declare/readers (declare/read-project host/host sources {}))
                rc-corrupt (reading-cache/open-cache root sources)
                out-corrupt (reading/run rs ["docs/a.md" "docs/b.md"]
                                         {:read-now #(slurp (str (fs/path root %)))
                                          :cache (:cache-opt rc-corrupt)})]
            (is (empty? (:errors out-corrupt)))
            (is (= 2 (count (:emitted out-corrupt)))))
          (let [sources [{:file "kimun/r.clj" :text base-decl}]
                rc-disabled (reading-cache/open-cache root sources {:env {"KIMUN_NO_READING_CACHE" "1"}})]
            (is (nil? (:cache-opt rc-disabled))))))

      (testing "path-sensitive readers remain exact across identical-content siblings"
        (let [path-decl "(ns desk.p)\n(relation named \"A named B.\")\n(reading (files \"docs/*.md\") (fn [doc] (named (symbol (:path doc)) File)))"
              sources [{:file "kimun/p.clj" :text path-decl}]
              same-dir (str (ktu/temp-dir "kimun-rcache-same-"))]
          (try
            (fs/create-dirs (fs/path same-dir "kimun"))
            (fs/create-dirs (fs/path same-dir "docs"))
            (fs/create-dirs (fs/path same-dir ".kimun"))
            (spit (str (fs/path same-dir "kimun" "p.clj")) path-decl)
            (spit (str (fs/path same-dir "docs" "x.md")) "same content\n")
            (spit (str (fs/path same-dir "docs" "y.md")) "same content\n")
            (git! same-dir "init" "-q")
            (git! same-dir "config" "user.email" "t@e")
            (git! same-dir "config" "user.name" "tester")
            (git! same-dir "add" "-A")
            (git! same-dir "commit" "-qm" "init")
            (let [rs (declare/readers (declare/read-project host/host sources {}))
                  rc1 (reading-cache/open-cache same-dir sources)
                  cold (reading/run rs ["docs/x.md" "docs/y.md"]
                                    {:read-now #(slurp (str (fs/path same-dir %)))
                                     :cache (:cache-opt rc1)})]
              (is (true? ((:flush! rc1))))
              (let [rc2 (reading-cache/open-cache same-dir sources)
                    warm (reading/run rs ["docs/x.md" "docs/y.md"]
                                      {:read-now #(slurp (str (fs/path same-dir %)))
                                       :cache (:cache-opt rc2)})]
                (is (= ["docs/x.md" "docs/y.md"] (mapv #(get-in % [:a :term]) (:emitted warm))))
                (is (= ["docs/x.md" "docs/y.md"] (mapv #(get-in % [:source :path]) (:emitted warm))))))
            (finally
              (fs/delete-tree same-dir)))))

      (testing "per-context reader cache ignores unrelated declaration changes and supports content-hash"
        (let [r2 "(ns desk.other)\n(relation tag \"A tag B.\")\n(tag p q)"
              sources1 [{:file "kimun/r.clj" :text base-decl} {:file "kimun/other.clj" :text r2}]
              sources2 [{:file "kimun/r.clj" :text base-decl} {:file "kimun/other.clj" :text (str r2 "\n(tag p r)")}]
              mem (atom {})
              rs1 (declare/readers (declare/read-project host/host sources1 {}))
              rc1 (reading-cache/open-cache root sources1 {:mem-cache mem})
              out1 (reading/run rs1 ["docs/a.md" "docs/b.md"]
                                {:read-now #(slurp (str (fs/path root %)))
                                 :cache (:cache-opt rc1)})]
          (is (= [{:cache-hits 0 :cache-misses 2}]
                 (map #(select-keys % [:cache-hits :cache-misses]) (:readings out1))))
          (let [opened (atom [])
                rs2 (declare/readers (declare/read-project host/host sources2 {}))
                rc2 (reading-cache/open-cache root sources2 {:mem-cache mem})
                out2 (reading/run rs2 ["docs/a.md" "docs/b.md"]
                                  {:read-now (fn [p] (swap! opened conj p) (slurp (str (fs/path root p))))
                                   :cache (:cache-opt rc2)})]
            (is (= [] @opened) "unrelated kimun/other.clj change keeps desk.r reader cached")
            (is (= [{:cache-hits 2 :cache-misses 0}]
                   (map #(select-keys % [:cache-hits :cache-misses]) (:readings out2))))))

      (testing "v2 packing preserves exact propositions while omitting :id, and flush! prunes excess stale entries"
        (let [cf (fs/path root ".kimun" "reading-cache" "prune-test.edn.gz")
              stale-entries (into {}
                                  (for [i (range 6)]
                                    [[(str "old-r-" i) (str "docs/stale-" i ".md") (str "deadsha-" i)]
                                     {:emitted [{:r "desk.r/isa"
                                                 :a {:term (str "doc-" i)}
                                                 :b {:term "Doc"}
                                                 :context "desk.r"
                                                 :at {:file "kimun/r.clj" :line 3}
                                                 :id (str "fake-id-" i)
                                                 :how :observed
                                                 :by "reading kimun/r.clj:3"
                                                 :source {:path (str "docs/stale-" i ".md")}}]}]))]
          (reading-cache/save-entries! cf stale-entries)
          (let [loaded-all (reading-cache/load-entries cf)]
            (is (= 6 (count loaded-all))))
          (let [sources [{:file "kimun/r.clj" :text base-decl}]
                rs (declare/readers (declare/read-project host/host sources {}))
                rc (reading-cache/open-cache root sources {:cache-file cf :write? true :max-stale 2})
                out (reading/run rs ["docs/a.md" "docs/b.md"]
                                 {:read-now #(slurp (str (fs/path root %)))
                                  :cache (:cache-opt rc)})]
            (is (true? ((:flush! rc))))
            (let [after-prune (reading-cache/load-entries cf)]
              (is (= 4 (count after-prune)) "keeps 2 touched active entries + max 2 stale entries")
              (is (= 0 (count (:errors out)))))))))
      (finally
        (fs/delete-tree root)))))
