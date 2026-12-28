(ns kimun.command.commands.publications
  "The `kimun publications` command group: the publications of the project (what kimun
   wrote in its database each time it read it after its sources changed), what the
   project said at one and what changed between two. Read-only; each is the SDK form
   of the same name (`publications`, `publication`, `publication-diff`) over a session
   kept in the database."
  (:require [clojure.string :as str]
            [kimun.command.args :as cli-args]
            [kimun.envelope.interface :as env]
            [kimun.out.interface.report :as report]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]))

(def usage
  "Usage lines of the `publications` group."
  ["kimun publications [list]                                    the publications of the project, oldest first"
   "kimun publications show PUB [--context C] [--about NAME]     what the project said at publication PUB"
   "kimun publications diff FROM TO [--context C] [--about NAME] what changed between two publications"])

(defn- usage! [sub message data]
  (cli-args/usage! "publications" sub (str "`publications " sub "` " message "; usage: " (str/join " · " usage)) data))

(defn- chosen
  "The SDK options of `--context` and `--about`, dropping the absent ones."
  [opts]
  (into {} (for [k [:context :about]
                 :let [v (get opts k)]
                 :when (and (string? v) (not (str/blank? v)))]
             [k (str/trim v)])))

(defn- asked
  "`{:root :value :warnings}` of `form` evaluated in a session of the project at `cwd`
   kept in its database, which is where the publications are."
  [opts cwd form]
  (project-session/with-project-session
   cwd
   (assoc (select-keys opts [:sdk :tolerant]) :read-only true)
   (fn [{:keys [root session] :as info}]
     {:root (str root)
      :value (:value (session/eval! session form))
      :warnings (project-session/warnings info)})))

(defn list-cmd
  "`publications [list]`: every publication of the project, oldest first, `{:n :at
   :commit :batch}` each, and `:report`, the answer as text (`kimun.out.report`)."
  [args opts {:keys [cwd]}]
  (when (seq args)
    (usage! "list" "takes no arguments" {:args (vec args)}))
  (let [{:keys [root value warnings]} (asked opts cwd '(publications))]
    (env/ok "publications list"
            {:warnings warnings
             :data (report/reported report/publications-list [:root root :count (count value) :publications value])})))

(defn show-cmd
  "`publications show PUB [--context C] [--about NAME]`: the statements of the project
   at publication PUB with the files each was read from."
  [args opts {:keys [cwd]}]
  (when-not (= 1 (count args))
    (usage! "show" "needs exactly one publication: its number (1 is the first), its batch or the start of its commit"
            {:args (vec args)}))
  (let [filters (chosen opts)
        {:keys [root value warnings]} (asked opts cwd (list 'publication (first args) filters))
        {:keys [publication statements contexts]} value]
    (env/ok "publications show"
            {:warnings warnings
             :data (report/reported report/publication-show
                             (concat [:root root
                                      :publication publication]
                                     (if (seq filters)
                                       [:filter filters]
                                       [:showing (str "only the statements read from project files; "
                                                      "--context C shows every statement of a context and --about NAME the ones naming a term, a relation or a file")])
                                     [:count (count statements)
                                      :statements statements
                                      :contexts contexts]))})))

(defn diff-cmd
  "`publications diff FROM TO [--context C] [--about NAME]`: the statements that
   appeared, disappeared, or gained or lost a source between two publications, and
   the files that changed."
  [args opts {:keys [cwd]}]
  (when-not (= 2 (count args))
    (usage! "diff" "needs two publications, FROM and TO: each its number (1 is the first), its batch or the start of its commit"
            {:args (vec args)}))
  (let [filters (chosen opts)
        {:keys [root value warnings]} (asked opts cwd (list 'publication-diff (first args) (second args) filters))]
    (env/ok "publications diff"
            {:warnings warnings
             ;; in the order it is read: between which two, why, how much, what
             :data (report/reported report/publication-diff
                             (concat [:root root
                                      :from (:from value)
                                      :to (:to value)]
                                     (when (seq filters) [:filter filters])
                                     [:files-changed (:files-changed value)
                                      :declarations-changed (:declarations-changed value)
                                      :summary (array-map :appeared (count (:appeared value))
                                                          :disappeared (count (:disappeared value))
                                                          :changed (count (:changed value)))
                                      :appeared (:appeared value)
                                      :disappeared (:disappeared value)
                                      :changed (:changed value)]))})))

(def spec
  "Options of the `publications` group."
  {:about {:ref "NAME" :desc "publications show/diff: only the statements naming this term, relation or file"}
   :context {:ref "NAME" :desc "declare add: create the file given by --to with (ns NAME) when it does not exist; check: the context whose shapes judge the facts; publications show/diff: only the statements of this context"}})

(def commands
  "Subcommand name -> handler fn."
  {"list" list-cmd
   "show" show-cmd
   "diff" diff-cmd})

(defn dispatch
  "Runs subcommand `sub` of `publications` (`list`, `show` or `diff`; none is `list`)."
  [sub args opts ctx]
  (if-let [f (get commands (or sub "list"))]
    (f (vec args) opts ctx)
    (env/failure :cli/usage
                 (str "unknown subcommand `publications " sub "`; expected one of: " (str/join ", " (sort (keys commands)))
                      ". usage: " (str/join " · " usage))
                 {:group "publications" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
