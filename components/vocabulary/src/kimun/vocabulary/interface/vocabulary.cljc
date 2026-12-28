(ns kimun.vocabulary.interface.vocabulary
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.vocabulary.compiler :as compiler]
            [kimun.vocabulary.grammar :as grammar]
            [kimun.vocabulary.core :as impl]))

(defn check-all "Delegates to `kimun.vocabulary.core/check-all`; see the component interface." [& args] (apply impl/check-all args))

(defn compile! "Delegates to `kimun.vocabulary.core/compile!`; see the component interface." [& args] (apply impl/compile! args))

(defn grammar-db "Delegates to `kimun.vocabulary.grammar/grammar-db`." [& args] (apply grammar/grammar-db args))

(defn compile-vocab "Delegates to `kimun.vocabulary.compiler/compile-vocab`: RDF triples to the Clojure text of a `vocab.<prefix>` context, with what it could not write in `:lost`." [& args] (apply compiler/compile-vocab args))

(defn read-declared-relations "Delegates to `kimun.vocabulary.compiler/read-declared-relations`: the relations a compiled vocabulary declares, by IRI." [& args] (apply compiler/read-declared-relations args))

(defn vocab-sources "Delegates to `kimun.vocabulary.core/vocab-sources`: a compiled vocabulary and the bundled ones it requires, as the `:sources` of a session." [& args] (apply impl/vocab-sources args))
