#!/usr/bin/env bb
;; Audits namespace and public-var test coverage per architectural ring across
;; `src/kimun/**/*.cljc`, `components/*/src/**/*.cljc`, `test/**/*_test.cljc` and
;; `components/*/test/**/*_test.cljc` using `clojure.tools.reader`
;; (reusing the same pure reader conventions as `scripts/check_rings.clj`).
(ns check-coverage
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.tools.reader :as r]
            [clojure.tools.reader.reader-types :as rt]))

(def ^:private public-def-heads
  "Top-level definition heads that introduce public vars unless marked `^:private`."
  '#{def defn defmacro defonce defmulti defprotocol defrecord deftype})

(defn- read-forms
  "Reads all top-level forms from `.cljc` file `path` cleanly."
  [path]
  (let [rdr (rt/indexing-push-back-reader (slurp (str path)) 1 (str path))
        eof (Object.)]
    (binding [*read-eval* false
              r/*default-data-reader-fn* (fn [_ v] v)]
      (loop [acc []]
        (let [f (try (r/read {:eof eof :features #{:bb :clj} :read-cond :allow} rdr)
                     (catch Exception _ eof))]
          (if (identical? f eof) acc (recur (conj acc f))))))))

(defn- extract-requires
  "Extracts required namespace symbols from an `(ns ...)` form."
  [ns-form]
  (let [req-clauses (filter #(and (seq? %) (= :require (first %))) (rest ns-form))]
    (into #{}
          (mapcat (fn [cl]
                    (keep (fn [spec]
                            (cond
                              (symbol? spec) (str spec)
                              (vector? spec) (when (symbol? (first spec)) (str (first spec)))
                              :else nil))
                          (rest cl))))
          req-clauses)))

(defn- parse-ns-info
  "Returns `{:ns str :requires #{str...} :public-vars int :has-deftest? bool}` for `path`."
  [path]
  (let [forms (read-forms path)
        ns-form (first (filter #(and (seq? %) (= 'ns (first %))) forms))
        ns-name (when ns-form (str (second ns-form)))
        reqs (if ns-form (extract-requires ns-form) #{})
        pub-vars (count
                  (filter (fn [f]
                            (and (seq? f)
                                 (contains? public-def-heads (first f))
                                 (symbol? (second f))
                                 (not (:private (meta (second f))))))
                          forms))
        has-deftest? (boolean (some #(and (seq? %) (= 'deftest (first %))) forms))]
    {:path (str path)
     :ns ns-name
     :requires reqs
     :public-vars pub-vars
     :has-deftest? has-deftest?}))

(def kernel-components #{"action" "support" "projection" "anchoring" "trees" "query" "graph" "ports" "base"})

(def lib-components #{"declare" "session" "markdown" "rdf" "models" "pkg" "languages" "views" "analysis" "typing" "code" "notation" "links" "yaml" "scxml" "clojure"})

(defn- ring-of
  "Maps `ns-name` to its architectural ring key (`kernel.<mod>`, `lib.<mod>`, `ops`, `face`)."
  [ns-name]
  (cond
    (nil? ns-name) "other"
    :else
    (if-let [[_ top sub] (re-find #"^kimun\.(kernel|lib)\.([a-z0-9\-]+)(?:\.|$)" ns-name)]
      (str top "." sub)
      (if-let [[_ top] (re-find #"^kimun\.(ops|face|cli|http|mcp|errors|out|code-mode)\." ns-name)]
        (if (#{"ops"} top) top "face")
        (if-let [[_ component] (re-find #"^kimun\.([a-z0-9\-]+)\." ns-name)]
          (cond (contains? kernel-components component) (str "kernel." component)
                (contains? lib-components component) (str "lib." component)
                :else "other")
          "other")))))

(defn- transitive-closure
  "Computes transitive internal `kimun.*` closure from seed set `seeds` over `adj`."
  [seeds adj]
  (loop [seen (set seeds)
         queue (vec seeds)]
    (if (empty? queue)
      seen
      (let [cur (peek queue)
            nxt (remove seen (get adj cur))]
        (recur (into seen nxt) (into (pop queue) nxt))))))

(defn -main
  "Prints a per-ring and total test coverage audit (text or `--json`) and checks `--fail-under N`."
  [& args]
  (let [json? (some #{"--json"} args)
        fail-under (when-let [idx (some (fn [[i a]] (when (= a "--fail-under") i))
                                        (map-indexed vector args))]
                     (when-let [raw (nth args (inc idx) nil)]
                       (Double/parseDouble raw)))
        src-infos (->> (concat (fs/glob "components" "*/src/**/*.cljc")
                               (fs/glob "bases" "*/src/**/*.cljc"))
                       (map parse-ns-info)
                       (filter :ns)
                       vec)
        test-infos (->> (concat (fs/glob "projects" "**/test/**/*_test.cljc")
                                (fs/glob "components" "*/test/**/*_test.cljc")
                                (fs/glob "bases" "*/test/**/*_test.cljc"))
                        (map parse-ns-info)
                        (filter :ns)
                        vec)
        adj (into {} (for [{:keys [ns requires]} src-infos] [ns requires]))
        direct-tested (into #{} (mapcat :requires) test-infos)
        all-tested (transitive-closure direct-tested adj)
        test-ns-set (into #{} (map :ns) test-infos)
        rows (for [{:keys [ns path public-vars]} (sort-by :ns src-infos)
                   :let [expected-test (str ns "-test")
                         unit-test? (contains? test-ns-set expected-test)
                         direct? (contains? direct-tested ns)
                         covered? (contains? all-tested ns)]]
               {:ns ns
                :path path
                :ring (ring-of ns)
                :public-vars public-vars
                :unit-test? unit-test?
                :direct? direct?
                :covered? covered?})
        by-ring (->> rows
                     (group-by :ring)
                     (sort-by key)
                     (mapv (fn [[ring xs]]
                             (let [n (count xs)
                                   cov (count (filter :covered? xs))
                                   dir (count (filter :direct? xs))
                                   vtot (reduce + (map :public-vars xs))
                                   vcov (reduce + (map :public-vars (filter :covered? xs)))]
                               {:ring ring
                                :namespaces n
                                :covered cov
                                :direct dir
                                :unit-test (count (filter :unit-test? xs))
                                :pct (if (pos? n) (double (/ (* 100.0 cov) n)) 100.0)
                                :public-vars vtot
                                :covered-vars vcov}))))
        total (count rows)
        total-cov (count (filter :covered? rows))
        total-dir (count (filter :direct? rows))
        total-unit (count (filter :unit-test? rows))
        total-vars (reduce + (map :public-vars rows))
        total-cov-vars (reduce + (map :public-vars (filter :covered? rows)))
        pct (if (pos? total) (double (/ (* 100.0 total-cov) total)) 100.0)
        uncovered (mapv :ns (remove :covered? rows))
        report {:total-namespaces total
                :covered-namespaces total-cov
                :direct-namespaces total-dir
                :matching-unit-test-namespaces total-unit
                :coverage-pct (Double/parseDouble (format "%.1f" pct))
                :total-public-vars total-vars
                :covered-public-vars total-cov-vars
                :test-files (count test-infos)
                :by-ring by-ring
                :uncovered uncovered}]
    (if json?
      (println (json/generate-string report {:pretty true}))
      (do
        (println (format "Kimun coverage audit: %d/%d namespaces covered (%.1f%%), %d direct, %d dedicated *_test, %d/%d public vars, %d test files"
                         total-cov total pct total-dir total-unit total-cov-vars total-vars (count test-infos)))
        (doseq [{:keys [ring namespaces covered direct pct public-vars]} by-ring]
          (println (format "  %-20s %2d/%2d (%5.1f%%)  direct=%2d  vars=%d"
                           ring covered namespaces pct direct public-vars)))
        (when (seq uncovered)
          (println "Uncovered namespaces:" (str/join ", " uncovered)))))
    (when (and fail-under (< pct fail-under))
      (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
