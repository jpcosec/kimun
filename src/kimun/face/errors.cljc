(ns kimun.face.errors
  "Error contract of kimun surfaces and CLI (docs/v2/06 §1): maps every kernel
   or surface error `:type` to a process exit code and turns any Throwable that
   escapes a command into a failure envelope (`kimun.ops.envelope/failure`),
   never a stacktrace."
  (:require [kimun.ops.envelope :as env]))

(def ^:private exit-by-type
  {:eval/missing 1
   :eval/ambiguous 2
   :docs/no-file 1
   :models/no-file 1
   :validate/missing 3
   :plan/conflict 4
   :store/stale 4
   :store/busy 4
   :cli/no-store 5
   :cli/store-exists 5
   :cli/unknown-model 1
   :cli/usage 6
   :org.babashka/cli 6
   :eval/not-available 6
   :eval/read-only 3
   :file/not-found 1
   :ref/unknown 1
   :view/unknown 1
   :notation/unknown 1
   :path/forbidden 7
   ;; a path that is a directory where a file goes belongs to the same family (7, "cannot do
   ;; that here"); 70 hid it as an internal failure (2026-12-14).
   :path/not-a-file 7})

(def ^:private exit-by-namespace
  {"query" 3 "models" 3 "validate" 3 "docs" 3 "fields" 3 "sections" 3 "find" 3
   "graph" 3 "edges" 3 "links" 3 "semantic" 3 "serve" 5
   "include" 3 "git" 3
   "declare" 3 "code-mode" 3 "session" 3 "author" 3 "types" 3 "plugins" 3 "ref" 3 "view" 3 "notation" 3 "export" 3 "projection" 3
   "store" 5 "route" 5 "markdown" 5 "index" 5
   ;; A v1 store that cannot be opened is a store error, not an unexpected one: the command
   ;; says so itself (`:ingest/unreadable-store`) and exit 70 hid it (docs/v2/06 §1: 5 =
   ;; store errors, 70 = anything else).
   "ingest" 5})

(def ^:private exit-by-name
  "Exit code by the *name* of an error type, whatever its namespace: the
   convention every command group follows without editing this file."
  {"missing" 1 "empty" 1 "ambiguous" 2 "conflict" 4 "stale" 4})

(defn exit-for
  "Exit code for error `type` (a namespaced keyword) with its `data`: 0 for nil;
   1 missing; 2 ambiguous; 3 rejection (`:plan/rejected` unless the failed
   check is `:capability`, which is 7; `:query/*`, `:models/*`, `:validate/*`,
   and the other command-group namespaces, e.g. a duplicate document). By
   name, in any namespace: `*/missing` and `*/empty` are 1, `*/ambiguous` 2,
   `*/conflict` and `*/stale` 4;
   4 conflict/stale and `:store/busy` (another process holds the write lock);
   5 store errors, corruption, missing or duplicate store, a damaged route tree
   node (`:route/*`), markdown and index errors; 6 usage; 70 anything else."
  ([type] (exit-for type nil))
  ([type data]
   (cond
     (nil? type) 0
     (= :plan/rejected type) (if (= :capability (:check data)) 7 3)
     (contains? exit-by-type type) (exit-by-type type)
     (and (keyword? type) (contains? exit-by-name (name type))) (exit-by-name (name type))
     (and (keyword? type) (contains? exit-by-namespace (namespace type))) (exit-by-namespace (namespace type))
     :else 70)))

(defn- cli-data
  "The reproducing part of an ex-data: everything but the type, and for
   babashka.cli parse errors only the fields that describe the offending flag."
  [type data]
  (if (= :org.babashka/cli type)
    (select-keys data [:msg :cause :option :flag :value])
    (dissoc data :type)))

(defn wrap
  "Runs `thunk` and returns an envelope. A returned envelope passes through. An
   ExceptionInfo whose data carries `:type` becomes a failure envelope with that
   type, the exception message, the data minus `:type` and the exit of
   `exit-for`. Any other Throwable becomes type `cli/unexpected`, exit 70, with
   the exception message. The Throwable is kept as `:throwable` in the
   envelope's metadata so `--debug` can print it to stderr."
  [thunk]
  (try (thunk)
       (catch clojure.lang.ExceptionInfo e
         (let [data (ex-data e)
               type (:type data)]
           (if type
             (with-meta (env/failure type (ex-message e) (cli-data type data) (exit-for type data))
               {:throwable e})
             (with-meta (env/failure :cli/unexpected (ex-message e) (or data {}) 70)
               {:throwable e}))))
       (catch Throwable e
         (with-meta (env/failure :cli/unexpected (or (ex-message e) (str (class e))) {} 70)
           {:throwable e}))))
