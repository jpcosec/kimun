#!/usr/bin/env bb
;; Enforces docs/v2/03-estandares-de-codigo.md §1 (dependency rings, no global
;; mutable def in ring 0) and §3 (docstrings) over <root>/**/*.cljc for every
;; root given on the command line (default: src). Exit 1 on any violation.
(ns check-rings
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

(def rings
  "namespace prefix → set of prefixes it may require (besides itself)."
  {"kimun.kernel."           #{"clojure." "kimun.kernel."}
   "kimun.host."             #{"clojure." "kimun.kernel." "kimun.host." "babashka."}
   "kimun.surface.markdown." #{"clojure." "kimun.kernel." "kimun.host." "kimun.surface.markdown." "babashka."}
   "kimun.engine."           #{"clojure." "kimun.kernel." "kimun.host." "kimun.surface.markdown." "kimun.engine." "babashka." "sci."}
   ;; the graph package (docs/v2/14 §19, decision 43): over the base, never the CLI
   "kimun.graph."            #{"clojure." "kimun.kernel." "kimun.surface." "kimun.graph." "cheshire."}
   "kimun.plugins."          #{"clojure." "kimun.kernel." "kimun.host." "kimun.engine." "kimun.surface." "kimun.graph." "kimun.plugins." "babashka." "cheshire." "sci."}
   "kimun.surface."          #{"clojure." "kimun.kernel." "kimun.host." "kimun.engine." "kimun.surface." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}
   "kimun.cli."              #{"clojure." "kimun.kernel." "kimun.host." "kimun.engine." "kimun.surface." "kimun.graph." "kimun.plugins." "kimun.cli." "babashka." "cheshire." "clj-yaml." "org.httpkit." "sci."}})

(def graph-package
  "Prefix of the graph package (docs/v2/14 §19 rule 3): the base does not
   depend on it."
  "kimun.graph.")

(def graph-clients
  "Namespace prefixes that may require the graph package: the package itself,
   plugins, and the CLI that composes it over the base."
  #{"kimun.graph." "kimun.plugins." "kimun.cli."})

(def pending-graph-crossings
  "namespace → graph namespaces it still requires against the rule: the debt
   of P1 (docs/v2/12 §1), written down so that it can only shrink. A crossing
   outside this map fails; so does an entry the namespace no longer needs."
  {})

(def mutable-constructors
  "Heads of a `def` value form that create mutable state; forbidden in ring 0
   (docs/v2/03 §1: \"Ningún def global mutable\")."
  '#{atom ref agent volatile!})

(defn- ring-of
  "The most specific ring prefix for `ns-name`, so `kimun.surface.markdown.*`
   keeps its own stricter ring instead of falling to the `kimun.` catch-all."
  [ns-name]
  (->> (keys rings)
       (filter #(str/starts-with? ns-name %))
       (sort-by count >)
       first))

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
        ring (ring-of ns-name)
        ns-doc? (string? (nth ns-form 2 nil))
        allowed (when ring (conj (rings ring) ns-name))
        reqs-from-ns (requires-of ns-form)
        resolves (requiring-resolves-of forms)
        bad-requires (when ring
                       (for [req reqs-from-ns
                             :when (not (some #(str/starts-with? req %) allowed))]
                         req))
        bad-resolves (when ring
                       (for [req resolves
                             :when (not (some #(str/starts-with? req %) allowed))]
                         req))
        reqs (set reqs-from-ns)
        pending (get pending-graph-crossings ns-name #{})
        graph-crossings (when-not (some #(str/starts-with? ns-name %) graph-clients)
                          (for [req (sort (into reqs resolves))
                                :when (and (str/starts-with? req graph-package) (not (pending req)))]
                            req))
        stale-crossings (sort (remove reqs pending))
        cond-in-kernel (when (and ring (= ring "kimun.kernel.") (not= ns-name "kimun.kernel.err"))
                         (when (str/includes? (slurp (str file)) "#?") ["reader conditional in kernel"]))
        mutable-in-kernel (when (= ring "kimun.kernel.") (global-mutable-defs forms))]
    (concat
     (when-not ring [(str ns-name ": namespace outside every ring")])
     (map #(str ns-name ": forbidden require " %) bad-requires)
     (map #(str ns-name ": forbidden requiring-resolve " %) bad-resolves)
     (map #(str ns-name ": the base may not require the graph package: " %) graph-crossings)
     (map #(str ns-name ": pending graph crossing no longer needed, remove it from the lint: " %) stale-crossings)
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
