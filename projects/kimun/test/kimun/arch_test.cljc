(ns kimun.arch-test
  "`bb arch` (scripts/check_arch.clj) as a process over seeded repos: each rule fails on the
   case that breaks it."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.test-util.interface :as ktu]))

(def repo (System/getProperty "user.dir"))
(def script (str (fs/path repo "scripts" "check_arch.clj")))

(defn- put
  "Writes `files` (`{relative-path source}`, nil deletes) under `root`; returns `root`."
  [root files]
  (doseq [[rel source] files
          :let [file (fs/path root rel)]]
    (if source
      (do (fs/create-dirs (fs/parent file))
          (spit (str file) source))
      (fs/delete-if-exists file)))
  root)

(defn- arch-of
  "Result of the interface rule over a temporary root holding `files`."
  [files]
  (p/shell {:out :string :err :string :continue true :dir repo}
           "bb" script "interfaces" (put (ktu/temp-dir "kimun-arch-") files)))

(defn- git [root & args]
  (apply p/shell {:out :string :err :string :dir root}
         "git" "-c" "user.name=t" "-c" "user.email=t@t" "-c" "commit.gpgsign=false"
         "-c" "core.hooksPath=/dev/null" args))

(defn- commit! [root]
  (git root "add" ".")
  (git root "commit" "-q" "--allow-empty" "-m" "x"))

(defn- arch
  "The whole gate over the repo in `root`, with `env` added to the environment."
  [root & [env]]
  (let [pod (fs/path repo "pods" "treesitter" "target" "release" "pod-kimun-treesitter")]
    (p/shell {:out :string :err :string :continue true :dir (str root)
              :extra-env (merge {"KIMUN_ARCH_BASE" ""}
                                (when (and (not (System/getenv "KIMUN_POD")) (fs/exists? pod))
                                  {"KIMUN_POD" (str pod)})
                                env)}
             "bb" "--config" (str (fs/path repo "bb.edn")) script)))

(defn- exceptions [internal external]
  (pr-str {:internal internal :external external}))

(defn- manifest [version sha]
  (pr-str {:id 'test/pack :version version :sha256 sha}))

(def ^:private clean
  "A repo every rule accepts: two bricks, one using the interface of the other, one internal
   exception and one package."
  {"scripts/arch_exceptions.edn" (exceptions {"kimun.alpha.interface/spare" "reason"} {})
   "components/alpha/src/kimun/alpha/interface.cljc"
   "(ns kimun.alpha.interface)\n(defn used [] 1)\n(defn spare [] 2)\n"
   "components/beta/src/kimun/beta/core.cljc"
   "(ns kimun.beta.core (:require [kimun.alpha.interface :as alpha]))\n(defn f [] (alpha/used))\n"
   "kimun/packages/test/pack/pkg.edn" (manifest "1.2.0" "aaa")})

(defn- clone
  "A git repo holding `clean` changed by `base`, committed and published as origin/main, on a
   branch one empty commit ahead of it."
  ([] (clone {}))
  ([base]
   (let [root (str (ktu/temp-dir "kimun-arch-repo-"))]
     (put root {"kimun/architecture.clj" (slurp (str (fs/path repo "kimun" "architecture.clj")))})
     (put root (merge clean base))
     (git root "init" "-q")
     (commit! root)
     (git root "update-ref" "refs/remotes/origin/main" "HEAD")
     (git root "checkout" "-q" "-b" "work")
     (commit! root)
     root)))

(defn- passes [root]
  (let [{:keys [exit out err]} (arch root)]
    (is (= 0 exit) (str out err))
    out))

(defn- fails-with [root & texts]
  (let [{:keys [exit out err]} (arch root)]
    (is (= 1 exit) (str out err))
    (doseq [text texts]
      (is (str/includes? out text) (str out err)))))

(def ^:private used
  {"components/yaml/src/kimun/yaml/interface.cljc"
   "(ns kimun.yaml.interface)\n(defn parts [] 1)\n(defn generated [] 2)\n"
   "components/code/src/kimun/code/core.cljc"
   (str "(ns kimun.code.core (:require [kimun.yaml.interface :as yaml]))\n"
        "(defn f [] (yaml/parts))\n"
        ;; generated code, assembled from pieces
        "(def template (str \"(:require [kimun.yaml.interface :as y])\" \"(y/generated)\"))\n")})

(deftest an-interface-used-outside-its-brick-passes
  (let [{:keys [exit out err]} (arch-of used)]
    (is (= 0 exit) (str out err))))

(deftest a-surplus-interface-definition-fails-naming-brick-and-definition
  (let [surplus (-> used
                    (update "components/yaml/src/kimun/yaml/interface.cljc" str "(defn surplus [] 3)\n")
                    ;; the test of the brick itself is not a use
                    (assoc "components/yaml/test/kimun/yaml/x_test.cljc"
                           "(ns kimun.yaml.x-test (:require [kimun.yaml.interface :as yaml]))\n(yaml/surplus)\n"))
        {:keys [exit out]} (arch-of surplus)]
    (is (= 1 exit) out)
    (is (str/includes? out "brick `yaml`: interface definition kimun.yaml.interface/surplus") out)
    (is (str/includes? out "1 architecture violation(s)") out)))

(deftest a-clean-repo-passes
  (is (str/includes? (passes (clone)) "arch ok: 2 files, 0 cycles, compared with ")))

(deftest a-surplus-definition-fails-the-whole-gate
  (fails-with (put (clone) {"components/alpha/src/kimun/alpha/interface.cljc"
                            "(ns kimun.alpha.interface)\n(defn used [] 1)\n(defn spare [] 2)\n(defn more [] 3)\n"})
              "interface definition kimun.alpha.interface/more is used by nothing"))

(deftest an-exception-that-excuses-nothing-fails-in-both-lists
  (fails-with (put (clone {"scripts/arch_exceptions.edn"
                           (exceptions {"kimun.alpha.interface/spare" "reason"
                                        "kimun.alpha.interface/gone" "reason"} {})})
                   {"scripts/arch_exceptions.edn"
                    (exceptions {"kimun.alpha.interface/spare" "reason"
                                 "kimun.alpha.interface/gone" "reason"}
                                {"kimun.alpha.interface/used" {:consumer "c" :reason "r"}})})
              "interface exception kimun.alpha.interface/gone excuses nothing"
              "interface exception kimun.alpha.interface/used excuses nothing"))

(deftest a-cycle-fails
  (fails-with (put (clone) {"components/alpha/src/kimun/alpha/core.cljc"
                            "(ns kimun.alpha.core (:require [kimun.beta.core :as beta]))\n"
                            "components/beta/src/kimun/beta/core.cljc"
                            (str "(ns kimun.beta.core (:require [kimun.alpha.core :as core]\n"
                                 "                              [kimun.alpha.interface :as alpha]))\n"
                                 "(defn f [] (alpha/used))\n")})
              "requires-ns graph is cyclic or empty"))

(deftest an-unclassified-file-fails
  (fails-with (put (clone) {"components/alpha/src/kimun/alpha/loose.cljc" "(def x 1)\n"})
              "classification mismatch: 3 files vs 2 in-brick entries"))

(deftest a-file-the-self-index-cannot-read-fails
  (fails-with (put (clone) {"components/alpha/src/kimun/alpha/loose.cljc" "(ns elsewhere.loose)\n"})
              "read error: "))

(deftest a-new-internal-exception-fails-and-an-external-one-passes
  (let [surplus {"components/alpha/src/kimun/alpha/interface.cljc"
                 "(ns kimun.alpha.interface)\n(defn used [] 1)\n(defn spare [] 2)\n(defn more [] 3)\n"}
        root (put (clone) surplus)]
    (testing "internal"
      (put root {"scripts/arch_exceptions.edn"
                 (exceptions {"kimun.alpha.interface/spare" "reason"
                              "kimun.alpha.interface/more" "reason"} {})})
      (fails-with root "internal exception kimun.alpha.interface/more is new"
                  "1 architecture violation(s)"))
    (testing "external"
      (put root {"scripts/arch_exceptions.edn"
                 (exceptions {"kimun.alpha.interface/spare" "reason"}
                             {"kimun.alpha.interface/more" {:consumer "legos" :reason "reason"}})})
      (passes root))))

(deftest an-exception-without-its-reason-or-consumer-fails
  (fails-with (put (clone) {"scripts/arch_exceptions.edn"
                            (exceptions {"kimun.alpha.interface/spare" " "} {})})
              "internal exception kimun.alpha.interface/spare has no reason")
  (fails-with (put (clone) {"scripts/arch_exceptions.edn"
                            (exceptions {} {"kimun.alpha.interface/spare" {:reason ""}})})
              "external exception kimun.alpha.interface/spare has no consumer"
              "external exception kimun.alpha.interface/spare has no reason"))

(deftest a-package-that-changes-raises-its-version
  (let [root (clone)
        pkg (fn [version sha] (put root {"kimun/packages/test/pack/pkg.edn" (manifest version sha)}))]
    (doseq [version ["1.2.0" "1.1.9" "1.2.0-rc.1" "next"]]
      (testing version
        (pkg version "bbb")
        (fails-with root "package test/pack: :sha256 changed")))
    (doseq [version ["1.2.1" "1.10.0" "2.0.0-rc.1"]]
      (testing version
        (pkg version "bbb")
        (passes root)))))

(deftest a-new-package-passes
  (passes (put (clone) {"kimun/packages/test/other/pkg.edn"
                        (pr-str {:id 'test/other :version "0.1.0" :sha256 "ccc"})})))

(deftest on-main-the-base-is-the-first-parent
  (let [root (clone)]
    (put root {"kimun/packages/test/pack/pkg.edn" (manifest "1.2.0" "bbb")})
    (commit! root)
    (git root "update-ref" "refs/remotes/origin/main" "HEAD")
    (fails-with root "package test/pack: :sha256 changed")))

(deftest on-main-a-push-of-several-commits-is-compared-with-main-before-it
  (let [root (clone)
        before (str/trim (:out (git root "rev-parse" "HEAD")))]
    (put root {"kimun/packages/test/pack/pkg.edn" (manifest "1.2.0" "bbb")})
    (commit! root)
    (commit! root)
    (git root "update-ref" "refs/remotes/origin/main" "HEAD")
    (is (= 0 (:exit (arch root))) "the first parent alone does not see it")
    (let [{:keys [exit out]} (arch root {"KIMUN_ARCH_BASE" before})]
      (is (= 1 exit) out)
      (is (str/includes? out "package test/pack: :sha256 changed") out))))

(deftest a-base-without-the-exceptions-file-is-the-starting-cut
  (let [root (clone {"scripts/arch_exceptions.edn" nil})]
    (put root {"scripts/arch_exceptions.edn" (get clean "scripts/arch_exceptions.edn")})
    (is (str/includes? (passes root) "the current lists are the starting cut"))))

(deftest without-git-or-history-it-says-so-and-fails
  (testing "no repository"
    (let [root (clone)]
      (fs/delete-tree (fs/path root ".git"))
      (fails-with root "cannot compare with the base branch: not a git repository")))
  (testing "no origin/main"
    (let [root (clone)]
      (git root "update-ref" "-d" "refs/remotes/origin/main")
      (fails-with root "git fetch origin +refs/heads/main:refs/remotes/origin/main")))
  (testing "shallow clone"
    (let [origin (clone)
          root (str (fs/path (ktu/temp-dir "kimun-arch-shallow-") "clone"))]
      (commit! origin)
      (git origin "branch" "-f" "main" "HEAD")
      (git repo "clone" "-q" "--depth" "1" "--branch" "main" (str "file://" origin) root)
      (fails-with root "git fetch --unshallow origin"))))
