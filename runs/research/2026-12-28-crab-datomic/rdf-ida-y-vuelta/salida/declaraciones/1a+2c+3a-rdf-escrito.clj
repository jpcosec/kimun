(ns vocab.g1
  "Vocabulary g1"
  {:iri "http://example.org/" :compiler "kimun vocab compile 1" :how :observed})

(relation address "http://example.org/address")
(relation age "http://example.org/age")
(relation city "http://example.org/city")
(relation knows "http://example.org/knows")

(city _e1777311100dcc74dfd7 "Temuco")
(address vocab.g1/ana _e1777311100dcc74dfd7)
(age vocab.g1/ana #xsd/integer "42")
(knows vocab.g1/ana vocab.g1/beto)
(address vocab.g1/beto _e1777311100dcc74dfd7)

;; ----------------------------------------
(ns vocab.g2
  "Vocabulary g2"
  {:iri "http://example.org/" :compiler "kimun vocab compile 1" :how :observed})

(relation greeting "http://example.org/greeting")
(relation knows "http://example.org/knows")
(relation steps "http://example.org/steps")

(greeting vocab.g2/ana #lang/es "hola")
(knows vocab.g2/ana vocab.g2/beto)
(steps vocab.g2/ana [vocab.g2/one vocab.g2/two vocab.g2/three])

;; ----------------------------------------
;; contexto que el traductor crea: resources/kimun/vocab/puentes.clj
(ns vocab.puentes
  "Puentes entre contextos (declarados por el traductor)"
  {:iri "urn:kimun:puentes:"}
  (:require [vocab.owl :as owl]
            [vocab.g1]
            [vocab.g2]))

(owl/sameAs vocab.g1/ana vocab.g2/ana)
(owl/sameAs vocab.g1/beto vocab.g2/beto)
