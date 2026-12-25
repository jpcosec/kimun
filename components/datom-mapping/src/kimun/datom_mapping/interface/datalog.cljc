(ns kimun.datom-mapping.interface.datalog
  "Public interface of the `datom-mapping` component sub-namespace `datalog`: delegating wrappers over `kimun.datom-mapping.datalog` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.datom-mapping.datalog :as impl]))

(defn db->datoms "Delegates to `kimun.datom-mapping.datalog/db->datoms`; see the component interface." [& args] (apply impl/db->datoms args))

(defn db->tx-data "Delegates to `kimun.datom-mapping.datalog/db->tx-data`; see the component interface." [& args] (apply impl/db->tx-data args))

(defn node-entity-id "Delegates to `kimun.datom-mapping.datalog/node-entity-id`; see the component interface." [& args] (apply impl/node-entity-id args))

(def kimun-schema "Delegates to `kimun.datom-mapping.datalog/kimun-schema`; see the component interface." impl/kimun-schema)
