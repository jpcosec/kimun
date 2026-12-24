(ns kimun.command.commands.pod-test
  "The `kimun pod` group (docs/v2/06 pod group, docs/v2/08 §4): `pod path`
   reports the lookup and its candidates, `pod install [--version V]`
   installs into the user cache (here against a local fake release dir —
   no network), usage errors exit 6, and `--version` inside the group names
   the release instead of printing this CLI's version."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.command.commands.pod :as pod]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.tree-sitter.interface :as ts]
            [kimun.test-util.interface :as ktu]))

(defn- run
  "Runs `argv` through the pure CLI core with empty env in a temp cwd."
  [& argv]
  (:envelope (command/run (vec argv) {} (ktu/temp-dir "pod-cwd-") test-sdk/base)))

(defn- fake-release
  "A local fake release (bundle tarball + SHA256SUMS) of version 9.9.9."
  []
  (let [work (ktu/temp-dir "pod-cli-fake-")
        bundle (fs/path work "src" "kimun-9.9.9-linux-amd64")
        lib (fs/path bundle "lib")
        pod-file (fs/path lib "pod-kimun-treesitter")]
    (fs/create-dirs lib)
    (spit (str pod-file) "fake pod binary\n")
    (spit (str (fs/path bundle "MANIFEST.edn"))
          (pr-str {:version "9.9.9" :platform :linux-amd64
                   :pod {:bin "pod-kimun-treesitter" :sha256 (host/sha256-file pod-file)
                         :origin :local-build :pinned false :smoked false}}))
    (let [rel (fs/path work "release")
          archive (fs/path rel "kimun-9.9.9-linux-amd64.tar.gz")]
      (fs/create-dirs rel)
      (process/shell "tar" "-czf" (str archive) "-C" (str (fs/path work "src")) "kimun-9.9.9-linux-amd64")
      (spit (str (fs/path rel "SHA256SUMS"))
            (str (host/sha256-file archive) "  kimun-9.9.9-linux-amd64.tar.gz\n"))
      (str rel))))

(deftest pod-path-reports-the-lookup
  (let [root (ktu/temp-dir "pod-path-")
        env-pod (str (fs/path root "env-pod"))]
    (fs/create-dirs root)
    (spit env-pod "pod")
    (testing "with KIMUN_POD set, path resolves it and says why"
      (let [env (:envelope (command/run ["pod" "path"] {"KIMUN_POD" env-pod} root test-sdk/base))]
        (is (:ok env))
        (is (= "pod path" (:command env)))
        (is (= env-pod (get-in env [:data :path])))
        (is (= "env" (get-in env [:data :source])))
        (is (= :env (first (map (comp keyword :source) (get-in env [:data :candidates])))))))
    (testing "with nothing installed, path still answers: found? false, every candidate, and the hint"
      (let [env (pod/dispatch "path" [] {}
                              {:env {}
                               :pod-opts {:home root :root (str (fs/path root "no-repo"))
                                          :bb nil :version "9.9.9" :platform "linux-amd64"}})]
        (is (:ok env))
        (is (false? (get-in env [:data :found?])))
        (is (nil? (get-in env [:data :path])))
        (is (= ["cache" "dev"] (mapv :source (get-in env [:data :candidates]))))
        (is (str/includes? (get-in env [:data :hint]) "kimun pod install"))))))

(deftest pod-install-into-the-user-cache
  (let [home (ktu/temp-dir "pod-install-home-")
        env (pod/dispatch "install" [] {}
                          {:env {} :pod-opts {:home home :release-dir (fake-release)
                                               :version "9.9.9" :platform "linux-amd64"}})
        dest (ts/cache-pod-path {:home home :version "9.9.9" :platform "linux-amd64"})]
    (is (:ok env) (pr-str env))
    (is (= "pod install" (:command env)))
    (is (= dest (get-in env [:data :path])))
    (is (= "9.9.9" (get-in env [:data :version])))
    (is (= "fake pod binary\n" (slurp dest)))))

(deftest pod-usage-errors-exit-6
  (doseq [[label argv] [["unknown subcommand" ["pod" "frobnicate"]]
                        ["path with an argument" ["pod" "path" "extra"]]
                        ["install --version without a value" ["pod" "install" "--version"]]
                        ["install with a positional" ["pod" "install" "--version" "9.9.9" "extra"]]]]
    (testing label
      (let [env (apply run argv)]
        (is (false? (:ok env)) (pr-str env))
        (is (= 6 (:exit env)) (pr-str env))
        (is (= "cli/usage" (get-in env [:error :type])) (pr-str env))))))

(deftest pod-install-version-flag-is-not-the-cli-version
  (testing "`kimun --version` still prints the CLI version…"
    (let [env (run "--version")]
      (is (= "version" (:command env)))))
  (testing "…but `kimun pod install --version V` consumes V as the release (here it
   then fails on the stray positional, proving V was not taken as a value-less flag)"
    (let [env (run "pod" "install" "--version" "9.9.9" "extra")]
      (is (str/includes? (get-in env [:error :message]) "extra") (pr-str env)))))
