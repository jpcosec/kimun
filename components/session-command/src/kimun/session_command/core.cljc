(ns kimun.session-command.core
  "The commands a session offers: the built-in groups (`eval`, `plugins`, `types`, `view`) and
   those a project declares, run from the CLI or listed as MCP tools."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.ast-compact.interface :as ast-compact]
            [kimun.kernel.interface.err :as err]
            [kimun.notation.interface.spec-export :as spec-export]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.envelope.interface :as envelope]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.typing.interface.typing :as typing]))

(def spec
  "Shared `babashka.cli` option specifications for `eval`, `repl`, `plugins`,
   and `types` plugin groups."
  {:memory {:desc "Keep the db in memory only; by default it is also stored in the project's database" :coerce :boolean}
   :engine {:ref "KIND" :desc "Where the session is kept: `memory`, `database` or `auto` (the database)"}
   :cluster {:desc "Group inferred AST structures across files (`types compact`)" :coerce :boolean}
   :read-only {:desc "Reject expressions that mutate the DB (`eval --read-only`)" :coerce :boolean}
   :no-reading {:desc "Skip `(reading ...)` project scan when opening the session" :coerce :boolean}
   :tolerant {:desc "Isolate broken declaration files and missing includes instead of aborting" :coerce :boolean}
   :stdin {:desc "Read S-expression code from stdin (`eval --stdin`)" :coerce :boolean}
   :file {:alias :f :ref "FILE" :desc "Read input/query from FILE (`eval`, `sparql`)"}
   :min-run {:ref "N" :desc "Minimum consecutive block run length collapsed by `types compact` (default 3)"}
   :view {:ref "NAME|EDN" :desc "A declared view name or an EDN view spec (`view export`)"}
   :notation {:ref "ID" :desc "Notation id to draw the view with (`view export`)"}
   :out {:ref "FILE" :desc "File under the project root to write (`view export`)"}})

(defn eval-command
  "Evaluates expression `args` (or `-f FILE`, or `--stdin`) against a live
   project session (`kimun eval` and direct `kimun '(...)'`). Respects
   `--read-only`, `--engine`, `--memory`, and `--no-reading`."
  [args opts {:keys [cwd]}]
  (let [file-arg (or (:file opts) (:f opts))
        code (cond
               (and (string? file-arg) (not (str/blank? file-arg)))
               (let [p (let [raw (fs/path file-arg)]
                         (if (fs/absolute? raw) raw (fs/path cwd raw)))]
                 (when-not (fs/regular-file? p)
                   (err/raise :file/not-found (str "S-expression file not found: " file-arg) {:file file-arg}))
                 (str/trim (slurp (str p))))

               (:stdin opts)
               (str/trim (slurp *in*))

               :else
               (str/trim (str/join " " args)))]
    (when (str/blank? code)
      (err/raise :cli/usage "`eval` needs a Clojure S-expression (inline, -f FILE, or --stdin), e.g. `kimun '(summary)'`" {:group "eval"}))
    (project-session/with-project-session cwd opts
      (fn [{:keys [root session declaration-errors] :as info}]
        (let [before (:db (session/snapshot session))
              {:keys [value db]} (session/eval! session code)
              backend (project-session/session-backend session)]
          (if (and (:read-only opts) (not= before db))
            (envelope/failure :eval/read-only
                              "expression attempted to mutate the DB in --read-only mode"
                              {:backend backend}
                              3)
            (envelope/ok "eval"
                         {:warnings (project-session/warnings info)
                          :data (cond-> {:root (str root)
                                         :backend backend
                                         :value (envelope/safe-data value)
                                         :summary (db/summary db)}
                                  (seq declaration-errors)
                                  (assoc :declaration-errors (envelope/safe-data declaration-errors)))})))))))

(defn- sanitize-tool-part
  "Normalizes a plugin or command name segment into an MCP-safe identifier."
  [s]
  (-> (str s)
      (str/replace #"[^A-Za-z0-9_]+" "_")
      (str/replace #"^_+|_+$" "")))

(defn plugin-catalog
  "Returns sorted plugin descriptors merged from `base-plugins` and governed
   plugins loaded in `db`."
  [db]
  (let [cmds-by-plugin (group-by :plugin (vals (db/commands db)))
        ps (db/plugins db)]
    (->> (sort (keys ps))
         (mapv (fn [pname]
                 (let [p (get ps pname)
                       cmds (mapv (fn [c]
                                    (cond-> {:name (:name c)
                                             :doc (get-in c [:spec :doc])
                                             :read-only (boolean (get-in c [:spec :read-only]))}
                                      (get-in c [:spec :mcp]) (assoc :mcp (get-in c [:spec :mcp]))
                                      (:at c) (assoc :at (:at c))))
                                  (sort-by :name (get cmds-by-plugin pname)))
                       origin (if (= "base" (:context p)) :base :governed)]
                   (cond-> {:name pname
                            :origin origin
                            :doc (get-in p [:spec :doc])
                            :commands cmds}
                     (:at p) (assoc :at (:at p)))))))))

(defn plugins-dispatch
  "Dispatches `kimun plugins [list|show NAME]`."
  [sub args opts {:keys [cwd]}]
  (let [action (or sub "list")]
    (when (and (contains? #{"list"} action) (seq args))
      (err/raise :cli/usage (str "`plugins " action "` takes no arguments, got " (pr-str (vec args)))
                 {:group "plugins" :subcommand action :args (vec args)}))
    (project-session/with-project-session cwd (assoc opts :no-reading true)
      (fn [{:keys [root session]}]
        (let [db (:db (session/snapshot session))
              cat (plugin-catalog db)]
          (case action
            "list"
            (let [freqs (frequencies (map :origin cat))]
              (envelope/ok "plugins list"
                           {:data {:root (str root)
                                   :plugins cat
                                   :summary {:total (count cat)
                                             :base (get freqs :base 0)
                                             :governed (get freqs :governed 0)}}}))

            "show"
            (let [nm (first args)]
              (when (str/blank? nm)
                (err/raise :cli/usage "`plugins show` needs a plugin NAME" {:group "plugins" :subcommand "show"}))
              (if-let [entry (first (filter #(= nm (:name %)) cat))]
                (envelope/ok "plugins show" {:data (assoc entry :root (str root))})
                (envelope/failure :plugins/missing
                                  (str "unknown plugin: `" nm "`")
                                  {:plugin nm}
                                  1)))

            (envelope/failure :cli/usage
                              (str "unknown subcommand `plugins " action "`; expected: list, show")
                              {:group "plugins" :subcommand action :known ["list" "show"]}
                              6)))))))

(defn- compact-paths
  "Resolves target paths (all project paths when none given) for `types compact`."
  [root args]
  (if (seq args)
    (mapv (fn [a]
            (let [abs (if (fs/absolute? a) (fs/path a) (fs/path root a))
                  norm (fs/normalize abs)]
              (when-not (fs/regular-file? norm)
                (err/raise :types/missing (str "file not found: " a) {:path a}))
              (let [rel (if (fs/starts-with? norm root)
                          (str/replace (str (fs/relativize root norm)) "\\" "/")
                          (str norm))]
                {:path rel :text (slurp (str norm))})))
          args)
    (into []
          (keep (fn [rel]
                  (let [p (fs/path root rel)]
                    (when (fs/regular-file? p)
                      {:path rel :text (slurp (str p))}))))
          (project-session/repo-files root))))

(defn- parse-min-run
  "Parses `--min-run N` integer >= 1 (default 3) or raises `:cli/usage`."
  [opts]
  (if-let [v (:min-run opts)]
    (let [n (if (integer? v) v (parse-long (str v)))]
      (if (and n (>= n 1))
        n
        (err/raise :cli/usage (str "--min-run must be an integer >= 1, got " (pr-str v)) {:option "min-run"})))
    3))

(defn types-dispatch
  "Dispatches `kimun types [list|check|compact]`."
  [sub args opts {:keys [cwd]}]
  (let [action (or sub "list")]
    (when (and (= "list" action) (seq args))
      (err/raise :cli/usage (str "`types list` takes no arguments, got " (pr-str (vec args)))
                 {:group "types" :subcommand action :args (vec args)}))
    (case action
      "list"
      (project-session/with-project-session cwd (assoc opts :no-reading true)
        (fn [{:keys [root session]}]
          (let [db (:db (session/snapshot session))
                types-m (db/types db)
                bindings (db/typed-nodes db)]
            (envelope/ok "types list"
                         {:data {:root (str root)
                                 :types types-m
                                 :bindings bindings
                                 :summary {:types (count types-m)
                                           :bindings (count bindings)}}}))))

      "check"
      (project-session/with-project-session cwd opts
        (fn [{:keys [root session]}]
          (let [db (:db (session/snapshot session))
                res (typing/validate host/host db {:read-now (project-session/project-reader root)
                                                      :paths (project-session/repo-files root)})
                data (assoc res :root (str root))]
            (if (:ok? res)
              (envelope/ok "types check" {:data data})
              (envelope/failure :types/invalid
                                (str (:invalid res) " of " (:checked res) " typed targets failed validation")
                                data
                                3)))))

      "compact"
      (let [root (project-session/project-root cwd)
            min-run (parse-min-run opts)
            items (compact-paths root args)
            compacted (mapv (fn [{:keys [path text]}]
                              (assoc (ast-compact/compact-ast host/host path text {:min-run min-run})
                                     :structure (ast-compact/infer-structure host/host path text)))
                            items)
            cluster? (or (:cluster opts) (> (count items) 1))
            data (cond-> {:root (str root)
                          :files compacted
                          :summary {:files (count compacted)
                                    :original-blocks (reduce + (map :original-blocks compacted))
                                    :compacted-nodes (reduce + (map :compacted-nodes compacted))}}
                   cluster? (assoc :clusters (ast-compact/cluster-structures host/host items)))]
        (envelope/ok "types compact" {:data data}))

      (envelope/failure :cli/usage
                        (str "unknown subcommand `types " action "`; expected: list, check, compact")
                        {:group "types" :subcommand action :known ["list" "check" "compact"]}
                        6))))

(defn- view-arg
  "The view of `kimun view export --view V`: an EDN spec map when `V` starts
   with `{` (read as data, never evaluated), else a declared view name."
  [v]
  (when-not (and (string? v) (not (str/blank? v)))
    (err/raise :cli/usage "`view export` needs --view NAME or --view '{EDN spec}'" {:group "view"}))
  (if (str/starts-with? (str/triml v) "{")
    (let [m (err/rescue-any (fn [e] (err/raise :cli/usage (str "--view is not an EDN map: " (ex-message e)) {:group "view" :view v}))
                            (edn/read-string v))]
      (when-not (map? m)
        (err/raise :cli/usage "--view must be a view name or an EDN map" {:group "view" :view v}))
      m)
    (str/trim v)))

(defn view-dispatch
  "Dispatches `kimun view export --view NAME|EDN --notation ID [--out FILE]`:
   the specIR spec YAML of the view drawn with the notation, checked by
   reading it back (SDK `export-check`), written to FILE confined under the
   project root, or returned as `:yaml` without `--out`. Either way the data
   carries `:projection` (rules, what it conserves and `:lost`, what the spec
   did not keep); losing some relations is a warning, losing all of them
   raises `:export/all-relations-lost` and writes nothing."
  [sub _args opts {:keys [cwd]}]
  (if (not= "export" sub)
    (envelope/failure :cli/usage
                      (str "unknown subcommand `view " sub "`; expected: export")
                      {:group "view" :subcommand sub :known ["export"]}
                      6)
    (let [x (view-arg (:view opts))
          nid (:notation opts)
          _ (when-not (and (string? nid) (not (str/blank? nid)))
              (err/raise :cli/usage "`view export` needs --notation ID" {:group "view"}))
          out (:out opts)]
      (project-session/with-project-session cwd (assoc opts :read-only true)
        (fn [{:keys [root session]}]
          (let [target (when (some? out) (authoring/safe-project-path root (str out) {:must-exist? false}))
                {:keys [yaml projection]} (spec-export/refuse-total-loss!
                                           (:value (session/eval! session (pr-str (list 'export-check (list 'quote x) (str nid))))))
                data {:root (str root) :notation (str nid) :bytes (count (.getBytes ^String yaml "UTF-8"))
                      :projection projection}]
            (if target
              (do (some-> (fs/parent (:abs target)) fs/create-dirs)
                  (spit (str (:abs target)) yaml)
                  (envelope/ok "view export" {:data (assoc data :out (:rel target))}))
              (envelope/ok "view export" {:data (assoc data :yaml yaml)}))))))))

(defn dispatch-governed-in-session
  "Looks up and executes governed plugin command (`group` / `sub`) against an
   already-open `session`. Returns `nil` when `group` is not declared in
   `session`, or an envelope map when `group` exists."
  [session group sub args opts ctx]
  (let [{:keys [db handlers]} (session/snapshot session)
        known? (boolean (or (get (db/plugins db) group)
                            (some #(str/starts-with? % (str group "/")) (keys handlers))))]
    (when known?
      (let [cmd-names (set (map (comp :name val) (db/commands db group)))
            chosen-sub (cond
                         (some? sub) sub
                         (contains? handlers (str group "/default")) "default"
                         (contains? handlers (str group "/run")) "run"
                         (= 1 (count cmd-names)) (first cmd-names)
                         :else nil)
            cmd-key (str group "/" chosen-sub)]
        (cond
          (nil? chosen-sub)
          (envelope/failure :cli/usage
                            (str "missing subcommand for plugin `" group "`; known: " (str/join ", " (sort cmd-names)))
                            {:group group :known (vec (sort cmd-names))}
                            6)

          (not (contains? handlers cmd-key))
          (envelope/failure :cli/usage
                            (str "unknown subcommand `" group " " chosen-sub "`; known: " (str/join ", " (sort cmd-names)))
                            {:group group :subcommand chosen-sub :known (vec (sort cmd-names))}
                            6)

          :else
          (let [res (session/dispatch! session group chosen-sub (vec args) (dissoc opts :sdk) ctx)]
            (if (and (map? res) (boolean? (:ok res)) (contains? res :command))
              res
              (envelope/ok (str group " " chosen-sub)
                           {:data (envelope/safe-data res)}))))))))

(defn dispatch-governed
  "Looks up and executes a project-governed plugin command (`group` / `sub`) in
   `<root>/kimun/` or pinned via `kimun.lock.edn`. First checks lightweight
   metadata (`:no-reading true :memory true`) so unknown commands short-circuit
   to `nil` without opening the database or scanning project files."
  [group sub args opts {:keys [cwd] :as ctx}]
  (let [root (project-session/project-root cwd)]
    (when (project-session/has-project-sources? root)
      (let [exists? (project-session/with-project-session cwd (assoc opts :no-reading true :memory true)
                      (fn [{:keys [session]}]
                        (let [{:keys [db handlers]} (session/snapshot session)]
                          (boolean (or (get (db/plugins db) group)
                                       (some #(str/starts-with? % (str group "/")) (keys handlers)))))))]
        (when exists?
          (project-session/with-project-session cwd opts
            (fn [{:keys [session]}]
              (dispatch-governed-in-session session group sub args opts ctx))))))))

(defn- mcp-schema-for
  "Builds an MCP JSON Schema object for a governed plugin command spec."
  [cmd-spec]
  (let [mcp-cfg (:mcp cmd-spec)
        arg-key (when (map? mcp-cfg) (:arg mcp-cfg))
        props (cond
                (and (map? mcp-cfg) (map? (:properties mcp-cfg)))
                (:properties mcp-cfg)

                (string? arg-key)
                {(keyword arg-key) {:type "string" :description (or (:arg-doc mcp-cfg) (str arg-key " argument"))}}

                :else
                {:args {:type "array" :items {:type "string"} :description "Positional CLI arguments for the plugin command"}})
        req (when (and (map? mcp-cfg) (seq (:required mcp-cfg)))
              (vec (:required mcp-cfg)))]
    (cond-> {:type "object" :properties props :additionalProperties false}
      (seq req) (assoc :required req))))

(defn governed-mcp-tools
  "Discovers governed plugin commands under `<cwd>/kimun/` or `kimun.lock.edn`
   marked `:mcp` truthy and returns MCP tool table entries
   `{:name :read-only :description :inputSchema :argv}`. `sdk` is the SDK of the
   session that reads them."
  [cwd sdk]
  (let [root (project-session/project-root cwd)]
    (if-not (project-session/has-project-sources? root)
      []
      (try
        (project-session/with-project-session cwd {:no-reading true :memory true :sdk sdk}
          (fn [{:keys [session]}]
            (let [db (:db (session/snapshot session))]
              (vec (for [[_ {:keys [plugin name spec context]}] (sort-by key (db/commands db))
                         :when (and (:mcp spec) (not= "base" context))]
                     (let [mcp-cfg (:mcp spec)
                           arg-key (when (map? mcp-cfg) (:arg mcp-cfg))
                           tname (str "kimun_" (sanitize-tool-part plugin) "_" (sanitize-tool-part name))]
                       {:name tname
                        :read-only (boolean (get spec :read-only true))
                        :description (or (:doc spec) (str "Governed plugin command `" plugin " " name "`"))
                        :inputSchema (mcp-schema-for spec)
                        :argv (fn [a]
                                (let [extra (cond
                                              (string? arg-key) (when-let [v (get a arg-key)] [(str v)])
                                              :else (vec (get a "args")))]
                                  (into [plugin name] extra)))}))))))
        (catch #?(:clj Throwable :cljs :default) _
          [])))))
