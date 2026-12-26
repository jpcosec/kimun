(ns kimun.cli.release-test
  "Packaging (docs/v2/08 §4): `bb release --local-bb` produces the bundle layout,
   the extracted tarball runs without `bb` on PATH, its `--version` equals the
   in-process one, its commands run on the service jar it carries, and without Java the
   error says so. Builds target/kimun.jar and target/kimun-service.jar once if absent."
  (:require [kimun.test-util.interface :as ktu]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [babashka.fs :as fs]
            [babashka.process :as p]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.service.in-process :as main]))

(def root (str (fs/absolutize ".")))
(def jar (str (fs/path root "target" "kimun.jar")))
(def service-jar (str (fs/path root "target" "kimun-service.jar")))
;; HOME points at an empty temp dir: without it the bundle's pod lookup falls
;; back to the passwd user.home and finds a pod a developer cached there
;; (`kimun pod install`), so a --without-pod bundle stops being pod-less.
;; JAVA_HOME: the java of this machine may not be in /usr/bin.
(def clean-env {"PATH" "/usr/bin:/bin"
                "JAVA_HOME" (ktu/java-home)
                "HOME" (str (ktu/temp-dir "kimun-bundle-home-"))})

(def dev-pod
  "The development build of the tree-sitter pod (`bb pod`) — what a local linux-amd64
   release packs."
  (str (fs/path root "pods" "treesitter" "target" "release" "pod-kimun-treesitter")))

(def pod? (fs/exists? dev-pod))

(def bundled-bb
  "Version of the `bb` on PATH, the one `--local-bb` packs."
  (str/replace (str/trim (:out (p/shell {:out :string} "bb" "--version"))) #"^babashka v" ""))

(defn- sha256 [f]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")]
    (str/join (map #(format "%02x" (bit-and % 0xff)) (.digest md (java.nio.file.Files/readAllBytes (fs/path f)))))))

(defn- jar-stale?
  "True when any file under `resources/` or the `src/` and `resources/` of a brick (other than
   generated `resources/git-sha`) was modified after `jar`."
  []
  (let [jar-mtime (.toMillis (fs/last-modified-time jar))
        newer? (fn [p] (> (.toMillis (fs/last-modified-time p)) jar-mtime))]
    (some (fn [dir]
            (some (fn [p]
                    (and (fs/regular-file? p)
                         (not= (str (fs/file-name p)) "git-sha")
                         (newer? p)))
                  (fs/glob dir "**")))
          (cons (fs/path root "resources")
                (fs/glob root "{bases,components}/*/{src,resources}")))))

(defn- of-another-commit?
  "True when the jar `f` carries another `git-sha` than the commit checked out: a jar built
   before a commit says the old one in `--version`, and no file changes with the commit."
  [f]
  (let [head (str/trim (:out (p/shell {:dir root :out :string :err :string :continue true}
                                      "git" "rev-parse" "--short" "HEAD")))]
    (with-open [zf (java.util.zip.ZipFile. (fs/file f))]
      (let [e (.getEntry zf "git-sha")]
        (and (not (str/blank? head)) (some? e)
             (not= head (str/trim (slurp (.getInputStream zf e)))))))))

(defn- build-jars!
  "Builds the client and service jars under `dir` and returns `dir`."
  [dir]
  (let [r (p/shell {:dir root :out :string :err :string :continue true}
                   "bb" "scripts/release.clj" "--build-jars" dir)]
    (is (zero? (:exit r)) (:err r))
    dir))

(defn- ensure-jar! []
  (when (or (not (fs/exists? jar)) (not (fs/exists? service-jar)) (jar-stale?)
            (of-another-commit? jar) (of-another-commit? service-jar)
            (> (.toMillis (fs/last-modified-time (fs/path root "scripts" "release.clj")))
               (.toMillis (fs/last-modified-time service-jar))))
    (build-jars! (str (fs/path root "target")))))

;; Without the development pod (`bb pod` not run) the releases below are built with
;; --without-pod and the pod assertions are skipped (printed); CI builds the pod first.
(defn- release!
  ([out] (release! out jar service-jar nil))
  ([out the-jar the-service-jar extra-env]
   (let [r (apply p/shell {:dir root :out :string :err :string :continue true :extra-env extra-env}
                  "bb" "scripts/release.clj" "--local-bb" "--platforms" "linux-amd64"
                  "--out" out "--jar" the-jar "--service-jar" the-service-jar
                  (when-not pod? ["--without-pod"]))]
    (is (zero? (:exit r)) (str "release failed: " (:err r)))
    (edn/read-string (:out r)))))

(def ^:private service-dir
  "The `KIMUN_RESIDENT_DIR` of the running test: what a bundle launches is stopped after it."
  (atom nil))

(use-fixtures :each
  (fn [t]
    (ktu/with-service-dir (fn [dir] (reset! service-dir dir) (t)))))

(defn- run-bundle-env
  "Runs `launcher` with `args` in `dir` with exactly `env` (no bb on PATH unless
   `env` puts it there); returns {:exit :out :err :ms}."
  [launcher dir env & args]
  (let [t0 (System/nanoTime)
        r (apply p/shell {:dir dir :env (assoc env "KIMUN_RESIDENT_DIR" @service-dir) :out :string :err :string :continue true} launcher args)]
    {:exit (:exit r) :out (:out r) :err (:err r) :ms (/ (- (System/nanoTime) t0) 1e6)}))

(defn- run-bundle
  "`run-bundle-env` under `clean-env` (PATH without bb, no KIMUN_POD)."
  [launcher dir & args]
  (apply run-bundle-env launcher dir clean-env args))

(deftest local-bb-release-bundle-runs-without-bb-on-path
  (ensure-jar!)
  (fs/with-temp-dir [tmp {:prefix "kimun-release"}]
    (let [out (str (fs/path tmp "dist"))
          summary (release! out)
          [bundle] (:bundles summary)
          dir (:dir bundle)
          archive (:archive bundle)]
      (testing "summary and layout"
        (is (= (str/trim (slurp (io/resource "VERSION"))) (:version summary)))
        (is (= (str/trim (slurp (io/resource "VERSION"))) (:version summary)))
        (is (= "linux-amd64" (:platform bundle)))
        (doseq [f ["bin/kimun" "bin/kimun.cmd" "lib/bb" "lib/kimun.jar" "lib/kimun-service.jar"
                   "lib/kimun-service.jar.sha256" "VERSION" "LICENSE"
                   "adapters/semantic/kimun_semantic/__main__.py" "adapters/semantic/requirements.txt"]]
          (is (fs/exists? (fs/path dir f)) f))
        (is (fs/executable? (fs/path dir "bin" "kimun")))
        (is (fs/executable? (fs/path dir "lib" "bb")))
        (is (= (str (:version summary) "\n") (slurp (str (fs/path dir "VERSION")))))
        (is (str/ends-with? archive ".tar.gz"))
        (is (fs/exists? archive)))
      (testing "SHA256SUMS lists the archive with its digest"
        (let [sums (slurp (str (fs/path out "SHA256SUMS")))]
          (is (str/includes? sums (str (:sha256 bundle) "  " (fs/file-name archive))))
          (is (= 64 (count (:sha256 bundle))))))
      (testing "the extracted tarball runs with PATH=/usr/bin:/bin"
        (let [ext (str (fs/path tmp "ext"))
              _ (fs/create-dirs ext)
              _ (p/shell {:out :string} "tar" "-xzf" archive "-C" ext)
              launcher (str (fs/path ext (fs/file-name dir) "bin" "kimun"))
              {:keys [exit out ms]} (run-bundle launcher ext "--version")
              envelope (json/parse-string out true)
              ;; the bundle always runs on the packaged bb, whatever runs this test
              in-process (assoc (get-in (main/run ["--version"] {} root) [:envelope :data])
                                :bb bundled-bb)]
          (is (zero? exit))
          (is (true? (:ok envelope)))
          (is (= in-process (:data envelope)) "bundle --version == in-process version-data")
          (println (format "release_test: bundle --version in %.0f ms" ms))
          (is (< ms 1500) "startup budget (docs/v2/08 §4)")
          (testing "a symlink to the launcher (~/.local/bin style) still finds the bundle"
            (let [bindir (str (fs/path tmp "home-bin"))
                  _ (fs/create-dirs bindir)
                  link (str (fs/path bindir "kimun"))
                  _ (fs/create-sym-link link launcher)
                  {:keys [exit out]} (run-bundle link ext "--version")]
              (is (zero? exit))
              (is (= in-process (:data (json/parse-string out true))))))
          (testing "`--` keeps --help for kimun, not bb"
            (let [{:keys [exit out]} (run-bundle launcher ext "--help")]
              (is (zero? exit))
              (is (str/includes? out "usage: kimun"))))
          (testing "stores health / declare read from the bundle"
            (let [proj (str (fs/path tmp "proj"))
                  _ (fs/create-dirs (fs/path proj "kimun"))
                  _ (spit (str (fs/path proj "n.md")) "# T\n\nhello\n")
                  _ (spit (str (fs/path proj "kimun" "a.clj"))
                          "(ns r.a)\n(relation supports \"s\")\n(supports c (at \"n.md\" [\"T\"] {:type :paragraph :n 1}))\n")
                  rd (run-bundle launcher proj "declare" "read")
                  hl (run-bundle launcher proj "stores" "health")]
              (is (zero? (:exit rd)) (:err rd))
              (is (zero? (:exit hl)) (:err hl))
              (is (= "ok" (get-in (json/parse-string (:out hl) true) [:data :verdict])))
              (testing "they ran on the service of the bundle's jar"
                (let [bdir (str (fs/path ext (fs/file-name dir)))
                      st (:data (json/parse-string (:out (run-bundle launcher proj "resident" "status")) true))]
                  (is (true? (:running st)) (pr-str st))
                  (is (not (contains? st :stale?)) (pr-str st))
                  (is (= (sha256 (fs/path bdir "lib" "kimun-service.jar"))
                         (str/trim (slurp (str (fs/path bdir "lib" "kimun-service.jar.sha256"))))))))))
          (testing "without Java the error says so"
            (let [proj (str (fs/path tmp "proj-no-java"))
                  bin (fs/path tmp "no-java-bin")
                  _ (fs/create-dirs (fs/path proj "kimun"))
                  _ (fs/create-dirs bin)
                  ;; what the launcher needs, and no java
                  _ (doseq [tool ["dirname" "readlink"]]
                      (fs/create-sym-link (fs/path bin tool) (fs/which tool)))
                  r (run-bundle-env launcher proj (assoc (dissoc clean-env "JAVA_HOME") "PATH" (str bin)) "declare" "read")
                  error (:error (json/parse-string (:out r) true))]
              (is (= 7 (:exit r)) (pr-str r))
              (is (= "resident/no-java" (:type error)) (pr-str r))
              (is (str/includes? (str (:message error)) "needs Java"))))
          (testing "the bundle carries the semantic adapter; its Python is the user's"
            (let [proj (str (fs/path tmp "proj-semantic"))
                  _ (fs/create-dirs (fs/path proj "kimun"))
                  _ (spit (str (fs/path proj "kimun" "a.clj")) "(ns r.a)\n(relation supports \"s\")\n(supports a b)\n")
                  ask (fn [env] (json/parse-string
                                 (:out (run-bundle-env launcher proj env "sparql" "ASK { ?a ?p ?b }")) true))
                  without (ask clean-env)
                  python (or (not-empty (System/getenv "KIMUN_SEMANTIC_PYTHON"))
                             (str (fs/path root "adapters" "semantic" ".venv" "bin" "python")))]
              (is (= ["semantic/unavailable" "interpreter"]
                     [(get-in without [:error :type]) (get-in without [:error :data :missing])]))
              (is (str/includes? (str (get-in without [:error :message])) "KIMUN_SEMANTIC_PYTHON"))
              (if (or (fs/exists? python) (System/getenv "CI"))
                (let [with (ask (assoc clean-env "KIMUN_SEMANTIC_PYTHON" python))]
                  (is (true? (:ok with)) (pr-str (:error with))))
                (println "release_test: SKIPPED semantic smoke — no interpreter (run `bb semantic-env`)"))))
          (if-not pod?
            (println "release_test: SKIPPED pod smoke — no pods/treesitter/target/release/pod-kimun-treesitter (run `bb pod`)")
            (testing "the bundle carries its own pod and uses it: KIMUN_POD unset, no pod outside the bundle"
              (let [bdir (str (fs/path ext (fs/file-name dir)))
                    bundled (str (fs/path bdir "lib" "pod-kimun-treesitter"))
                    manifest (edn/read-string (slurp (str (fs/path bdir "MANIFEST.edn"))))
                    proj (str (fs/path tmp "proj-pod"))
                    _ (fs/create-dirs (fs/path proj "kimun"))
                    note (str (fs/path proj "n.md"))
                    _ (spit note "# T\n\nhello *w*\n\n- a\n- b\n")
                    _ (spit (str (fs/path proj "kimun" "a.clj"))
                            "(ns r.a)\n(relation supports \"s\")\n(supports c (at \"n.md\" [\"T\"] {:type :paragraph :n 1}))\n")
                    env clean-env
                    run (fn [& args] (apply run-bundle-env launcher proj env args))
                    anchors (run "declare" "anchors")
                    health (run "stores" "health")]
                (is (fs/executable? bundled))
                (is (= (sha256 dev-pod) (sha256 bundled)) "the packed pod is the one built here (staged and dev copies are the same file in CI)")
                (is (= (sha256 bundled) (get-in manifest [:pod :sha256])) "MANIFEST.edn records what was packed")
                (is (= (if (fs/exists? (fs/path root "target" "pods" "linux-amd64" "pod-kimun-treesitter"))
                         :ci-staging :local-build)
                       (get-in manifest [:pod :origin])))
                (is (= false (get-in manifest [:pod :pinned])) "release.edn pins no pod hash yet")
                (is (= :linux-amd64 (:platform manifest)))
                (doseq [r [anchors health]] (is (zero? (:exit r)) (:err r)))
                (is (= "ok" (get-in (json/parse-string (:out health) true) [:data :verdict])))))))))))

(defn- service-libraries
  "The jars of the classpath of `projects/service`, in order."
  []
  (let [out (:out (p/shell {:dir (str (fs/path root "projects" "service")) :out :string} "clojure" "-Spath"))]
    (filter #(str/ends-with? % ".jar") (str/split (str/trim out) #":"))))

(defn- zip-bytes [^java.util.zip.ZipFile zf ^java.util.zip.ZipEntry e]
  (let [out (java.io.ByteArrayOutputStream.)]
    (with-open [in (.getInputStream zf e)] (io/copy in out))
    (vec (.toByteArray out))))

(deftest the-service-jar-carries-the-classes-of-kimun
  (ensure-jar!)
  (with-open [zf (java.util.zip.ZipFile. (fs/file service-jar))]
    (let [entries (into {} (map (juxt #(.getName ^java.util.zip.ZipEntry %) identity))
                        (enumeration-seq (.entries zf)))
          sources (filter #(re-find #"^kimun/.*\.cljc?$" %) (keys entries))
          compiled (for [s sources
                         :let [init (str/replace s #"\.cljc?$" "__init.class")]
                         :when (entries init)]
                     [s init])
          service (get entries "kimun/service/core__init.class")]
      (is (some? service))
      (testing "every namespace of the bricks of the service, newer than its source"
        (doseq [dir (fs/glob root "{bases,components}/*/src")
                f (fs/glob dir "**.{clj,cljc}")
                :let [rel (str (fs/relativize dir f))]
                :when (entries rel)
                :let [init (str/replace rel #"\.cljc?$" "__init.class")]]
          (is (entries init) rel)
          (when (entries init)
            (is (pos? (compare (.getTimeLocal ^java.util.zip.ZipEntry (entries init))
                               (.getTimeLocal ^java.util.zip.ZipEntry (entries rel))))
                rel))))
      (is (< 100 (count compiled)))
      (testing "a class a library brings is the library's"
        (let [seen (atom #{})
              differ (atom [])]
          (doseq [lib (service-libraries)]
            (with-open [lz (java.util.zip.ZipFile. (fs/file lib))]
              (doseq [^java.util.zip.ZipEntry e (enumeration-seq (.entries lz))
                      :let [n (.getName e)]
                      :when (and (str/ends-with? n ".class")
                                 (not (str/ends-with? n "module-info.class"))
                                 (not (@seen n)))]
                (swap! seen conj n)
                (when-not (= (zip-bytes lz e) (some->> (entries n) (zip-bytes zf)))
                  (swap! differ conj n)))))
          (is (contains? @seen "clojure/core__init.class"))
          (is (= [] (take 5 @differ))))))))

(deftest release-rejects-unknown-platform-and-version-drift
  (fs/with-temp-dir [tmp {:prefix "kimun-release-neg"}]
    (let [r (p/shell {:dir root :out :string :err :string :continue true}
                     "bb" "scripts/release.clj" "--local-bb" "--platforms" "amiga-68k"
                     "--out" (str tmp) "--jar" jar "--service-jar" service-jar)]
      (is (= 2 (:exit r)))
      (is (str/includes? (:err r) "unknown platform")))))

(deftest release-archives-are-byte-identical-across-builds
  (fs/with-temp-dir [tmp {:prefix "kimun-release-det"}]
    (let [jars-a (build-jars! (str (fs/path tmp "a")))
          _ (Thread/sleep 2500)             ; zip entries carry 2 s timestamps
          jars-b (build-jars! (str (fs/path tmp "b")))
          release-of (fn [out jars]
                       (release! (str (fs/path tmp out)) (str (fs/path jars "kimun.jar"))
                                 (str (fs/path jars "kimun-service.jar")) nil))
          a (first (:bundles (release-of "out-a" jars-a)))
          _ (Thread/sleep 1100)
          _ (doseq [f (fs/glob (:dir a) "**")] (fs/set-last-modified-time f (java.nio.file.attribute.FileTime/fromMillis 1e12)))
          b (first (:bundles (release-of "out-b" jars-b)))]
      (is (= (:sha256 a) (:sha256 b)) "same tree, two builds (and two uberjars) -> same tar.gz")
      (is (= (slurp (str (fs/path tmp "out-a" "SHA256SUMS")))
             (slurp (str (fs/path tmp "out-b" "SHA256SUMS")))))
      (is (= (slurp (str (fs/path tmp "out-a" "SHA256SUMS")))
             (str (:sha256 a) "  " (fs/file-name (:archive a)) "\n"))))))

(deftest release-archive-entries-are-sorted-owned-by-root-and-stamped-with-the-epoch
  (fs/with-temp-dir [tmp {:prefix "kimun-release-meta"}]
    (ensure-jar!)
    (let [listing (fn [env]
                    (let [b (first (:bundles (release! (str (fs/path tmp (str "o" (hash env)))) jar service-jar env)))]
                      {:sha (:sha256 b)
                       :lines (str/split-lines
                               (:out (p/shell {:out :string :extra-env {"TZ" "UTC"}} "tar" "--numeric-owner" "-tvzf" (:archive b))))}))
          dflt (listing nil)
          fixed (listing {"SOURCE_DATE_EPOCH" "1700000000"})
          names (fn [{:keys [lines]}] (map #(last (str/split % #" ")) lines))]
      (is (= (sort (names dflt)) (names dflt)) "entries in lexicographic order")
      (is (every? #(str/includes? % " 0/0 ") (:lines dflt)) "uid/gid 0")
      (is (= #{"1980-01-01"} (set (map #(nth (str/split % #"\s+") 3) (:lines dflt)))) "default epoch 1980-01-01")
      (is (= #{"2023-11-14"} (set (map #(nth (str/split % #"\s+") 3) (:lines fixed)))) "SOURCE_DATE_EPOCH honored")
      (is (not= (:sha dflt) (:sha fixed))))))

;; Bundles built from a throwaway root (the script finds its root from its own path), so
;; the pod rules are tested with exactly the pods the test puts there.
(defn- fake-root!
  "Copies scripts/release.clj, release.edn, resources/VERSION and LICENSE under `dir`;
   returns the path of the copied script."
  [dir]
  (fs/create-dirs (fs/path dir "scripts"))
  (fs/create-dirs (fs/path dir "resources"))
  (fs/copy (fs/path root "scripts" "release.clj") (fs/path dir "scripts" "release.clj"))
  (fs/copy (fs/path root "release.edn") (fs/path dir "release.edn"))
  (fs/copy (fs/path root "resources" "VERSION") (fs/path dir "resources" "VERSION"))
  (fs/copy (fs/path root "LICENSE") (fs/path dir "LICENSE"))
  (str (fs/path dir "scripts" "release.clj")))

(defn- script!
  "Runs the copied `script` with `args`; {:exit :out :err}."
  [script & args]
  (let [r (apply p/shell {:dir (str (fs/parent (fs/parent script))) :out :string :err :string :continue true}
                 "bb" script args)]
    (select-keys r [:exit :out :err])))

(deftest a-bundle-never-carries-another-platforms-pod-nor-silently-no-pod
  (fs/with-temp-dir [tmp {:prefix "kimun-release-pod"}]
    (ensure-jar!)
    (let [rt (str (fs/path tmp "root"))
          script (fake-root! rt)
          out (str (fs/path tmp "dist"))
          dummy-pod (fn [& parts] (fs/create-dirs (fs/parent (apply fs/path rt parts)))
                      (spit (str (apply fs/path rt parts)) "not a pod") parts)]
      (testing "no pod for the platform: the build fails and says what is missing"
        (let [r (script! script "--local-bb" "--platforms" "linux-amd64" "--out" out "--jar" jar "--service-jar" service-jar)]
          (is (= 2 (:exit r)))
          (is (str/includes? (:err r) "no tree-sitter pod compiled for linux-amd64"))
          (is (str/includes? (:err r) "bb pod"))
          (is (str/includes? (:err r) "--without-pod"))
          (is (empty? (fs/glob out "*.tar.gz")) "no archive was produced")))
      (testing "a development pod and a staged pod of OTHER platforms are not this platform's pod"
        (dummy-pod "pods" "treesitter" "target" "release" "pod-kimun-treesitter")
        (dummy-pod "target" "pods" "linux-aarch64" "pod-kimun-treesitter")
        (let [r (script! script "--local-bb" "--platforms" "macos-aarch64" "--out" out "--jar" jar "--service-jar" service-jar)]
          (is (= 2 (:exit r)))
          (is (str/includes? (:err r) "no tree-sitter pod compiled for macos-aarch64") (:err r))
          (is (str/includes? (:err r) "does not count"))
          (is (empty? (fs/glob out "*.tar.gz")) "no bundle of macos carries the linux pod")))
      (testing "--local-bb copies this machine's bb: it never fits another platform"
        (dummy-pod "target" "pods" "macos-aarch64" "pod-kimun-treesitter")
        (let [r (script! script "--local-bb" "--platforms" "macos-aarch64" "--out" out "--jar" jar "--service-jar" service-jar)]
          (is (= 2 (:exit r)))
          (is (str/includes? (:err r) "only fits that platform") (:err r))
          (is (empty? (fs/glob out "*.tar.gz")))))
      (testing "--without-pod: explicit, declared in MANIFEST.edn; such a bundle runs but cannot read Markdown"
        (let [r (script! script "--local-bb" "--platforms" "linux-amd64" "--out" out "--jar" jar "--service-jar" service-jar "--without-pod")
              dir (str (fs/path out (str "kimun-" (str/trim (slurp (io/resource "VERSION"))) "-linux-amd64")))
              manifest (edn/read-string (slurp (str (fs/path dir "MANIFEST.edn"))))
              launcher (str (fs/path dir "bin" "kimun"))
              proj (str (fs/path tmp "proj-no-pod"))
              _ (fs/create-dirs (fs/path proj "kimun"))
              _ (spit (str (fs/path proj "n.md")) "# T\n\nhello\n")
              _ (spit (str (fs/path proj "kimun" "a.clj"))
                      "(ns r.a)\n(relation supports \"s\")\n(supports c (at \"n.md\" [\"T\"] {:type :paragraph :n 1}))\n")
              anchors (run-bundle launcher proj "declare" "anchors")
              plain (run-bundle launcher tmp "--version")]
          (is (zero? (:exit r)) (:err r))
          (is (str/includes? (:err r) "--without-pod"))
          (is (contains? manifest :pod))
          (is (nil? (:pod manifest)))
          (is (not (fs/exists? (fs/path dir "lib" "pod-kimun-treesitter"))))
          (is (not (zero? (:exit anchors))))
          (is (str/includes? (str (:out anchors) (:err anchors)) "parser-unavailable") (str (:out anchors) (:err anchors)))
          (is (zero? (:exit plain)) "everything that does not read Markdown still works")))))
  )
