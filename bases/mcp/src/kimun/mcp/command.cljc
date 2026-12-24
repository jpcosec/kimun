(ns kimun.mcp.command
  "The `kimun mcp` group (docs/v2/06, section `mcp`): a Model Context Protocol server
   over stdio (`kimun.face.mcp`). It reads one JSON-RPC message per line from stdin
   and writes one line per answer to stdout; nothing else goes to stdout (the command's
   own output and anything a tool prints are sent to stderr). At end of input it returns
   normally, and the envelope is not printed (it is marked `:streamed`)."
  (:require [clojure.string :as str]
            [kimun.command.interface :as command]
            [kimun.envelope.interface :as env]
            [kimun.host.interface :as host]
            [kimun.session-command.interface :as plugin]
            [kimun.mcp.extension :as extension]
            [kimun.mcp.mcp :as mcp]))

(def spec
  "Options of the `mcp` group: `--extension 'CMD ARGS'` (repeatable), an MCP server
   over stdio whose tools are mounted next to kimun's (`kimun.mcp.extension`)."
  {:extension {:ref "CMD" :desc "mcp: start CMD (an MCP server over stdio) and mount its tools; repeatable" :coerce [:string]}})

(defn serve!
  "Serves `*in*` to `*out*` until end of input; the tools run with the working directory,
   environment and SDK of `ctx`, each message holding the turn of its `:service`,
   augmented by governed plugin commands marked `:mcp` in `<cwd>/kimun/`."
  ([ctx] (serve! ctx {}))
  ([{:keys [env cwd sdk-var service]} opts]
   (let [stdout *out*
         stdin (java.io.BufferedReader. *in*)
         governed (host/in-turn service #(plugin/governed-mcp-tools cwd (command/sdk-of sdk-var)))
         exts (reduce (fn [acc cmd]
                        (let [taken (into (set (map :name (concat mcp/tools governed)))
                                          (comp (mapcat :tools) (map :name)) acc)]
                          (if-let [e (binding [*out* *err*] (extension/start! cmd taken :env env :dir cwd))]
                            (conj acc e)
                            acc)))
                      [] (:extension opts))
         ctx {:env env
              :cwd cwd
              :sdk sdk-var
              :service service
              :version (:version (command/version-data))
              :extra-tools (into (vec governed) (mapcat :tools) exts)}]
     (try
       (binding [*out* *err*]
         (loop []
           (when-let [line (.readLine stdin)]
             (when-not (str/blank? line)
               (when-let [response (host/in-turn service #(mcp/handle-line line ctx))]
                 (.write ^java.io.Writer stdout (str response "\n"))
                 (.flush ^java.io.Writer stdout)))
             (recur))))
       (finally (extension/stop! exts)))
     (with-meta (env/ok "mcp" {:data {:stopped "end of input"}}) {:streamed true}))))

(defn dispatch
  "Runs `mcp` (no subcommand); a subcommand is `cli/usage`."
  [sub _args opts ctx]
  (if (nil? sub)
    (serve! ctx (or opts {}))
    (env/failure :cli/usage (str "`mcp` takes no subcommand, got `" sub "`")
                 {:group "mcp" :subcommand sub :known []} 6)))
