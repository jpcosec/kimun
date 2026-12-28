(ns kimun.errors.errors
  "Error contract of kimun surfaces and CLI (docs/v2/06 §1): maps every kernel
   or surface error `:type` to a process exit code and turns any Throwable that
   escapes a command into a failure envelope (`kimun.envelope.core/failure`),
   never a stacktrace."
  (:require [kimun.envelope.interface :as env]))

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
   :path/not-a-file 7
   ;; deliberate codes for families whose namespace default would say otherwise (2026-12-14).
   ;; The whole table is audited against every type `src/` raises by
   ;; `runs/subagents/2026-12-14-exit-audit/audit.clj`.
   :action/failed 70               ; a hook threw: nothing the caller can fix
   :typing/no-paths 7
   :authoring/locked-sources-required 7 ; the operation needs a capability it lacks
   :cli/unexpected 70
   :database/closed 70             ; a closed connection was used again
   :database/conflict 4            ; the store was published by someone else
   :declare/unstorable-value 3     ; a declared value that could not be read back from the store
   :database/locked 4              ; another process holds the store
   :database/needs-jvm 7           ; Babashka cannot run the database
   :database/needs-whole 5         ; the database cannot write this publication over the last one
   :detector/closed 70             ; a closed handle was used again
   ;; `kimun doctor` is the installation: a missing component is a capability and a local
   ;; database that cannot be written is the store; never 3, nothing the project says is rejected
   :doctor/incomplete 7            ; the command passes 7 itself
   :doctor/store 5                 ; the command passes 5 itself
   :check/violated 3               ; the command passes 3 itself: a fact breaks a shape
   :check/failed 3                 ; the command passes 3 itself: the knowledge base has an error
   :check/unavailable 7            ; the command passes 7 itself: the installation lacks what a part needs
   :engine/unsupported 7
   :graph-store/not-storable 5     ; the database has no attribute for a form of the graph
   :graph/unknown-relation 1
   :mcp/read-only 3                ; mutating tool rejected in read-only mode
   :pkg/engine-not-synced 7
   :publication/no-database 7      ; the session runs in memory: it keeps no publications
   :publication/unknown 1          ; no publication has that name (`*/ambiguous` is 2 by name)
   :pkg/exists 4
   :resident/already-running 4
   ;; `kimun pod install` (docs/v2/06 pod group): usage is 6 like every CLI
   ;; misuse, a bundle that does not verify is rejected input (3), and a
   ;; download or platform the host cannot serve is a capability (7).
   :pod/usage 6
   :pod/verify-failed 3
   :pod/download-failed 7
   :pod/unsupported-platform 7
   :scxml/unknown-machine 1
   :sparql/read-only 7
   :store/corrupt 5})

(def ^:private exit-by-namespace
  {"models" 3 "validate" 3 "docs" 3 "fields" 3 "graph" 3 "semantic" 3 "serve" 5
   "include" 3 "git" 3
   "declare" 3 "code-mode" 3 "session" 3 "author" 3 "types" 3 "plugins" 3 "ref" 3 "view" 3 "notation" 3 "export" 3 "projection" 3
   "markdown" 5 "pod" 7
   ;; Families a user's input can break (3, rejection) or that need something the host does
   ;; not have (7); audited 2026-12-14, they were landing in 70 (unexpected).
   "action" 3 "amend" 3 "canon" 3 "datalog" 3 "db" 3 "pkg" 3 "propagate" 3 "reason" 3
   "repl" 3 "sparql" 3 "support" 3 "trees" 3 "vocab" 3 "persist" 3
   "bridge" 3 "catalog" 3 "schema" 3 "specir" 3
   "rdf" 7 "edit" 3 "database" 3
   ;; an id that names no statement as given (`proposition/short-id`); the start of
   ;; several is `proposition/ambiguous`, 2 by name.
   "proposition" 3
   ;; two writers or two paths claiming one target: conflict, like `store/busy`.
   "write" 4})

(def ^:private exit-by-name
  "Exit code by the *name* of an error type, whatever its namespace: the
   convention every command group follows without editing this file."
  {"missing" 1 "empty" 1 "ambiguous" 2 "conflict" 4 "stale" 4})

(defn exit-for
  "Exit code for error `type` (a namespaced keyword) with its `data`: 0 for nil;
   1 missing (and `:publication/unknown`); 2 ambiguous; 3 rejection (`:plan/rejected` unless the failed
   check is `:capability`, which is 7; `:models/*`, `:validate/*`, and the other
   command-group namespaces, e.g. a duplicate document, plus the families a
   user's input can break: `:action/*` `:amend/*` `:canon/*` `:datalog/*`
   `:database/*` `:db/*` `:pkg/*` `:propagate/*` `:proposition/*` `:reason/*` `:repl/*` `:sparql/*` `:support/*`
   `:trees/*` `:vocab/*`). By name, in any namespace: `*/missing` and `*/empty`
   are 1, `*/ambiguous` 2, `*/conflict` and `*/stale` 4;
   4 conflict/stale, `:store/busy` (another process holds the write lock),
   `:pkg/exists`, `:resident/already-running` and `:write/*` (two paths claiming
   one target); 5 store errors, corruption, missing or duplicate store, markdown
   and index errors, `:graph-store/not-storable` (a form of the graph the
   database has no attribute for) and `:database/needs-whole` (a publication the
   database cannot write over the last one); 6 usage (`:cli/usage`, `:pod/usage`);
   7 a capability the operation
   lacks (`:plan/rejected` with `{:check :capability}`, `:path/forbidden`,
   `:path/not-a-file`, `:sparql/read-only`,
   `:engine/unsupported`, `:pkg/engine-not-synced`,
   `:authoring/locked-sources-required`, `:database/needs-jvm`, `:publication/no-database`, `:rdf/*`, `:pod/download-failed`,
   `:pod/unsupported-platform` and the rest of the `pod` family); 70 anything else, including
   the internal ones listed in `exit-by-type`."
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

(defn- reported
  "The exception to report for `e`: sci wraps what evaluated code throws in a
   `:sci/error`, so the typed cause is the error; anything else is `e` itself."
  [e]
  (if (= :sci/error (:type (ex-data e)))
    (or (first (filter #(some-> (ex-data %) :type (not= :sci/error))
                       (take-while some? (iterate ex-cause (ex-cause e)))))
        e)
    e))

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
         (let [cause (reported e)
               data (ex-data cause)
               type (:type data)]
           (if type
             (with-meta (env/failure type (ex-message cause) (cli-data type data) (exit-for type data))
               {:throwable e})
             (with-meta (env/failure :cli/unexpected (ex-message cause) (or data {}) 70)
               {:throwable e}))))
       (catch Throwable e
         (with-meta (env/failure :cli/unexpected (or (ex-message e) (str (class e))) {} 70)
           {:throwable e}))))
