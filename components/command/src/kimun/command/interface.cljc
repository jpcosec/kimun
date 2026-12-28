(ns kimun.command.interface
  "The commands of kimun, the same for every base: argv, environment and working
   directory give the envelope. The implementation is loaded on first use: the worker of
   `code eval` requires this namespace and must not pay for what its code does not name."
  (:require [kimun.surface.interface :as surface]))

(defn- lazy-call
  "Resolves `sym` on first use and applies it to `args`."
  [sym & args]
  (apply (requiring-resolve sym) args))

(def usage
  "The first screen of the help: what `kimun`, `kimun help` and `--help` show."
  surface/usage)

(def group-specs
  "The option specs of every command group."
  surface/group-specs)

(def formats
  "Accepted values of `--format`."
  surface/formats)

(defn format-of
  "The `--format` a raw `argv` asks for, for a command line that could not be parsed."
  [argv]
  (surface/format-of argv))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt :debug bool}` without printing or exiting. `base` is what
   the calling base adds: `:sdk`, the symbol of the var with the SDK of its
   sessions, and `:groups`, its own command groups, name → `(fn [sub args opts
   ctx] envelope)`."
  [argv env cwd base]
  (lazy-call 'kimun.command.core/run argv env cwd base))

(defn group-names
  "Every command group of `base`."
  [base]
  (lazy-call 'kimun.command.core/group-names base))

(defn parse-args
  "Parses `argv` into `{:args [tokens…] :opts {…}}` against the global options merged
   with `extra` (default none); `env` gives the default actor."
  ([argv] (lazy-call 'kimun.command.args/parse argv))
  ([argv env] (lazy-call 'kimun.command.args/parse argv env))
  ([argv env extra] (lazy-call 'kimun.command.args/parse argv env extra)))

(defn version-data
  "`{:version :kernel :bb :git}` of the running product."
  []
  (surface/version-data))

(defn read-declarations
  "The envelope of `declare read` over `files`."
  [files opts ctx]
  (lazy-call 'kimun.command.commands.declare/read-files files opts ctx))

(defn add-declaration
  "The envelope of `declare add` of the positional `argv`."
  [argv opts ctx]
  (lazy-call 'kimun.command.commands.declare/add-form argv opts ctx))

(defn remove-declaration
  "The envelope of `declare remove` of the positional `argv`."
  [argv opts ctx]
  (lazy-call 'kimun.command.commands.declare/remove-form argv opts ctx))

(defn sdk-of
  "The `:sdk` function of the sessions, from `sym`, the var a base names its SDK with."
  [sym]
  (lazy-call 'kimun.command.core/sdk-of sym))

(defn load-code-eval
  "Loads what `evaluate-code` runs, for a process that limits the time of the evaluation."
  []
  (require 'kimun.command.code-eval))

(defn evaluate-code
  "The envelope of a `code eval` request `{:code :cwd :env :sdk :socket :eval}`, for the
   process that runs it."
  [payload]
  (lazy-call 'kimun.command.code-eval/evaluate-payload payload))

(defn code-namespaces
  "The command namespaces the `sdk/*` functions named in `code` run, for a process to load
   before evaluating it; `sdk` is the SDK var of the calling base."
  [code sdk]
  (lazy-call 'kimun.command.code-eval/namespaces-for code sdk))
