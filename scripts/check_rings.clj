#!/usr/bin/env bb
;; Enforces docs/v2/03-estandares-de-codigo.md §1 (the module rules of
;; docs/v2/drafts/diseno-kernel-en-modulos.md §3, no global mutable def in the
;; kernel but ports) and §3 (docstrings) over <root>/**/*.cljc for every
;; root given on the command line (default: src). Exit 1 on any violation.
(ns check-rings
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

(def kernel-modules
  "kernel module → kimun prefixes it may require besides itself (docs/v2/drafts/diseno-kernel-en-modulos.md §3).
   `base` is allowed to every kernel module, ports included."
  {"base"       #{}
   "ports"      #{}
   "graph"      #{"ports"}
   "query"      #{"graph"}
   "trees"      #{"graph" "ports"}
   "anchoring"  #{"trees" "graph" "ports"}
   "projection" #{"trees" "graph" "anchoring" "ports"}
   "support"    #{"graph" "query" "anchoring"}
   "action"     #{"ports" "graph" "query" "support" "anchoring"}})

(def external-libs
  "module prefix → external library prefixes its namespaces may require: the ones the
   ring each namespace came from allowed, no wider than the code needs today."
  {"kimun.kernel.base."       #{"clojure."}
   "kimun.kernel.ports."      #{"clojure." "babashka."}
   "kimun.kernel.graph."      #{"clojure."}
   "kimun.kernel.query."      #{"clojure."}
   "kimun.kernel.trees."      #{}
   "kimun.kernel.anchoring."  #{"clojure."}
   "kimun.kernel.projection." #{"clojure." "babashka."}
   "kimun.kernel.support."    #{"clojure."}
   "kimun.kernel.action."     #{"clojure."}
   "kimun.lib.declare."       #{"clojure." "babashka." "clj-yaml." "sci."}
   "kimun.lib.session."       #{"clojure." "babashka." "sci."}
   "kimun.lib.models."        #{"clojure." "clj-yaml."}
   "kimun.lib.links."         #{"clojure."}
   "kimun.lib.analysis."      #{"clojure." "cheshire."}
   "kimun.lib.notation."      #{"clojure." "cheshire." "clj-yaml."}
   "kimun.lib.typing."        #{"clojure."}
   "kimun.lib.views."         #{"clojure."}
   "kimun.lib.markdown."      #{"clojure."}
   "kimun.lib.clojure."       #{"clojure."}
   "kimun.lib.languages."     #{}
   "kimun.lib.rdf."           #{"clojure." "babashka." "cheshire."}
   "kimun.legacy."            #{"clojure." "babashka."}
   "kimun.ops."               #{"clojure." "babashka."}
   "kimun.face."              #{"clojure." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}})

(def libs
  "lib name → itself; the library prefixes of `kimun.lib.<name>.`."
  #{"declare" "session" "models" "links" "analysis" "notation" "typing" "views"
    "markdown" "clojure" "languages" "rdf"})

(def pending-crossings
  "namespace → kimun namespaces it still requires against a module rule: the debt
   written down so that it can only shrink. A crossing outside this map fails; so
   does an entry the namespace no longer needs."
  {"kimun.kernel.base.canon" #{"kimun.kernel.ports.core"}})

(def mutable-constructors
  "Heads of a `def` value form that create mutable state; forbidden in the kernel
   but for the ports (docs/v2/03 §1: \"Ningún def global mutable\")."
  '#{atom ref agent volatile!})

(defn- module-of
  "Module key of `ns-name` — `[:kernel \"graph\"]`, `[:lib \"models\"]`, `[:legacy]`,
   `[:ops]`, `[:face]` — or nil when it lives under no module prefix."
  [ns-name]
  (let [[_ top second-seg] (re-find #"^kimun\.([a-z]+)\.([a-z0-9\-]+)(?:\.|$)" ns-name)]
    (case top
      "kernel" (when (contains? kernel-modules second-seg) [:kernel second-seg])
      "lib" (when (contains? libs second-seg) [:lib second-seg])
      "legacy" [:legacy]
      "ops" [:ops]
      "face" [:face]
      nil)))

(defn- module-prefix
  "The `external-libs` key of `module`."
  [[kind name]]
  (case kind
    :kernel (str "kimun.kernel." name ".")
    :lib (str "kimun.lib." name ".")
    :legacy "kimun.legacy."
    :ops "kimun.ops."
    :face "kimun.face."))

(defn- kimun-violation?
  "True when `module` may not require the kimun namespace `req`."
  [module req]
  (let [target (module-of req)
        [kind name] module]
    (cond
      (not (str/starts-with? req "kimun.")) false
      (nil? target) true
      (= module target) false
      :else
      (case kind
        :kernel (not (and (= :kernel (first target))
                          (let [t (second target)]
                            (or (= t "base") (contains? (kernel-modules name) t)))))
        :lib (not (contains? #{:kernel :lib} (first target)))
        :legacy (not (contains? #{:kernel :lib :legacy} (first target)))
        :ops (= :face (first target))
        :face false))))

(defn- external-violation?
  "True when `req` is a non-kimun library `module` may not use."
  [module req]
  (and (not (str/starts-with? req "kimun."))
       (not (some #(str/starts-with? req %) (external-libs (module-prefix module))))))

(defn- read-forms [file]
  (let [rdr (rt/indexing-push-back-reader (slurp (str file)))]
    (loop [forms []]
      (let [f (r/read {:read-cond :allow :features #{:clj} :eof ::eof} rdr)]
        (if (= f ::eof) forms (recur (conj forms f)))))))

(defn- requires-of [ns-form]
  (for [clause (rest ns-form)
        :when (and (seq? clause) (= :require (first clause)))
        spec (rest clause)
        :let [lib (if (vector? spec) (first spec) spec)]
        :when (symbol? lib)]
    (str lib)))

(defn- public-vars-without-doc [forms]
  (for [f forms
        :when (and (seq? f) (symbol? (first f)))
        :let [head (name (first f))
              nm (second f)]
        :when (and (contains? #{"defn" "defmacro" "defprotocol" "def" "defrecord"} head)
                   (symbol? nm)
                   (not (:private (meta nm)))
                   (not (str/starts-with? (name nm) "-")))
        :let [doc? (case head
                     ("defn" "defmacro" "defprotocol") (string? (nth f 2 nil))
                     "def" (and (= 4 (count f)) (string? (nth f 2)))
                     "defrecord" true)]
        :when (not doc?)]
    (str head " " nm)))

(defn- protocol-methods-without-doc [forms]
  (for [f forms
        :when (and (seq? f) (= 'defprotocol (first f)))
        m (drop 2 f)
        :when (and (seq? m) (not (string? (last m))))]
    (str "defprotocol " (second f) " / " (first m))))

(defn- global-mutable-defs [forms]
  (for [f forms
        :when (and (seq? f) (= 'def (first f)) (symbol? (second f)))
        :let [v (last f)]
        :when (and (> (count f) 2) (seq? v) (contains? mutable-constructors (first v)))]
    (str "global mutable def in kernel: (def " (second f) " (" (first v) " …))")))

(defn- requiring-resolves-of
  "Target namespace strings from `(requiring-resolve (quote <sym>))` anywhere
   inside `forms`, so cross-ring dynamic requires are reported too."
  [forms]
  (distinct
   (for [f (tree-seq coll? seq forms)
         :when (and (seq? f)
                    (symbol? (first f))
                    (contains? #{'requiring-resolve 'clojure.core/requiring-resolve} (first f)))
         :let [arg (second f)]
         :when (and (seq? arg) (= 'quote (first arg)) (symbol? (second arg)))
         :let [target (namespace (second arg))]
         :when target]
     target)))

(defn check-file [file]
  (let [forms (read-forms file)
        ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))
        ns-name (str (second ns-form))
        module (module-of ns-name)
        ns-doc? (string? (nth ns-form 2 nil))
        reqs-from-ns (requires-of ns-form)
        resolves (requiring-resolves-of forms)
        pending (get pending-crossings ns-name #{})
        used (set (concat reqs-from-ns resolves))
        crossings (when module
                    (for [req (sort used)
                          :when (and (kimun-violation? module req) (not (pending req)))]
                      req))
        bad-externals (when module
                        (for [req (sort used) :when (external-violation? module req)] req))
        stale-crossings (sort (remove used pending))
        kernel? (= :kernel (first module))
        ports? (= module [:kernel "ports"])
        cond-in-kernel (when (and kernel? (not ports?) (not= ns-name "kimun.kernel.base.err"))
                         (when (str/includes? (slurp (str file)) "#?") ["reader conditional in kernel"]))
        mutable-in-kernel (when (and kernel? (not ports?)) (global-mutable-defs forms))]
    (concat
     (when-not module [(str ns-name ": namespace outside every module")])
     (map #(str ns-name ": forbidden require " %) crossings)
     (map #(str ns-name ": forbidden library " %) bad-externals)
     (map #(str ns-name ": pending crossing no longer needed, remove it from the lint: " %) stale-crossings)
     (map #(str ns-name ": " %) cond-in-kernel)
     (map #(str ns-name ": " %) mutable-in-kernel)
     (when-not ns-doc? [(str ns-name ": ns without docstring")])
     (map #(str ns-name ": missing docstring on " %) (public-vars-without-doc forms))
     (map #(str ns-name ": missing docstring on " %) (protocol-methods-without-doc forms)))))

(defn -main [& roots]
  (let [roots (if (seq roots) roots ["src"])
        files (sort (mapcat (fn [root] (map str (fs/glob root "**/*.cljc"))) roots))
        problems (mapcat check-file files)]
    (if (seq problems)
      (do (doseq [p problems] (println "RING/DOC:" p))
          (println (count problems) "violation(s) in" (count files) "files")
          (System/exit 1))
      (println "rings and docstrings ok:" (count files) "files"))))

(when (= *file* (System/getProperty "babashka.file")) (apply -main *command-line-args*))
