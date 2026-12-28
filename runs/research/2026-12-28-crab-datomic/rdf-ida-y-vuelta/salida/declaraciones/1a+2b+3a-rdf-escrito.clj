(ns vocab.g1
  "Vocabulary g1"
  {:iri "http://example.org/g1" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.exampleorg :as exampleorg]))

(exampleorg/address #iri "http://example.org/ana" _e1777311100dcc74dfd7)
(exampleorg/age #iri "http://example.org/ana" #xsd/integer "42")
(exampleorg/knows #iri "http://example.org/ana" #iri "http://example.org/beto")
(exampleorg/address #iri "http://example.org/beto" _e1777311100dcc74dfd7)
(exampleorg/city _e1777311100dcc74dfd7 "Temuco")

;; ----------------------------------------
(ns vocab.g2
  "Vocabulary g2"
  {:iri "http://example.org/g2" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.exampleorg :as exampleorg]))

(exampleorg/greeting #iri "http://example.org/ana" #lang/es "hola")
(exampleorg/knows #iri "http://example.org/ana" #iri "http://example.org/beto")
(exampleorg/steps #iri "http://example.org/ana" [#iri "http://example.org/one" #iri "http://example.org/two" #iri "http://example.org/three"])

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
