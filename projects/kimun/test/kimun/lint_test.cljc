(ns kimun.lint-test
  "scripts/check_rings.clj as a process: a global mutable def in the kernel
   (but for ports) is a violation (docs/v2/03 §1), the module rules of
   docs/v2/drafts/diseno-kernel-en-modulos.md §3 hold beyond the crossings
   written down as pending, and the real components/+bases/ tree is clean."
  (:require [kimun.test-util.interface :as ktu] [clojure.test :refer [deftest is]]
            [clojure.string :as str]
            [babashka.fs :as fs]
            [babashka.process :as p]))

(def repo (System/getProperty "user.dir"))
(def script (str (fs/path repo "scripts" "check_rings.clj")))

(def bad-ns
  "(ns kimun.kernel.graph.bad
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
        file (fs/path root "src" "kimun" "kernel" "graph" "bad.cljc")]
    (fs/create-dirs (fs/parent file))
    (spit (str file) bad-ns)
    (let [{:keys [exit out]} (lint root)]
      (is (= 1 exit))
      (is (str/includes? out "global mutable"))
      (is (str/includes? out "kimun.kernel.graph.bad"))
      (is (str/includes? out "bad-cache")))))

(defn- file-of [ns-name] (str (str/replace (str/replace ns-name "-" "_") "." "/") ".cljc"))

(defn- exit-of [from to] (:exit (lint-of {(file-of from) (ns-source from to)})))

(deftest a-global-atom-is-fine-in-ports-only
  (let [src (fn [ns-name] (str "(ns " ns-name "\n  \"Doc.\")\n\n(def cache \"Memo.\" (atom {}))\n"))]
    (is (= 0 (:exit (lint-of {(file-of "kimun.kernel.ports.cache") (src "kimun.kernel.ports.cache")}))))
    (doseq [m ["base" "graph" "query" "trees" "anchoring" "projection" "support" "action"]
            :let [n (str "kimun.kernel." m ".cache")]]
      (is (= 1 (:exit (lint-of {(file-of n) (src n)}))) n))
    (is (= 0 (:exit (lint-of {(file-of "kimun.lib.models.cache") (src "kimun.lib.models.cache")}))))))

(deftest kernel-modules-require-only-what-the-spec-gives-them
  (doseq [[from to] [["kimun.kernel.ports.bad" "kimun.kernel.graph.db"]
                     ["kimun.kernel.graph.bad" "kimun.kernel.query.datalog"]
                     ["kimun.kernel.query.bad" "kimun.kernel.trees.language"]
                     ["kimun.kernel.trees.bad" "kimun.kernel.anchoring.marks"]
                     ["kimun.kernel.anchoring.bad" "kimun.kernel.projection.write"]
                     ["kimun.kernel.support.bad" "kimun.kernel.trees.language"]
                     ["kimun.kernel.trees.bad" "kimun.lib.markdown.ast"]
                     ["kimun.kernel.anchoring.bad" "kimun.lib.markdown.anchors"]
                     ["kimun.kernel.anchoring.bad" "kimun.lib.languages"]
                     ["kimun.kernel.base.bad" "kimun.kernel.graph.db"]
                     ["kimun.kernel.graph.bad" "kimun.lib.models.capture"]
                     ["kimun.kernel.base.bad" "kimun.ops.sdk"]
                     ["kimun.kernel.base.bad" "kimun.cli.main"]]]
    (let [{:keys [exit out]} (lint-of {(file-of from) (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": forbidden require " to)) out)))
  (doseq [[from to] [["kimun.kernel.ports.good" "kimun.kernel.base.err"]
                     ["kimun.kernel.graph.good" "kimun.kernel.ports.core"]
                     ["kimun.kernel.query.good" "kimun.kernel.graph.db"]
                     ["kimun.kernel.trees.good" "kimun.kernel.ports.core"]
                     ["kimun.kernel.anchoring.good" "kimun.kernel.trees.language"]
                     ["kimun.kernel.projection.good" "kimun.kernel.anchoring.marks"]
                     ["kimun.kernel.support.good" "kimun.kernel.query.datalog"]
                     ["kimun.kernel.trees.good" "kimun.kernel.trees.language"]
                     ["kimun.kernel.anchoring.good" "clojure.string"]]]
    (is (= 0 (exit-of from to)) (str from " -> " to))))

(deftest the-other-layers-sit-over-the-kernel
  (doseq [[from to] [["kimun.lib.models.bad" "kimun.ops.sdk"]
                     ["kimun.lib.models.bad" "kimun.face.mcp"]
                     ["kimun.ops.bad" "kimun.face.errors"]]]
    (let [{:keys [exit out]} (lint-of {(file-of from) (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": forbidden require " to)) out)))
  (doseq [[from to] [["kimun.lib.models.good" "kimun.lib.markdown.ast"]
                     ["kimun.lib.models.good" "kimun.kernel.graph.db"]
                     ["kimun.face.good" "kimun.runtime.interface.plugins"]
                     ["kimun.face.good" "kimun.face.errors"]
                     ["kimun.face.good" "kimun.kernel.base.err"]]]
    (is (= 0 (exit-of from to)) (str from " -> " to)))
  ;; lib -> lib only along a frozen edge of `lib-deps`, and a face reaches kernel and lib
  ;; only through ops (scripts/check_rings.clj, 2026-12-09)
  (doseq [[from to] [["kimun.lib.models.bad" "kimun.lib.session.session"]
                     ["kimun.face.bad" "kimun.lib.session.session"]
                     ["kimun.face.bad" "kimun.kernel.graph.db"]]]
    (let [{:keys [exit out]} (lint-of {(file-of from) (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": forbidden require " to)) out)))
  (let [{:keys [exit out]} (lint-of {"kimun/old/gone.cljc" (ns-source "kimun.old.gone" "clojure.string")})]
    (is (= 1 exit))
    (is (str/includes? out "namespace outside every module") out)))

(deftest action-sits-over-query-and-support-and-nobody-in-the-kernel-requires-it
  ;; docs/v2/03-estandares-de-codigo.md §1: kimun.kernel.action. may require base,
  ;; ports, graph, query, support and anchoring; no other kernel module requires it.
  (doseq [to ["kimun.kernel.ports.exec" "kimun.kernel.graph.db" "kimun.kernel.query.datalog"
              "kimun.kernel.support.support" "kimun.kernel.anchoring.declared" "kimun.kernel.base.err"
              "clojure.string"]]
    (is (= 0 (exit-of "kimun.kernel.action.good" to)) to))
  (doseq [[from to] [["kimun.kernel.action.bad" "kimun.kernel.projection.write"]
                     ["kimun.kernel.action.bad" "kimun.kernel.trees.language"]
                     ["kimun.kernel.action.bad" "kimun.lib.session.session"]
                     ["kimun.kernel.support.bad" "kimun.kernel.action.hooks"]
                     ["kimun.kernel.query.bad" "kimun.kernel.action.hooks"]
                     ["kimun.kernel.graph.bad" "kimun.kernel.action.hooks"]
                     ["kimun.kernel.projection.bad" "kimun.kernel.action.hooks"]
                     ["kimun.kernel.ports.bad" "kimun.kernel.action.hooks"]]]
    (let [{:keys [exit out]} (lint-of {(file-of from) (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": forbidden require " to)) out)))
  (is (= 1 (exit-of "kimun.kernel.action.bad" "sci.core")) "the kernel never requires sci")
  (is (= 1 (exit-of "kimun.kernel.action.bad" "babashka.fs")))
  (doseq [from ["kimun.lib.models.good" "kimun.ops.good"]]
    (is (= 0 (exit-of from "kimun.kernel.action.hooks")) from))
  (is (= 1 (exit-of "kimun.face.bad" "kimun.kernel.action.hooks")) "a face reaches actions through ops"))

(deftest a-namespace-outside-every-module-fails
  (let [{:keys [exit out]} (lint-of {"kimun/surface/bad.cljc" (ns-source "kimun.surface.bad" "clojure.string")})]
    (is (= 1 exit))
    (is (str/includes? out "kimun.surface.bad: namespace outside every module") out)))

(deftest external-libraries-follow-the-module
  (is (= 0 (exit-of "kimun.lib.session.good" "sci.core")))
  (is (= 1 (exit-of "kimun.kernel.graph.bad" "sci.core")))
  (is (= 0 (exit-of "kimun.kernel.ports.good" "babashka.fs")))
  (is (= 1 (exit-of "kimun.kernel.trees.bad" "babashka.fs")))
  (is (= 0 (exit-of "kimun.face.http.good" "org.httpkit.server"))))

(deftest trees-is-generic-and-has-no-reader-conditional
  (let [src "(ns kimun.kernel.trees.cond\n  \"A host branch in Trees.\")\n\n(def x\n  \"Doc.\"\n  #?(:clj 1 :cljs 2))\n"
        {:keys [exit out]} (lint-of {(file-of "kimun.kernel.trees.cond") src})]
    (is (= 1 exit))
    (is (str/includes? out "kimun.kernel.trees.cond: reader conditional in kernel") out)))

(deftest canon-no-longer-crosses-to-ports
  (let [{:keys [exit out]} (lint-of {(file-of "kimun.kernel.base.canon") (ns-source "kimun.kernel.base.canon" "kimun.kernel.ports.core")})]
    (is (= 1 exit))
    (is (str/includes? out "forbidden require kimun.kernel.ports.core") out))
  (is (= 0 (exit-of "kimun.kernel.ports.core" "kimun.kernel.base.canon"))))

(deftest cross-module-requiring-resolve-fails-lint
  (let [bad "(ns kimun.lib.models.bad-resolve\n  \"A library trying to resolve a CLI var.\")\n\n(defn call-it\n  \"Bad dynamic cross-module call.\"\n  []\n  ((requiring-resolve 'kimun.cli.main/run) [\"help\"] {} \".\"))\n"
        unlisted "(ns kimun.face.cli.unlisted-resolve\n  \"CLI helper not on the L6 allowlist.\")\n\n(defn call-it\n  \"Unlisted requiring-resolve is rejected by Rule L6.\"\n  []\n  (requiring-resolve 'kimun.cli.main/run))\n"
        allowed "(ns kimun.cli.main\n  \"Allowlisted CLI entrypoint.\")\n\n(defn call-it\n  \"Allowlisted requiring-resolve passes Rule L6.\"\n  []\n  (requiring-resolve 'clojure.string/trim))\n"]
    (let [{:keys [exit out]} (lint-of {"kimun/lib/models/bad_resolve.cljc" bad})]
      (is (= 1 exit) out)
      (is (str/includes? out "kimun.lib.models.bad-resolve: forbidden require kimun.cli.main") out)
      (is (str/includes? out "Rule L6") out))
    (let [{:keys [exit out]} (lint-of {"kimun/face/cli/unlisted_resolve.cljc" unlisted})]
      (is (= 1 exit) out)
      (is (str/includes? out "Rule L6") out))
    (is (= 0 (:exit (lint-of {"kimun/cli/main.cljc" allowed}))))))

(deftest polylith-interface-encapsulation-is-enforced
  (doseq [[from to] [["kimun.ops.bad" "kimun.graph.db"]
                     ["kimun.cli.bad" "kimun.runtime.plugins"]
                     ["kimun.models.bad" "kimun.markdown.ast"]]]
    (let [{:keys [exit out]} (lint-of {(file-of from) (ns-source from to)})]
      (is (= 1 exit) (str from " -> " to))
      (is (str/includes? out (str from ": non-interface require " to)) out)))
  (doseq [[from to] [["kimun.ops.good" "kimun.graph.interface.db"]
                     ["kimun.ops.good" "kimun.clojure.interface"]
                     ["kimun.cli.good" "kimun.runtime.interface.plugins"]
                     ["kimun.graph.types" "kimun.graph.db"]]]
    (is (= 0 (exit-of from to)) (str from " -> " to))))

(deftest the-real-src-tree-is-clean
  (let [{:keys [exit out]} (lint)]
    (is (= 0 exit) out)
    (is (str/includes? out "rings and docstrings ok"))))
