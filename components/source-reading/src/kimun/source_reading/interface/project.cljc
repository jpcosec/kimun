(ns kimun.source-reading.interface.project
  "The propositions of a project and how firmly they stand on their anchors."
  (:require [kimun.source-reading.project :as impl]))

(defn read-all-propositions "Delegates to `kimun.source-reading.project/read-all-propositions`." [& args] (apply impl/read-all-propositions args))
(defn support-rows "Delegates to `kimun.source-reading.project/support-rows`." [& args] (apply impl/support-rows args))
(defn anchor-standing "Delegates to `kimun.source-reading.project/anchor-standing`." [& args] (apply impl/anchor-standing args))
(defn mark-replaced "Delegates to `kimun.source-reading.project/mark-replaced`." [& args] (apply impl/mark-replaced args))
(defn support-input "Delegates to `kimun.source-reading.project/support-input`." [& args] (apply impl/support-input args))
