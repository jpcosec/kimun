(ns kimun.command.commands.fields
  "Projection-backed `kimun fields` commands (`get` / `set`, with v1 aliases
   `show`, `create`, `update`): reads and updates document fields declared via
   `(def-projection ...)` and `(isa (files ...) Class)` without a legacy store."
  (:require [kimun.document-fields.interface :as ops-models]
            [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.envelope.interface :as env]))

(def usage
  "Usage lines of the `fields` group."
  ["kimun fields get DOC FIELD         read one field of linked Markdown document DOC"
   "kimun fields set DOC FIELD VALUE   validate and update one field via write-projection!"
   "                                   a VALUE that starts with - goes after --"])

(defn- usage!
  "Raises `:cli/usage` for `fields` subcommand `sub`."
  [sub message]
  (cli-args/usage! "fields" sub (str "`fields " sub "` " message) {}))

(defn- doc-field-target
  "Extracts `[rel-path field-key]` from CLI `args` (supporting `DOC FIELD` or single-arg `docs/<path>/<field>`)."
  [args sub]
  (let [a (or (get args 0) (usage! sub "needs DOC and FIELD"))]
    (if (and (nil? (get args 1)) (str/starts-with? a "docs/"))
      (let [parts (vec (remove str/blank? (str/split (subs a 5) #"/")))
            field (peek parts)
            path (str/join "/" (pop parts))]
        (when (or (str/blank? path) (str/blank? field))
          (usage! sub (str "cannot parse target `" a "`")))
        [(ops-models/normalize-path path) field])
      (let [field (or (get args 1) (usage! sub "needs a FIELD name after DOC"))]
        [(ops-models/normalize-path a) (str field)]))))

(defn get-field
  "`fields get DOC FIELD`: reads field `FIELD` from document `DOC` using its
   matching `(def-projection ...)` in the live project session."
  [args opts {:keys [cwd]}]
  (let [[rel field] (doc-field-target args "get")
        {:keys [projection value]} (ops-models/read-field (:sdk opts) cwd rel field)]
    (env/ok "fields get"
            {:data {:doc rel
                    :projection projection
                    :model projection
                    :field field
                    :path field
                    :value value}})))

(defn set-field
  "`fields set DOC FIELD VALUE`: updates field `FIELD` of `DOC` via SDK `(write-projection! ...)`."
  [args opts {:keys [cwd]}]
  (let [[rel field] (doc-field-target args "set")
        raw-val (or (get args 2) (usage! "set" "needs a VALUE after DOC and FIELD"))
        res (ops-models/write-field! (:sdk opts) cwd rel field raw-val)]
    (env/ok "fields set"
            {:data {:doc rel
                    :projection (:projection res)
                    :model (:projection res)
                    :field field
                    :path field
                    :value (get (:values res) field)
                    :written (:written res)
                    :content-hash (:content-hash res)}})))

(def spec
  "Options of the `fields` group."
  {})

(def commands
  "Subcommand name -> handler fn."
  {"get" get-field
   "show" get-field
   "set" set-field
   "create" set-field
   "update" set-field})

(defn dispatch
  "Runs subcommand `sub` of `fields` (`get` or `set`)."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (env/failure :cli/usage
                 (str (if sub (str "unknown subcommand `fields " sub "`") "missing subcommand for `fields`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "fields" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
