(ns kimun.surface.interface
  "What the command line offers, as data, shared by the client and the commands."
  (:require [kimun.surface.core :as impl]
            [kimun.surface.specs :as specs]))

(def formats
  "Accepted values of `--format`."
  impl/formats)

(def global-specs
  "The option spec of the global options."
  impl/global-specs)

(def group-specs
  "The union of the option specs of every command group."
  specs/group-specs)

(def usage
  "The first screen of the help, by what one wants to do: what `kimun`, `kimun help` and
   `--help` show."
  impl/usage)

(def reference
  "Every command of every group on one page: what `kimun help all` shows."
  impl/reference)

(def forms-topic
  "The topic of `kimun help forms [WORD]`, the forms of eval: the one help a client cannot
   answer by itself."
  impl/forms-topic)

(def output-takers
  "The commands that write their result to the FILE of `-o`, as the first positionals of
   their command line; every other command refuses the option."
  impl/output-takers)

(def group-names
  "The names of the command groups the help knows."
  impl/group-names)

(defn output-refusal
  "`{:message :data}` of the usage error of a command line that gives `-o FILE` to a
   command of kimun that writes no file, else nil."
  [args opts]
  (impl/output-refusal args opts))

(defn format-of
  "The `--format` a raw `argv` asks for, for a command line that could not be parsed."
  [argv]
  (impl/format-of argv))

(defn help
  "What a command line asking for help is answered, given its positionals."
  [args]
  (impl/help args))

(defn version-data
  "`{:version :kernel :bb :git}` of the running product."
  []
  (impl/version-data))
