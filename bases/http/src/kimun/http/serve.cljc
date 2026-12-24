(ns kimun.http.serve
  "The `kimun serve` group (docs/v2/06 §5): one HTTP API over the commands
   (`kimun.face.http.core`). `serve` has no subcommand (`serve` or `serve start`);
   it blocks until the process is interrupted, so it never returns an envelope
   in normal use. The bearer token comes from `--token`, else `KIMUN_SERVE_TOKEN`."
  (:require [clojure.string :as str]
            [kimun.envelope.interface :as env]
            [kimun.http.core :as http]
            [kimun.base.interface.err :as err]))

(def spec
  "Options of the `serve` group (babashka.cli spec, merged by `kimun.command.core`)."
  {:port {:ref "N" :desc "TCP port (default 8787; 0 picks a free one)"}
   :host {:ref "HOST" :desc "Address to bind (default 127.0.0.1; a non-loopback host needs a token)"}
   :token {:ref "TOKEN" :desc "Require `Authorization: Bearer TOKEN` (else $KIMUN_SERVE_TOKEN; none = loopback only; empty is an error)"}
   :cors {:desc "Send CORS headers and answer the OPTIONS preflight (needs a token)" :coerce :boolean}
   :max-body {:ref "BYTES" :desc "Max request body in bytes (default 2 MiB; SERVE-4)"}})

(defn- parse-max-body [v]
  (when (some? v)
    (let [n (try (#?(:clj Long/parseLong :cljs js/parseInt) (str/trim (str v))) (catch #?(:clj Exception :cljs :default) _ nil))]
      (if (and (integer? n) (pos? n))
        (long n)
        (err/raise :cli/usage (str "--max-body needs a positive integer (bytes), got `" v "`") {:option "max-body" :value v})))))

(defn- parse-port [v]
  (if (nil? v)
    8787
    (let [n (try (#?(:clj Long/parseLong :cljs js/parseInt) (str/trim (str v))) (catch #?(:clj Exception :cljs :default) _ nil))]
      (if (and (integer? n) (<= 0 n 65535))
        (long n)
        (err/raise :cli/usage (str "--port needs an integer 0-65535, got `" v "`") {:option "port" :value v})))))

(defn start
  "`serve [start] [--port N] [--host H] [--token T] [--cors]`: starts the server
   for the store of `opts`/`ctx`, prints one banner line to stderr-free stdout
   and blocks until interrupted. `ctx` supplies `:env` and `:cwd`. Refuses to start (`cli/usage`)
   with an empty token, a non-loopback `--host` without a token, or `--cors`
   without a token. The server runs the commands with the SDK and `:service` of `ctx`."
  [_args opts {:keys [env cwd sdk-var service]}]
  (let [port (parse-port (:port opts))
        token (http/resolve-token (:token opts) env)
        server (http/start! {:store (:store opts) :token token :cwd cwd :env env
                             :sdk sdk-var :service service
                             :host (:host opts) :port port :cors? (boolean (:cors opts))
                             :max-body (parse-max-body (:max-body opts))})]
    (println (str "kimun serve on http://" (:host server) ":" (:port server)
                  " (store=" (or (:store opts) "auto") ", auth=" (if token "on (bearer token required)" "off") ")"))
    (flush)
    (try @(promise)
         ;; the client left, or the service is stopping
         (catch InterruptedException _ nil)
         (finally (http/stop! server)))
    (env/ok "serve" {:data {:host (:host server) :port (:port server)}})))

(def commands
  "Subcommand name → command fn `(fn [args opts ctx] envelope)`."
  {"start" start})

(defn dispatch
  "Runs `serve`: `sub` nil or \"start\"; anything else is the failure `cli/usage`."
  [sub args opts ctx]
  (if (or (nil? sub) (= "start" sub))
    (start (vec args) opts ctx)
    (env/failure :cli/usage (str "unknown subcommand `serve " sub "`; use `serve [start]`")
                 {:group "serve" :subcommand sub :known ["start"]} 6)))
