(ns kimun.command.commands.models
  "The `kimun models` command group: `list` (the projections a project declares) and
   `show NAME` (the rules of one: class, shape, template and the fields it reads).
   Read-only, over the declarations of the project in `kimun/*.clj`."
  (:require [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.envelope.interface :as env]
            [kimun.document-fields.interface :as ops-models]))

(defn list-cmd
  "`models list [--counts]`: every `(def-projection …)` of the project, by name, with its class,
   its shape and the fields it reads; `--counts` adds how many documents it links, reads and
   cannot read, which costs reading them all (16 s against 5 s on this repo, 2026-12-14)."
  [args opts {:keys [cwd]}]
  (when (seq args)
    (cli-args/usage! "models" "list" "`models list` takes no arguments" {:args (vec args)}))
  (let [rows (ops-models/model-summaries (:sdk opts) cwd (:counts opts))]
    (env/ok "models list"
            {:data (cond-> {:count (count rows) :models rows}
                     (:counts opts) (assoc :counts true))})))

(defn show-cmd
  "`models show NAME`: the rules of projection NAME — class, shape, its template, its fields and
   what a round trip may not keep — or `models/unknown` (1) when the project declares none
   with that name."
  [args opts {:keys [cwd]}]
  (let [name (first args)
        _ (when (next args)
            (cli-args/usage! "models" "show" "`models show` takes exactly one model name"
                             {:args (vec args)}))
        _ (when-not (and (string? name) (not (str/blank? (str/trim name))))
            (cli-args/usage! "models" "show" "`models show` needs the projection name" {:args (vec args)}))
        name (str/trim name)
        {:keys [rules known]} (ops-models/model-rules (:sdk opts) cwd name)]
    (if-not rules
      (env/failure :models/unknown
                   (str "the project declares no projection named " (pr-str name))
                   {:projection name :known known} 1)
      (env/ok "models show" {:data rules}))))

(def ^:private placements
  "Where a projection field is read from."
  {"frontmatter" :frontmatter "title" :title "section" :section})

(defn- unknown-model
  "The `models/unknown` (1) envelope of `model`."
  [model known]
  (env/failure :models/unknown
               (str "the project declares no projection named " (pr-str model))
               {:model model :known known} 1))

(defn add-field-cmd
  "`models add-field NAME TERM --key K --placement frontmatter|title|section [--title T]`: makes
   the projection NAME read the field TERM, appending the entry to its `:fields` map. The field
   must already be in the model's shape (`sh:path`): the shape owns the constraint, so adding one
   there is a separate edit, and the write is rolled back with what the reader said when the
   model stops reading. A model that already reads it, or a section without `--title`, is
   `cli/usage`."
  [args opts {:keys [cwd]}]
  (let [[model term & more] args
        _ (when (or more (nil? model) (nil? term))
            (cli-args/usage! "models" "add-field"
                             "`models add-field NAME TERM` needs a model and a field term"
                             {:args (vec args)}))
        model (str/trim (str model))
        ;; a term is a name; writing it as a Clojure keyword (`:desk/goal`) names the same one
        term (str/replace (str/trim (str term)) #"^:" "")
        placement (get placements (str (:placement opts)))
        _ (when-not placement
            (cli-args/usage! "models" "add-field"
                             "`models add-field` needs --placement frontmatter|title|section" {}))
        k (let [v (:key opts)] (when (and (string? v) (seq (str/trim v))) (str/trim v)))
        _ (when-not k
            (cli-args/usage! "models" "add-field"
                             "`models add-field` needs --key K: the key the field is read from" {}))
        title (let [v (:title opts)] (when (and (string? v) (seq (str/trim v))) (str/trim v)))
        _ (when (and (= :section placement) (not title))
            (cli-args/usage! "models" "add-field"
                             "a section field needs --title T: the title of its section" {}))
        ;; `--title` with another placement does nothing: saying so beats ignoring it
        _ (when (and title (not= :section placement))
            (cli-args/usage! "models" "add-field"
                             (str "--title names a section; a field read from " (name placement)
                                  " does not take one")
                             {:placement (name placement) :title title}))
        {:keys [status known file activity reason] :as res}
        (ops-models/add-field! (:sdk opts) cwd {:model model :term term :placement placement
                                                :key k :title title
                                                :actor (str (or (:by opts) "kimun-cli"))})]
    (case status
      :unknown (unknown-model model known)
      :already-read (cli-args/usage! "models" "add-field"
                                     (str "the model `" model "` already reads `" term "`")
                                     {:model model :field term})
      :no-fields-map (cli-args/usage! "models" "add-field"
                                      (str "the projection `" model "` has no `:fields` map to add to")
                                      {:model model})
      :rejected (env/failure (:type res)
                             (str "the field was not added, the model stays as it was: " reason)
                             {:model model :field term :file file} 3)
      :added (env/ok "models add-field"
                     {:data {:root (str cwd) :file file :model model :field term
                             :placement (name placement) :key k :title title
                             :added true :activity activity}}))))

(defn remove-field-cmd
  "`models remove-field NAME TERM`: stops the projection NAME from reading the field TERM, taking
   its entry out of the `:fields` map. The shape keeps the property — what changes is what the
   model reads —, and the write is rolled back, with the reason, when the project stops reading or
   when a shape is left with nothing to read that field (its `minCount` can no longer be met). A
   model that does not read TERM is `cli/usage`."
  [args opts {:keys [cwd]}]
  (let [[model term & more] args
        _ (when (or more (nil? model) (nil? term))
            (cli-args/usage! "models" "remove-field"
                             "`models remove-field NAME TERM` needs a model and a field term"
                             {:args (vec args)}))
        model (str/trim (str model))
        ;; a term is a name; writing it as a Clojure keyword (`:desk/goal`) names the same one
        term (str/replace (str/trim (str term)) #"^:" "")
        {:keys [status known file activity reason] :as res}
        (ops-models/remove-field! (:sdk opts) cwd {:model model :term term
                                                   :actor (str (or (:by opts) "kimun-cli"))})]
    (case status
      :unknown (unknown-model model known)
      :not-read (cli-args/usage! "models" "remove-field"
                                 (str "the model `" model "` does not read `" term "`")
                                 {:model model :field term})
      :not-an-entry (cli-args/usage! "models" "remove-field"
                                     (str "`" term "` is read but not written as an entry of the `:fields` map")
                                     {:model model :field term})
      :rejected (env/failure (:type res)
                             (str "the field was not removed, the model stays as it was: " reason)
                             {:model model :field term :file file} 3)
      :removed (env/ok "models remove-field"
                       {:data {:root (str cwd) :file file :model model :field term
                               :removed true :activity activity}}))))

(defn check-cmd
  "`models check [NAME]`: reads the documents the declared models link and says whether each one
   round-trips (`projection-report`). A document whose extraction or render loses something is
   `models/roundtrip` (3); a shape violation is `models/shape` (3). `NAME` limits it to one model."
  [args opts {:keys [cwd]}]
  (let [name (first args)
        _ (when (next args)
            (cli-args/usage! "models" "check" "`models check` takes at most one model name"
                             {:args (vec args)}))
        _ (when (some? name)
            (when (str/blank? (str/trim name))
              (cli-args/usage! "models" "check" "`models check` takes at most one model name" {:args (vec args)})))
        name (when (some? name) (str/trim name))
        {:keys [status known data warnings] n :count} (ops-models/check-models (:sdk opts) cwd name)]
    (case status
      :unknown (env/failure :models/unknown
                            (str "the project declares no projection named " (pr-str name))
                            {:projection name :known known} 1)
      :unreadable (env/failure :models/unreadable
                               (str n " document(s) cannot be read under their model")
                               data 3)
      :shape (env/failure :models/shape
                          (str n " shape violation(s) in the documents of the declared models")
                          data 3)
      :roundtrip (env/failure :models/roundtrip
                              (str n " document(s) cannot be read or written under their model")
                              data 3)
      :ok (env/ok "models check" {:data data :warnings warnings}))))

(defn dispatch
  "Runs subcommand `sub` of `models` (`list` or `show`)."
  [sub args opts ctx]
  (case sub
    "list" (list-cmd (vec args) opts ctx)
    "show" (show-cmd (vec args) opts ctx)
    "add-field" (add-field-cmd (vec args) opts ctx)
    "remove-field" (remove-field-cmd (vec args) opts ctx)
    "check" (check-cmd (vec args) opts ctx)
    (env/failure :cli/usage
                 (str (if sub (str "unknown subcommand `models " sub "`") "missing subcommand for `models`")
                      "; expected one of: add-field, check, list, remove-field, show")
                 {:group "models" :subcommand sub :known ["add-field" "check" "list" "remove-field" "show"]}
                 6)))
