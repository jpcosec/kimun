(ns kimun.sdk.interface
  "Composes the groups of functions a project session offers. Knows no group: each one
   lives with the component that owns its operations."
  (:require [kimun.sdk.core :as impl]))

(defn compose "Delegates to `kimun.sdk.core/compose`; see the component interface." [& args] (apply impl/compose args))

(defn catalog-text
  "The catalog `sdk-catalog` answers (whole, or the part it kept for `word`) as the text of
   `kimun help forms [WORD]`: one form per line under its category."
  [catalog word]
  (impl/catalog-text catalog word))
