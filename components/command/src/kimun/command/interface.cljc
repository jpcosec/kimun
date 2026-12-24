(ns kimun.command.interface
  "The commands of kimun, the same for every base: argv, environment and working
   directory give the envelope."
  (:require [kimun.command.args :as args]
            [kimun.command.core :as core]
            [kimun.command.launch :as launch]))

(def usage
  "Usage text shown by `kimun`, `kimun help` and `--help`."
  core/usage)

(def group-specs
  "The option specs of every command group."
  core/group-specs)

(def formats
  "Accepted values of `--format`."
  args/formats)

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt :debug bool}` without printing or exiting. `base` is what
   the calling base adds: `:sdk`, the symbol of the var with the SDK of its
   sessions, and `:groups`, its own command groups, name → `(fn [sub args opts
   ctx] envelope)`."
  [argv env cwd base]
  (core/run argv env cwd base))

(defn group-names
  "Every command group of `base`."
  [base]
  (core/group-names base))

(defn parse-args
  "Parses `argv` into `{:args [tokens…] :opts {…}}` against the global options merged
   with `extra` (default none); `env` gives the default actor."
  ([argv] (args/parse argv))
  ([argv env] (args/parse argv env))
  ([argv env extra] (args/parse argv env extra)))

(defn version-data
  "`{:version :kernel :bb :git}` of the running product."
  []
  (core/version-data))

(defn read-declarations
  "The envelope of `declare read` over `files`."
  [files opts ctx]
  ((requiring-resolve 'kimun.command.commands.declare/read-files) files opts ctx))

(defn add-declaration
  "The envelope of `declare add` of the positional `argv`."
  [argv opts ctx]
  ((requiring-resolve 'kimun.command.commands.declare/add-form) argv opts ctx))

(defn remove-declaration
  "The envelope of `declare remove` of the positional `argv`."
  [argv opts ctx]
  ((requiring-resolve 'kimun.command.commands.declare/remove-form) argv opts ctx))

(defn launch-command
  "The command vector that runs `-main` of `main-ns` with `args` in a new process of
   this same runtime and classpath. On Babashka, `:config? true` prefers the `bb.edn`
   this process was started with over its classpath."
  ([main-ns args] (launch/command main-ns args))
  ([main-ns args opts] (launch/command main-ns args opts)))
