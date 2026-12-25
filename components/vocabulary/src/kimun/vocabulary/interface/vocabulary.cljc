(ns kimun.vocabulary.interface.vocabulary
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.vocabulary.grammar :as grammar]
            [kimun.vocabulary.core :as impl]))

(defn check-all "Delegates to `kimun.vocabulary.core/check-all`; see the component interface." [& args] (apply impl/check-all args))

(defn compile! "Delegates to `kimun.vocabulary.core/compile!`; see the component interface." [& args] (apply impl/compile! args))

(defn grammar-db "Delegates to `kimun.vocabulary.grammar/grammar-db`." [& args] (apply grammar/grammar-db args))
