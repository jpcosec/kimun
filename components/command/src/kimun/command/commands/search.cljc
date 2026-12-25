(ns kimun.command.commands.search
  "The `kimun search` command: ranked lexical search over the graph's terms
   (the SDK `(search-terms query {:k n :class c})`, K6). `kimun search QUERY… [--k N]
   [--class C]` — the query is every positional joined with spaces. Unlike
   `grep` (file text) this searches terms and their propositions, so an agent
   asks `(search-terms \"database publication\")` instead of guessing an exact id
   for `about`. Read-only; takes the same live session `eval` takes."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.command.args :as args]
            [kimun.envelope.interface :as env]
            [kimun.search.interface.search :as search]))

(defn- positive-int
  "`raw` as a positive integer, or a `:cli/usage` error naming `--k`."
  [raw]
  (let [n (cond
            (nil? raw) nil
            (integer? raw) (long raw)
            (string? raw) (try (Long/parseLong (str/trim raw)) (catch Exception _ nil)))]
    (when (and (some? raw) (not (and n (pos? n))))
      (args/usage! "search" nil "invalid --k: expected a positive integer"
                   {:option :k :value raw}))
    n))

(defn- ranker-of
  "`--ranker bm25|embedding|hybrid` as a keyword, nil when absent; anything else is `cli/usage`."
  [opts]
  (when-let [r (:ranker opts)]
    (let [r (str/trim (str r))]
      (when-not (#{"bm25" "embedding" "hybrid"} r)
        (args/usage! "search" nil (str "--ranker is bm25, embedding or hybrid, got `" r "`") {:option :ranker :value r}))
      (keyword r))))

(defn- search-options
  "The `(search-terms …)` options of `--k`, `--class` and `--ranker`, dropping the absent ones."
  [opts]
  (let [k (positive-int (:k opts))
        klass (when (string? (:class opts)) (let [c (str/trim (:class opts))] (when-not (str/blank? c) c)))
        ranker (ranker-of opts)]
    (cond-> {} k (assoc :k k) klass (assoc :class klass) ranker (assoc :ranker ranker))))

(defn- eval-cmd
  "`kimun search --eval FILE [--k N] [--class C]`: answers the SDK `(search-eval questions opts)`
   over the YAML question set in FILE."
  [file opts cwd]
  (let [path (if (fs/absolute? file) file (str (fs/path (or cwd ".") file)))
        _ (when-not (fs/regular-file? path)
            (args/usage! "search" nil (str "no question file " file) {:option :eval :value file}))
        o (search-options opts)
        res (search/eval-questions (:sdk opts) cwd path o)]
    (env/ok "search eval" {:data (assoc res :file file :options o)})))

(defn dispatch
  "Runs `kimun search QUERY… [--k N] [--class C]`: `sub` is the first query
   word, `args` the rest; the query is all of them joined by spaces. With
   `--eval FILE` it evaluates the search against that question set instead."
  [sub args opts {:keys [cwd]}]
  (if (string? (:eval opts))
    (eval-cmd (:eval opts) opts cwd)
    (let [query (str/trim (str/join " " (remove nil? (cons sub args))))]
      (when (str/blank? query)
        (args/usage! "search" sub "`kimun search` needs a QUERY" {:args (vec args)}))
      (let [o (search-options opts)
            hits (search/search-project (:sdk opts) cwd query o)]
        (env/ok "search" {:data {:query query :hits hits :options o}
                          :warnings (when (empty? hits)
                                      [(str "search looks at the terms of the graph, not at the text of the documents: try `kimun grep " (pr-str query) "`")])})))))
