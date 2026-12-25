(ns kimun.cli.lifecycle
  "The `kimun resident` group: inspect, stop, or start in the foreground the service of
   the project."
  (:require [babashka.fs :as fs]
            [kimun.cli.client :as client]
            [kimun.envelope.interface :as envelope]
            [kimun.service-link.interface :as link]))

(defn- resolve-paths
  "Computes resident root and runtime paths from `opts` and `ctx`."
  [opts {:keys [env cwd]}]
  (let [root (or (when-let [r (:root opts)]
                   (str (fs/real-path (fs/absolutize r))))
                 (client/project-root-fast [] (or cwd ".")))
        paths (client/runtime-paths (or env {}) root)]
    {:root root
     :dir (:dir paths)
     :socket (or (:socket opts) (:socket paths))
     :lock (or (:lock opts) (:lock paths))
     :meta (when-not (:socket opts) (:meta paths))}))

(defn- ask
  "The answer of the service at `socket` to `op`, or nil."
  [socket op]
  (try (client/send-request socket {:op op}) (catch Throwable _ nil)))

(defn- stale?
  "True when the service at `socket` is of another build or protocol than the one this
   client would launch: the next command replaces it."
  [socket]
  (when-let [p (ask socket "ping")]
    (not= [link/protocol-version (link/build-id)] [(:protocol p) (:build p)])))

(defn- serve-in-foreground
  "Runs the service of `paths` until it ends and returns its exit code. Killing this
   process kills it."
  [{:keys [root] :as paths} env idle-ms]
  (let [proc (client/spawn-service! root paths env {:idle-ms idle-ms :meta (:meta paths) :inherit-err? true})
        hook (Thread. ^Runnable (fn [] (.destroy proc)))]
    (.addShutdownHook (Runtime/getRuntime) hook)
    (.waitFor proc)))

(defn dispatch
  "Dispatches `kimun resident [status|stop|start]`."
  [sub args opts ctx]
  (let [action (or sub "status")
        {:keys [root socket lock] :as paths} (resolve-paths opts ctx)]
    (if (seq args)
      (envelope/failure :cli/usage
                        (str "`resident " action "` takes no positional arguments, got " (pr-str (vec args)))
                        {:group "resident" :subcommand action :args (vec args)} 6)
      (case action
        "status"
        (let [resp (ask socket "status")]
          (envelope/ok "resident status"
                       {:data (if resp
                                (cond-> (assoc resp :running true :socket socket)
                                  (stale? socket) (assoc :stale? true))
                                {:running false :root root :socket socket})}))

        "stop"
        (envelope/ok "resident stop"
                     {:data (if-let [running (ask socket "ping")]
                              (do (client/stop-and-wait! socket running)
                                  {:stopped true :root root :socket socket})
                              {:stopped false :running false :root root :socket socket})})

        "start"
        (let [idle-ms (if-let [v (:idle-ms opts)]
                        (Long/parseLong (str v))
                        link/default-idle-ms)
              code (serve-in-foreground paths (:env ctx) idle-ms)]
          (case code
            0 (envelope/ok "resident start" {:data {:root root :socket socket :stopped true}})
            4 (envelope/failure :resident/already-running
                                (str "a resident is already running for " root)
                                {:root root :socket socket :lock lock}
                                4)
            (envelope/failure :resident/failed
                              (str "the service ended with code " code)
                              {:root root :socket socket :code code}
                              70)))

        (envelope/failure :cli/usage
                          (str "unknown subcommand `resident " action "`; expected: status, stop, start")
                          {:group "resident" :subcommand action :known ["status" "stop" "start"]}
                          6)))))
