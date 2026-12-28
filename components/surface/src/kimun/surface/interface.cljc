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
