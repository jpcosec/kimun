(ns kimun.datalevin.interface
  "The Datalevin database, through its pod."
  (:require [kimun.datalevin.core :as impl]))

(defn available? "Delegates to `kimun.datalevin.core/available?`; see the component interface." [& args] (apply impl/available? args))

(defn clear-dbi! "Delegates to `kimun.datalevin.core/clear-dbi!`; see the component interface." [& args] (apply impl/clear-dbi! args))

(defn close-conn "Delegates to `kimun.datalevin.core/close-conn`; see the component interface." [& args] (apply impl/close-conn args))

(defn datalog-kv "Delegates to `kimun.datalevin.core/datalog-kv`; see the component interface." [& args] (apply impl/datalog-kv args))

(defn get-kv "Delegates to `kimun.datalevin.core/get-kv`; see the component interface." [& args] (apply impl/get-kv args))

(defn get-kv-range "Delegates to `kimun.datalevin.core/get-kv-range`; see the component interface." [& args] (apply impl/get-kv-range args))

(defn open-conn "Delegates to `kimun.datalevin.core/open-conn`; see the component interface." [& args] (apply impl/open-conn args))

(defn open-dbi! "Delegates to `kimun.datalevin.core/open-dbi!`; see the component interface." [& args] (apply impl/open-dbi! args))

(defn pull "Delegates to `kimun.datalevin.core/pull`; see the component interface." [& args] (apply impl/pull args))

(defn q "Delegates to `kimun.datalevin.core/q`; see the component interface." [& args] (apply impl/q args))

(defn schema "Delegates to `kimun.datalevin.core/schema`; see the component interface." [& args] (apply impl/schema args))

(defn transact! "Delegates to `kimun.datalevin.core/transact!`; see the component interface." [& args] (apply impl/transact! args))

(defn transact-kv! "Delegates to `kimun.datalevin.core/transact-kv!`; see the component interface." [& args] (apply impl/transact-kv! args))

(defn update-schema! "Delegates to `kimun.datalevin.core/update-schema!`; see the component interface." [& args] (apply impl/update-schema! args))
