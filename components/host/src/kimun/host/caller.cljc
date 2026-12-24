(ns kimun.host.caller
  "Who is asking: the environment and working directory of the caller of a command, and the
   turn of the process that runs it. The service binds them per request, so what a component
   reads is the client's and not the service's; a process that serves itself reads its own.")

(def ^:dynamic *env*
  "The environment map of the caller, or nil: the one of this process."
  nil)

(def ^:dynamic *cwd*
  "The working directory of the caller, or nil: the one of this process."
  nil)

(defn getenv
  "The variable `k` of the caller, or nil."
  [k]
  (if *env* (get *env* k) (System/getenv k)))

(defn env-map
  "Every variable of the caller."
  []
  (or *env* (into {} (System/getenv))))

(defn cwd
  "The working directory of the caller."
  []
  (or *cwd* (System/getProperty "user.dir")))

(defn call-with
  "Runs `f` with `env` and `dir` as the caller's."
  [env dir f]
  (binding [*env* env *cwd* dir] (f)))

(defn in-turn
  "Runs `f` holding the execution turn of `service`; without a service, just runs it."
  [service f]
  (if-let [turn (:turn service)] (turn f) (f)))

(defn off-turn
  "Runs `f`, which only waits, with the execution turn of `service` released."
  [service f]
  (if-let [outside (:outside service)] (outside f) (f)))
