(ns kimun.graph-model.interface
  "The in-memory graph value: built from propositions or a graph db, and walked."
  (:require [kimun.graph-model.model :as model]
            [kimun.graph-model.graph :as graph-db]
            [kimun.graph-model.traversal :as traversal]))

(defn add-node "Delegates to `kimun.graph-model.model/add-node`; see the component interface." [& args] (apply model/add-node args))

(defn adjacency "Delegates to `kimun.graph-model.model/adjacency`; see the component interface." [& args] (apply model/adjacency args))

(defn authored "Delegates to `kimun.graph-model.model/authored`; see the component interface." [& args] (apply model/authored args))

(defn collapsed "Delegates to `kimun.graph-model.model/collapsed`; see the component interface." [& args] (apply model/collapsed args))

(defn doc-id "Delegates to `kimun.graph-model.model/doc-id`; see the component interface." [& args] (apply model/doc-id args))

(defn from-triples "Delegates to `kimun.graph-model.model/from-triples`; see the component interface." [& args] (apply model/from-triples args))

(defn graph "Delegates to `kimun.graph-model.model/graph`; see the component interface." [& args] (apply model/graph args))

(defn has-node? "Delegates to `kimun.graph-model.model/has-node?`; see the component interface." [& args] (apply model/has-node? args))

(defn model-id "Delegates to `kimun.graph-model.model/model-id`; see the component interface." [& args] (apply model/model-id args))

(defn node-ids "Delegates to `kimun.graph-model.model/node-ids`; see the component interface." [& args] (apply model/node-ids args))

(defn node-type "Delegates to `kimun.graph-model.model/node-type`; see the component interface." [& args] (apply model/node-type args))

(defn present "Delegates to `kimun.graph-model.model/present`; see the component interface." [& args] (apply model/present args))

(defn relation-label "Delegates to `kimun.graph-model.model/relation-label`; see the component interface." [& args] (apply model/relation-label args))

(defn section-id "Delegates to `kimun.graph-model.model/section-id`; see the component interface." [& args] (apply model/section-id args))

(defn store-id "Delegates to `kimun.graph-model.model/store-id`; see the component interface." [& args] (apply model/store-id args))

(defn tag-id "Delegates to `kimun.graph-model.model/tag-id`; see the component interface." [& args] (apply model/tag-id args))

(defn undirected-neighbors "Delegates to `kimun.graph-model.model/undirected-neighbors`; see the component interface." [& args] (apply model/undirected-neighbors args))

(defn view "Delegates to `kimun.graph-model.model/view`; see the component interface." [& args] (apply model/view args))

(defn db->graph "Delegates to `kimun.graph-model.graph/db->graph`; see the component interface." [& args] (apply graph-db/db->graph args))

(defn neighborhood-by-direction "Delegates to `kimun.graph-model.traversal/neighborhood-by-direction`; see the component interface." [& args] (apply traversal/neighborhood-by-direction args))
