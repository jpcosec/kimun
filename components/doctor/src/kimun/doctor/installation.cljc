(ns kimun.doctor.installation
  "The diagnosis of the installation (`kimun doctor`), in any directory: the version of
   kimun, the tree-sitter pod it reads code with, the Python of the rule engine and its
   packages, the local database of the directory (whether it can be read and written, its
   schema, what was left of older ones), the resident, and whether a project is here. One
   row per component, `present`, `missing`, `broken`, `absent` (not there, and nothing is
   wrong) or `unchecked`, with what repairs it. It reads nothing of what a project says:
   that is `kimun.doctor.base`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.git.interface :as git]
            [kimun.graph-store.interface :as graph-store]
            [kimun.host.interface :as host]
            [kimun.project-session.interface :as project-session]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.surface.interface :as surface]
            [kimun.tree-sitter.interface :as tree-sitter]))

(def states
  "What a row says of its component. `missing` is a component kimun needs and does not
   find; `broken`, a local database that cannot be written; `absent`, something that is not
   there and does not have to be (a project, a resident, a database nobody made yet);
   `unchecked`, one that could not be looked at."
  #{"present" "missing" "broken" "absent" "unchecked"})

(def ^:private engine-timeout-ms
  "How long the rule engine has to say its versions."
  30000)

(defn- kimun-row
  "The version of kimun and of what runs it."
  []
  (let [{:keys [version kernel git bb]} (surface/version-data)]
    {:component "kimun"
     :state "present"
     :detail (str version " (kernel " kernel ", build " git "), running on "
                  (if (host/babashka?)
                    (str "Babashka " bb)
                    (str "Java " (System/getProperty "java.version"))))}))

(defn- pod-row
  "The tree-sitter pod the lookup of `opts` resolves (`tree-sitter/resolved-pod`), and
   whether this process loaded one."
  [opts]
  (let [{:keys [found? path source candidates]} (tree-sitter/resolved-pod opts)
        looked (str/join "; " (map #(str (name (:source %)) " " (:path %)) candidates))
        dangling (first (filter #(and (= :env (:source %)) (not (:exists? %))) candidates))
        loaded? (and found? (try (tree-sitter/available?) (catch Throwable _ false)))
        repair "kimun pod install (or point KIMUN_POD at the pod executable; in a kimun checkout: bb pod)"]
    (cond
      (not found?)
      {:component "pod" :state "missing" :repair repair
       :detail (str "the tree-sitter pod kimun reads code and Markdown with is nowhere it is looked for: " looked)}

      (not loaded?)
      {:component "pod" :state "missing" :repair repair
       :detail (str "found at " path " (" (name source) ") but it did not load")}

      :else
      {:component "pod" :state "present" :path path
       :detail (str path " (" (name source) ")"
                    (when dangling
                      (str "; KIMUN_POD points at " (:path dangling) ", which does not exist")))})))

(defn- python-row
  "The Python of the rule engine (`semantic/python-path`): whether it is there and answers
   with its packages."
  []
  (let [python (semantic/python-path)
        repair (str "point KIMUN_SEMANTIC_PYTHON at a Python with rdflib, owlrl, pyshacl and pyoxigraph"
                    " (in a kimun checkout: bb semantic-env)")
        row {:component "python" :path python}]
    (if-not (fs/exists? python)
      (assoc row :state "missing" :repair repair
             :detail (str "the rule engine (SHACL, SPARQL, OWL) has no interpreter at " python))
      (try
        (let [{:keys [python rdflib owlrl pyshacl pyoxigraph]}
              (semantic/health (semantic/engine {:timeout-ms engine-timeout-ms}))]
          (assoc row :state "present"
                 :detail (str (:path row) ": Python " python ", pyshacl " pyshacl ", rdflib " rdflib
                              ", owlrl " owlrl ", pyoxigraph " pyoxigraph)))
        (catch Throwable e
          (if (= :semantic/timeout (:type (ex-data e)))
            (assoc row :state "unchecked" :detail (ex-message e))
            (assoc row :state "missing" :repair repair
                   :detail (str "the interpreter at " python " did not start the rule engine: "
                                (or (ex-message e) (pr-str e))))))))))

(defn- writable?
  "True when `dir`, or the nearest directory above it that exists, can be written."
  [dir]
  (let [there (first (filter fs/exists? (take-while some? (iterate fs/parent (fs/absolutize dir)))))]
    (boolean (and there (fs/writable? there)))))

(defn- set-aside
  "The databases under `dir` that could not be read and were moved aside."
  [dir]
  (if (fs/directory? dir)
    (vec (sort (map str (fs/glob dir "*/*.unreadable-*"))))
    []))

(defn- read-database
  "Opens the database of `config` and counts its publications: `{:publications n}`,
   `{:locked why}` when another process holds it, or `{:unread why}`."
  [config]
  (try
    (let [store (graph-store/open-store config)]
      (try {:publications (count (graph-store/publications store))}
           (finally (graph-store/release-store! store))))
    (catch Throwable e
      (if (= :database/locked (:type (ex-data e)))
        {:locked (ex-message e)}
        {:unread (or (ex-message e) (pr-str e))}))))

(defn- database-row
  "The local database of the project at `root`, and the findings about what is kept
   there: `[row findings]`."
  [root]
  (let [dir (str (project-session/database-dir root))
        branch (project-session/branch root)
        config {:dir dir :branch branch}
        before (set-aside dir)
        stored? (graph-store/stored? config)
        read (when stored? (read-database config))
        aside (set-aside dir)
        error (graph-store/publish-error dir branch)
        findings (cond-> []
                   (fs/directory? (fs/path root ".kimun" "datalevin"))
                   (conj {:severity :expected
                          :category :store
                          :code "store/obsolete"
                          :doc ".kimun/datalevin"
                          :detail ".kimun/datalevin is no longer used and can be deleted; the database is rebuilt from the files"})
                   error
                   (conj {:severity :repairable
                          :category :store
                          :code "store/not-written"
                          :doc dir
                          :detail (str "not stored in the database: " error)
                          :repair "the next command writes it again; delete the directory to rebuild it from the files"})
                   (seq aside)
                   (conj {:severity :expected
                          :category :store
                          :code "store/set-aside"
                          :doc (first aside)
                          :detail (str (count aside) " database(s) that could not be read were moved aside and can be deleted: "
                                       (str/join ", " aside))}))
        schema (str "schema version " graph-store/schema-version)
        row (cond
              (not (writable? dir))
              {:state "broken" :repair "make the directory writable, or point XDG_CACHE_HOME at one that is"
               :detail (str dir " cannot be written, so nothing kimun reads is kept")}

              error
              {:state "broken" :repair "the next command writes it again; delete the directory to rebuild it from the files"
               :detail (str "the last publication was not written to " dir ": " error)}

              (not stored?)
              {:state "absent"
               :detail (str "none yet at " dir " (" schema "): kimun makes it the first time it stores what a project here says")}

              (:locked read)
              {:state "unchecked" :detail (str dir ": " (:locked read))}

              (:unread read)
              {:state "broken" :repair "delete the directory: the database is rebuilt from the files"
               :detail (str dir " cannot be read: " (:unread read))}

              :else
              {:state "present"
               :detail (str dir ": branch " branch ", " (:publications read) " publication"
                            (when (not= 1 (:publications read)) "s") ", " schema
                            (when (not= before aside)
                              "; it could not be read as it was (another schema version, or damaged), so it was moved aside and started again: the next command fills it from the files"))})]
    [(assoc row :component "database" :path dir) findings]))

(defn- resident-row
  "Whether this command is answered by the resident of the project, from what the
   process shares with its commands (`service`)."
  [root service]
  (if-let [socket (:socket service)]
    {:component "resident" :state "present" :socket socket
     :detail (str "this command ran in the resident of " root " (pid " (.pid (java.lang.ProcessHandle/current))
                  ", socket " socket "); `kimun resident status` says more, `kimun resident stop` ends it")}
    {:component "resident" :state "absent"
     :detail "this command ran in a process of its own, with no resident; `kimun resident status` says whether one runs"}))

(defn- project-row
  "Whether a project is at `root`: its declarations and the git repository it is in, as
   `[row project]`."
  [root]
  (let [here? (project-session/has-project-sources? root)
        n (count (when here? (project-session/project-sources root)))
        repo (try (git/repo-root root) (catch Exception _ nil))
        project {:here? here? :root root :declarations n :git repo}]
    [(if here?
       {:component "project" :state "present"
        :detail (str n " declaration file" (when (not= 1 n) "s") " under " root "/kimun, "
                     (if repo
                       (str "inside the git repository " repo)
                       "not inside a git repository: its publications carry no commit and `kimun check` skips what git versions")
                     "; what it says and whether it holds: `kimun check`")}
       {:component "project" :state "absent"
        :detail (str "no project here: " root " has no kimun/*.clj declarations"
                     (when repo (str " (git repository " repo ")"))
                     ". `kimun help start` says how to start one")})
     project]))

(defn diagnose
  "The installation as seen from directory `cwd`: `{:root :verdict :complete? :components
   [{:component :state :detail :repair}] :project {:here? :root :declarations :git}
   :findings [..]}`. `:verdict` is `incomplete` when a component is `missing`, else `store`
   when the local database is `broken`, else `complete`; a project that is absent, a
   resident that does not run and a database nobody made yet leave it complete.
   `:findings` are what is kept of the store, with the codes `kimun doctor` always gave
   them. `opts`: `:service`, what the process shares with its commands; `:pod-opts`, the
   lookup of the pod (default: the environment of the caller)."
  ([cwd] (diagnose cwd {}))
  ([cwd {:keys [service pod-opts env]}]
   (let [root (str (project-session/project-root (or cwd ".")))
         [database findings] (database-row root)
         [project-row project] (project-row root)
         components [(kimun-row)
                     (pod-row (merge {:env (or env (host/env-map))} pod-opts))
                     (python-row)
                     database
                     (resident-row root service)
                     project-row]
         has? (fn [state] (some #(= state (:state %)) components))
         verdict (cond (has? "missing") "incomplete"
                       (has? "broken") "store"
                       :else "complete")]
     {:root root
      :verdict verdict
      :complete? (= "complete" verdict)
      :components components
      :project project
      :findings findings})))
