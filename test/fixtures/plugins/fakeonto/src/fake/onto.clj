(ns fake.onto
  "Minimal Ring 1 ontology package, in the shape of a real external plugin
   (`kimun-plugin-deskops/packages/deskops/onto`): a namespace that declares the
   relations and the one type of a small vocabulary, with no behaviour.

   It exists so a test can pin an external package into a host project by a
   relative path in `kimun.lock.edn` (`kimun.lib.pkg.resolver`)."
  {:iri "urn:kimun:pkg:fake:onto:" :how :declared :by "fake"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]))

(relation titled "A lleva el titulo B.")
(relation has-status "A esta en el estado B.")

(def Note
  "The class of a Markdown note of a desk artifact."
  'fake.onto/Note)

(rdfs/subClassOf Note 'prov/Entity)
