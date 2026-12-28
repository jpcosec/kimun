(ns vocab.kimun
  "Kimun's own vocabulary: the relations to index a statement that no vocabulary kimun brings has"
  {:iri "urn:kimun:vocab:"
   :how :declared
   :by "kimun"
   :origin "declarado a mano: son las cuatro relaciones para indexar un hecho que no tienen equivalente en dcterms, prov, owl ni skos (docs/v2/06-superficies-y-cli.md, «Indexar un hecho»). Las demás se escriben con la relación que el vocabulario estándar ya trae: de qué habla dcterms:subject, deprecado owl:deprecated, vale hasta prov:invalidatedAtTime, sobreescrito por dcterms:isReplacedBy, parte de skos:broader"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]))

;; A property of a statement is one more statement, whose A is the statement it is about
;; (prop:ID) or the name of a context: it has its own author and its own place, and it can
;; be taken back alone. None of these four is read yet when kimun judges (check,
;; validate-shapes, operational-value).

(relation channel
          "The statement A arrived through the channel B: a document someone read, the output of a script, a direct question to a client. B is a name the project chooses."
          {:kind :object})
(relation validWhile
          "The statement A is in force while the statement B is said and in force: a rule that held while a library was in use."
          {:kind :object})
(relation outweighs
          "When two statements clash, the one that has the property A is held over the one that has the property B. A and B are whatever the base compares: a source, a channel, a subject, a context, a statement."
          {:kind :object})
(relation absolute
          "With B true, the rule the statement A says admits no exception in the more specific parts of where it holds; with B false, a more specific part may say another rule."
          {:kind :datatype})

(rdf/type vocab.kimun/channel rdf/Property)
(rdfs/label vocab.kimun/channel #lang/en "channel")
(rdfs/label vocab.kimun/channel #lang/es "canal")
(rdfs/comment vocab.kimun/channel #lang/en "The statement A arrived through the channel B: a document someone read, the output of a script, a direct question to a client. B is a name the project chooses.")
(rdf/type vocab.kimun/validWhile rdf/Property)
(rdfs/label vocab.kimun/validWhile #lang/en "valid while")
(rdfs/label vocab.kimun/validWhile #lang/es "vale mientras")
(rdfs/comment vocab.kimun/validWhile #lang/en "The statement A is in force while the statement B is said and in force: a rule that held while a library was in use.")
(rdf/type vocab.kimun/outweighs rdf/Property)
(rdfs/label vocab.kimun/outweighs #lang/en "outweighs")
(rdfs/label vocab.kimun/outweighs #lang/es "pesa más que")
(rdfs/comment vocab.kimun/outweighs #lang/en "When two statements clash, the one that has the property A is held over the one that has the property B. A and B are whatever the base compares: a source, a channel, a subject, a context, a statement.")
(rdf/type vocab.kimun/absolute rdf/Property)
(rdfs/label vocab.kimun/absolute #lang/en "absolute")
(rdfs/label vocab.kimun/absolute #lang/es "es absoluta")
(rdfs/comment vocab.kimun/absolute #lang/en "With B true, the rule the statement A says admits no exception in the more specific parts of where it holds; with B false, a more specific part may say another rule.")
