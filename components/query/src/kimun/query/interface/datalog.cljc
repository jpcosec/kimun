(ns kimun.query.interface.datalog
  "Public interface of the `query` component sub-namespace `datalog`: delegating wrappers over `kimun.query.datalog` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.query.datalog :as impl]))

(defn db->datoms "Delegates to `kimun.query.datalog/db->datoms`; see the component interface." [& args] (apply impl/db->datoms args))

(defn db->tx-data "Delegates to `kimun.query.datalog/db->tx-data`; see the component interface." [& args] (apply impl/db->tx-data args))

(defn node-entity-id "Delegates to `kimun.query.datalog/node-entity-id`; see the component interface." [& args] (apply impl/node-entity-id args))

(def kimun-schema "Delegates to `kimun.query.datalog/kimun-schema`; see the component interface." impl/kimun-schema)

(defn tx-maps->db "Delegates to `kimun.query.datalog/tx-maps->db`; see the component interface." [& args] (apply impl/tx-maps->db args))
