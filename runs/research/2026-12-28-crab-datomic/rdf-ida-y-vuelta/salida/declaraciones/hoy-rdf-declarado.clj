(ns vocab.g1
  "Vocabulary g1"
  {:iri "http://example.org/" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.rdf :as rdf]))

(relation address "http://example.org/address")
(relation age "http://example.org/age")
(relation city "http://example.org/city")
(relation knows "http://example.org/knows")

(city _e1777311100dcc74dfd7 "Temuco")
(rdf/type vocab.g1/address rdf/Property)
(rdf/type vocab.g1/age rdf/Property)
(address vocab.g1/ana _e1777311100dcc74dfd7)
(age vocab.g1/ana #xsd/integer "42")
(knows vocab.g1/ana vocab.g1/beto)
(address vocab.g1/beto _e1777311100dcc74dfd7)
(rdf/type vocab.g1/city rdf/Property)
(rdf/type vocab.g1/knows rdf/Property)

;; ----------------------------------------
(ns vocab.g2
  "Vocabulary g2"
  {:iri "http://example.org/" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.rdf :as rdf]))

(relation greeting "http://example.org/greeting")
(relation knows "http://example.org/knows")
(relation steps "http://example.org/steps")

(rdf/type rdf/first rdf/Property)
(rdf/type rdf/rest rdf/Property)
(greeting vocab.g2/ana #lang/es "hola")
(knows vocab.g2/ana vocab.g2/beto)
(steps vocab.g2/ana [vocab.g2/one vocab.g2/two vocab.g2/three])
(rdf/type vocab.g2/greeting rdf/Property)
(rdf/type vocab.g2/knows rdf/Property)
(rdf/type vocab.g2/steps rdf/Property)
