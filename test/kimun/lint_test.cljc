(ns kimun.lint-test
  "scripts/check_rings.clj as a process: a global mutable def in ring 0 is a
   violation (docs/v2/03 §1), the base may not require the graph package
   (`kimun.graph.*`, docs/v2/14 §19) beyond the crossings written down as
   pending, and the real src/ tree is clean."
  (:require [kimun.test-util :as ktu] [clojure.test :refer [deftest is]]
            [clojure.string :as str]
            [babashka.fs :as fs]
            [babashka.process :as p]))

(def repo (System/getProperty "user.dir"))
(def script (str (fs/path repo "scripts" "check_rings.clj")))

(def bad-ns
  "(ns kimun.kernel.bad
  \"A kernel namespace with a global atom, which docs/v2/03 §1 forbids.\")

(def bad-cache \"Memo that should be an argument.\" (atom {}))

(defn fine
  \"A documented function.\"
  [x] x)
")

(defn- ns-source
  "Source of a documented namespace `ns-name` requiring `lib`."
  [ns-name lib]
  (str "(ns " ns-name "\n  \"A documented namespace.\"\n  (:require [" lib " :as x]))\n"))

(defn- lint-of
  "Lint result over a temporary root holding `files` (`{relative-path source}`)."
  [files]
  (let [root (str (ktu/temp-dir "kimun-lint-"))]
    (doseq [[rel source] files
            :let [file (fs/path root rel)]]
      (fs/create-dirs (fs/parent file))
      (spit (str file) source))
    (p/shell {:out :string :err :string :continue true :dir repo} "bb" script root)))

(defn- lint [& roots]
  (apply p/shell {:out :string :err :string :continue true :dir repo} "bb" script roots))

(deftest a-global-atom-in-the-kernel-fails-lint
  (let [root (str (ktu/temp-dir "kimun-lint-"))
        file (fs/path root "src" "kimun" "kernel" "bad.cljc")]
    (fs/create-dirs (fs/parent file))
    (spit (str file) bad-ns)
    (let [{:keys [exit out]} (lint root)]
      (is (= 1 exit))
      (is (str/includes? out "global mutable"))
      (is (str/includes? out "kimun.kernel.bad"))
      (is (str/includes? out "bad-cache")))))

(deftest the-base-may-not-require-the-graph-package
  (doseq [base ["kimun.surface.bad" "kimun.surface.index.bad" "kimun.surface.markdown.bad"
                "kimun.host.bad" "kimun.kernel.bad"]]
    (let [{:keys [exit out]} (lint-of {(str (str/replace base "." "/") ".cljc") (ns-source base "kimun.graph.model")})]
      (is (= 1 exit) base)
      (is (str/includes? out (str base ": ")) out)
      (is (str/includes? out "kimun.graph.model") out))))

(deftest the-graph-package-sits-over-the-base-and-under-the-cli
  (is (= 0 (:exit (lint-of {"kimun/graph/fine.cljc" (ns-source "kimun.graph.fine" "kimun.graph.edges")}))))
  (is (= 0 (:exit (lint-of {"kimun/graph/fine.cljc" (ns-source "kimun.graph.fine" "kimun.graph.model")}))))
  (is (= 0 (:exit (lint-of {"kimun/cli/fine.cljc" (ns-source "kimun.cli.fine" "kimun.graph.model")}))))
  (let [{:keys [exit out]} (lint-of {"kimun/graph/bad.cljc" (ns-source "kimun.graph.bad" "kimun.cli.out")})]
    (is (= 1 exit))
    (is (str/includes? out "kimun.graph.bad: forbidden require kimun.cli.out") out)))

(deftest no-base-namespace-requires-the-graph-package-any-more
  ;; P1b emptied `pending-graph-crossings`: the semantic export and the edges moved
  ;; into the package, so the base reaching back into it fails like any crossing
  (doseq [[base target] [["kimun.surface.semantic" "kimun.graph.io"]
                         ["kimun.surface.semantic" "kimun.graph.export"]
                         ["kimun.surface.docs" "kimun.graph.edges"]]]
    (let [{:keys [exit out]} (lint-of {(str (str/replace base "." "/") ".cljc") (ns-source base target)})]
      (is (= 1 exit) (str base " -> " target))
      (is (str/includes? out (str "the base may not require the graph package: " target)) out)))
  ;; and the entry that used to excuse the semantic crossing is gone, so a
  ;; base namespace with no crossing is clean (no stale entry to demand)
  (is (= 0 (:exit (lint-of {"kimun/surface/semantic.cljc" (ns-source "kimun.surface.semantic" "clojure.string")})))))

(deftest the-moved-namespaces-read-the-base-from-inside-the-package
  (is (= 0 (:exit (lint-of {"kimun/graph/export.cljc" (ns-source "kimun.graph.export" "kimun.surface.semantic")}))))
  (is (= 0 (:exit (lint-of {"kimun/graph/edges.cljc" (ns-source "kimun.graph.edges" "kimun.surface.models.store")})))))

(deftest strict-concentric-rings-forbid-outward-requires
  (doseq [[from to] [["kimun.surface.bad" "kimun.cli.out"]
                     ["kimun.surface.bad" "kimun.cli.store"]
                     ["kimun.surface.bad" "kimun.cli.errors"]
                     ["kimun.plugins.bad" "kimun.cli.out"]
                     ["kimun.plugins.bad" "kimun.cli.main"]
                     ["kimun.engine.bad" "kimun.plugins.typing"]
                     ["kimun.engine.bad" "kimun.surface.docs"]
                     ["kimun.engine.bad" "kimun.graph.model"]
                     ["kimun.engine.bad" "kimun.cli.main"]
                     ["kimun.surface.markdown.bad" "kimun.surface.docs"]
                     ["kimun.surface.markdown.bad" "kimun.engine.session"]
                     ["kimun.host.bad" "kimun.engine.session"]
                     ["kimun.kernel.bad" "kimun.host.default"]]]
    (let [{:keys [exit out]} (lint-of {(str (str/replace from "." "/") ".cljc") (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": forbidden require " to)) out)))
  (doseq [[from to] [["kimun.kernel.good" "kimun.kernel.envelope"]
                     ["kimun.engine.good" "kimun.surface.markdown.ast"]
                     ["kimun.engine.good" "kimun.host.default"]
                     ["kimun.engine.good" "sci.core"]
                     ["kimun.surface.good" "kimun.kernel.envelope"]
                     ["kimun.surface.good" "kimun.engine.session"]
                     ["kimun.plugins.good" "kimun.graph.model"]
                     ["kimun.plugins.good" "kimun.surface.docs"]
                     ["kimun.plugins.good" "kimun.engine.session"]
                     ["kimun.cli.good" "kimun.plugins.core"]
                     ["kimun.cli.good" "kimun.graph.model"]]]
    (let [{:keys [exit out]} (lint-of {(str (str/replace from "." "/") ".cljc") (ns-source from to)})]
      (is (= 0 exit) (str from " -> " to ": " out)))))

(deftest cross-ring-requiring-resolve-fails-lint
  (let [surface-bad "(ns kimun.surface.bad-resolve\n  \"A surface namespace trying to resolve a CLI var.\")\n\n(defn call-it\n  \"Bad dynamic cross-ring call.\"\n  []\n  ((requiring-resolve 'kimun.cli.main/run) [\"help\"] {} \".\"))\n"
        engine-bad "(ns kimun.engine.bad-resolve\n  \"An engine namespace trying to resolve a plugin var.\")\n\n(defn call-it\n  \"Bad dynamic cross-ring call.\"\n  []\n  (requiring-resolve 'kimun.plugins.typing/check))\n"
        cli-good "(ns kimun.cli.good-resolve\n  \"CLI can resolve CLI vars.\")\n\n(defn call-it\n  \"Same-ring resolve is allowed.\"\n  []\n  (requiring-resolve 'kimun.cli.main/run))\n"
        kernel-good "(ns kimun.kernel.good-resolve\n  \"Kernel can resolve clojure.* vars.\")\n\n(defn call-it\n  \"Inward clojure.* resolve is allowed.\"\n  []\n  (requiring-resolve 'clojure.string/trim))\n"]
    (let [{:keys [exit out]} (lint-of {"kimun/surface/bad_resolve.cljc" surface-bad})]
      (is (= 1 exit) out)
      (is (str/includes? out "kimun.surface.bad-resolve: forbidden requiring-resolve kimun.cli.main") out))
    (let [{:keys [exit out]} (lint-of {"kimun/engine/bad_resolve.cljc" engine-bad})]
      (is (= 1 exit) out)
      (is (str/includes? out "kimun.engine.bad-resolve: forbidden requiring-resolve kimun.plugins.typing") out))
    (is (= 0 (:exit (lint-of {"kimun/cli/good_resolve.cljc" cli-good}))))
    (is (= 0 (:exit (lint-of {"kimun/kernel/good_resolve.cljc" kernel-good}))))))

(deftest the-real-src-tree-is-clean
  (let [{:keys [exit out]} (lint (str (fs/path repo "src")))]
    (is (= 0 exit) out)
    (is (str/includes? out "rings and docstrings ok"))))
