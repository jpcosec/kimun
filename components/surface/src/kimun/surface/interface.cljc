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
  "Usage text shown by `kimun`, `kimun help` and `--help`."
  impl/usage)

(defn help
  "What a command line asking for help is answered, given its positionals."
  [args]
  (impl/help args))

(defn version-data
  "`{:version :kernel :bb :git}` of the running product."
  []
  (impl/version-data))
