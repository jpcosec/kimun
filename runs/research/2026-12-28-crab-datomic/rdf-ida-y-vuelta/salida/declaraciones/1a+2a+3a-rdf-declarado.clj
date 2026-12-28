(ns vocab.g1
  "Vocabulary g1"
  {:iri "http://example.org/g1" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.exampleorg :as exampleorg]
            [vocab.rdf :as rdf]))

(exampleorg/city _e1777311100dcc74dfd7 "Temuco")
(rdf/type exampleorg/address rdf/Property)
(rdf/type exampleorg/age rdf/Property)
(exampleorg/address exampleorg/ana _e1777311100dcc74dfd7)
(exampleorg/age exampleorg/ana #xsd/integer "42")
(exampleorg/knows exampleorg/ana exampleorg/beto)
(exampleorg/address exampleorg/beto _e1777311100dcc74dfd7)
(rdf/type exampleorg/city rdf/Property)
(rdf/type exampleorg/knows rdf/Property)

;; ----------------------------------------
(ns vocab.g2
  "Vocabulary g2"
  {:iri "http://example.org/g2" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.exampleorg :as exampleorg]
            [vocab.rdf :as rdf]))

(exampleorg/greeting exampleorg/ana #lang/es "hola")
(exampleorg/knows exampleorg/ana exampleorg/beto)
(exampleorg/steps exampleorg/ana [exampleorg/one exampleorg/two exampleorg/three])
(rdf/type exampleorg/greeting rdf/Property)
(rdf/type exampleorg/knows rdf/Property)
(rdf/type exampleorg/steps rdf/Property)
(rdf/type rdf/first rdf/Property)
(rdf/type rdf/rest rdf/Property)

;; ----------------------------------------
;; contexto que el traductor crea: resources/kimun/vocab/exampleorg.clj
(ns vocab.exampleorg
  "Espacio de nombres http://example.org/"
  {:iri "http://example.org/"})

(relation address "http://example.org/address")
(relation age "http://example.org/age")
(relation city "http://example.org/city")
(relation greeting "http://example.org/greeting")
(relation knows "http://example.org/knows")
(relation steps "http://example.org/steps")
