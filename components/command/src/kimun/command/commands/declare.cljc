(ns kimun.command.commands.declare
  "The `kimun declare` group: option table, dispatch and answers. The operations are
   `kimun.declaration-files.core`; every command is `(fn [args opts ctx] envelope)`, `ctx` being
   `{:env env :cwd cwd}`."
  (:require [clojure.string :as str]
            [kimun.command.args :as args]
            [kimun.envelope.interface :as env]
            [kimun.project-session.interface :as project-session]
            [kimun.support.interface.support :as support]
            [kimun.declaration-files.interface.declaration-files :as ops]))

(def spec
  "Options of the `declare` group (merged by `kimun.command.core`): `--context`,
   `--to`, `--path`, `--by`, `--entry`, `--exact`, `--proposition`,
   `--declared-only`, `--check`, and `--require`."
  {:to {:ref "FILE" :desc "declare add/remove: declaration file under the project to append to or remove a form from"}
   :path {:ref "PATH" :desc "declare about: project file path relative to working directory"}
   :context {:ref "NAME" :desc "declare add: create the file given by --to with (ns NAME) when it does not exist; check: the context whose shapes judge the facts; publications show/diff: only the statements of this context"}
   :require {:ref "NS" :desc "declare add: a context the new file requires, vocab.X under the alias X (with --context; repeatable)" :coerce [:string]}
   :by {:ref "NAME" :desc "declare add: the author the form is signed with (default: $KIMUN_AUTHOR, else git config user.name, else kimun-<entry>)"}
   :entry {:ref "NAME" :desc "declare add: the entry writing (cli, mcp…); names the last-resort author kimun-NAME (default cli)"}
   :exact {:desc "declare about: only the term itself, not the more specific ones (UI.view.dashboard under UI.view)" :coerce :boolean}
   :proposition {:ref "ID" :desc "declare about: inspect a proposition by canonical ID and propositions referencing it"}
   :declared-only {:desc "declare read: do not run the readers of (reading …); only what the declarations say" :coerce :boolean}
   :check {:desc "declare generate: do not write; say which generated files differ from what their recipe gives today (exit 3 if any)" :coerce :boolean}})

(defn- answer
  "The `env/ok` envelope of `command` for operation body `b`, keeping the body's metadata."
  [command b]
  (vary-meta (env/ok command b) merge (meta b)))

(defn- projection-rows
  "The problems of the documents the `def-projection`s of the project read, nil without any
   projection. A `:projection-problems` in `ctx` answers them from a session already open."
  [opts {:keys [cwd projection-problems]}]
  (let [root (str (project-session/project-root (or cwd ".")))]
    (when (some #(str/includes? (:text %) "def-projection") (project-session/project-sources root))
      (seq (if projection-problems
             (projection-problems)
             (project-session/with-read-session
              root {:sdk (:sdk opts)}
              (fn [{:keys [session]}] (project-session/projection-problems session))))))))

(defn read-files
  "`declare read`: see `kimun.declaration-files.core/read-files`. Of the whole project, its
   `:reading-errors` also has the problems of the documents projections read."
  [files opts ctx]
  (let [body (ops/read-files files opts ctx)
        rows (when (and (empty? files) (not (:declared-only opts))) (projection-rows opts ctx))]
    (answer "declare read"
            (if rows
              (-> body
                  (update-in [:data :reading-errors] #(into (vec %) rows))
                  (as-> b (assoc-in b [:data :summary :reading-errors] (count (get-in b [:data :reading-errors])))))
              body))))

(defn anchors-of
  "`declare anchors`: see `kimun.declaration-files.core/anchors`."
  [files opts ctx]
  (answer "declare anchors" (ops/anchors files opts ctx)))

(defn add-form
  "`declare add`: see `kimun.declaration-files.core/add-form!`."
  [argv opts ctx]
  (answer "declare add" (ops/add-form! argv opts ctx)))

(defn remove-form
  "`declare remove`: see `kimun.declaration-files.core/remove-form!`."
  [argv opts ctx]
  (answer "declare remove" (ops/remove-form! argv opts ctx)))

(defn terms-of
  "`declare terms`: see `kimun.declaration-files.core/terms`."
  [files opts ctx]
  (answer "declare terms" (ops/terms files opts ctx)))

(defn about-of
  "`declare about`: see `kimun.declaration-files.core/about`. Of the whole project,
   `--proposition ID` also answers `:certainty`, the SDK `(certainty \"prop:ID\")` (how it
   stands and since which publication it is said, or where it stopped), and `:backing`,
   `(backing {:node \"prop:ID\"})`: each support with its file, part, lines, text and the
   publication since which it is said; `--path PATH` answers `:backing` with the ones in
   that file. The forms run in a read-only session in memory and the publications are
   read from the database the project already has (`project-session/statement-history`):
   this command writes nothing, so without a database there is no `:since`."
  [argv opts {:keys [cwd] :as ctx}]
  (let [{:keys [data] :as said} (ops/about argv opts ctx)
        whole? (empty? (:files data))
        id (:proposition data)
        said (cond
               (and whole? id)
               (let [node (str "prop:" id)
                     [c ss] (project-session/eval-ro (:sdk opts) cwd (list 'certainty node) (list 'backing {:node node}))
                     h (project-session/statement-history cwd (cons id (map :proposition ss)))
                     c (cond
                         (nil? h) c
                         (= :not-said (:state c)) (support/unsaid (:ref c) id h)
                         c (support/dated-certainty c id (into {} (map (juxt :ref :proposition)) ss) h))]
                 (update said :data #(cond-> (assoc % :backing (support/dated-supports ss (or h {})))
                                       c (assoc :certainty c))))

               (and whole? (:path data))
               (let [[ss] (project-session/eval-ro (:sdk opts) cwd (list 'backing {:path (:path data)}))
                     h (project-session/statement-history cwd (map :proposition ss))]
                 (update said :data assoc :backing (support/dated-supports ss (or h {}))))

               :else said)]
    (when (and (:path data) (empty? (:results data)))
      (env/notice! (str "nothing in the declarations of " (:root data) " names or reaches " (:path data))))
    (answer "declare about" said)))

(defn members-of
  "`declare members`: see `kimun.declaration-files.core/members`."
  [argv opts ctx]
  (answer "declare members" (ops/members argv opts ctx)))

(defn generate-of
  "`declare generate [--check]`: see `kimun.declaration-files.core/generate!`. With `--check`, any file
   that differs from what its recipe gives today is the failure `declare/generated-differs` (3)."
  [argv opts ctx]
  (let [{:keys [data check?]} (ops/generate! argv opts ctx)
        files (:files data)
        bad (remove #(= :same (:status %)) files)]
    (if (and check? (seq bad))
      (env/failure :declare/generated-differs
                   (str (count bad) " of " (count files)
                        " generated files differ from what their recipes give today: "
                        (str/join ", " (map #(str (:path %) " " (name (:status %))) bad)))
                   data 3)
      (env/ok (if check? "declare generate --check" "declare generate") {:data data}))))

(defn preview-of
  "`declare preview`: see `kimun.declaration-files.core/preview`."
  [argv opts ctx]
  (answer "declare preview" (ops/preview argv opts ctx)))

(def commands
  "Subcommand name → command fn `(fn [args opts ctx] envelope)`."
  {"read" read-files "anchors" anchors-of "add" add-form "remove" remove-form
   "terms" terms-of "about" about-of "members" members-of "generate" generate-of "preview" preview-of})

(defn dispatch
  "Runs subcommand `sub` of the `declare` group. `args` are the tokens after
   the subcommand; an unknown or missing subcommand is the failure `cli/usage`."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (args/usage! "declare" sub (str "unknown `declare` command: " (or sub "(none)") "; known: read, anchors, add, remove, terms, about, members, generate, preview") {})))
