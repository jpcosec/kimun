(ns vocab.libros
  "Vocabulary libros"
  {:iri "http://example.org/libros/" :compiler "kimun vocab compile 1" :how :observed}
  (:require [vocab.owl :as owl]
            [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]))

(relation escribe "http://example.org/libros/escribe")
(relation parteDe "http://example.org/libros/parteDe" {:kind :object})

(rdfs/subClassOf vocab.libros/Autora vocab.libros/Persona)
(owl/intersectionOf vocab.libros/AutoraPremiada [vocab.libros/Autora vocab.libros/Premiada])
(rdf/type vocab.libros/Editora owl/Class)
(escribe vocab.libros/ana vocab.libros/libro)
(rdf/type vocab.libros/ana vocab.libros/Premiada)
(escribe vocab.libros/berta vocab.libros/libro)
(parteDe vocab.libros/cap1 vocab.libros/libro)
(owl/propertyChainAxiom vocab.libros/coautoraDe [vocab.libros/escribe vocab.libros/escritoPor])
(owl/inverseOf vocab.libros/escribe vocab.libros/escritoPor)
(rdfs/domain vocab.libros/escribe vocab.libros/Autora)
(parteDe vocab.libros/libro vocab.libros/coleccion)
(rdf/type vocab.libros/parteDe owl/TransitiveProperty)
