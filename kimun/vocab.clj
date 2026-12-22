(ns kimun.vocab
  "Anchors every compiled `vocab.<prefix>` Clojure context under
   `resources/kimun/vocab/<prefix>.clj` to its versioned RDF source under
   `resources/kimun/vocab/sources/`."
  {:how :declared :by "kimun"})

(relation compiled-from
          "Compiled vocabulary context at A was generated deterministically from RDF source at B."
          {:kind :object})

(compiled-from (at "resources/kimun/vocab/rdf.clj") (at "resources/kimun/vocab/sources/rdf.ttl"))
(compiled-from (at "resources/kimun/vocab/rdfs.clj") (at "resources/kimun/vocab/sources/rdfs.ttl"))
(compiled-from (at "resources/kimun/vocab/owl.clj") (at "resources/kimun/vocab/sources/owl.ttl"))
(compiled-from (at "resources/kimun/vocab/skos.clj") (at "resources/kimun/vocab/sources/skos.rdf"))
(compiled-from (at "resources/kimun/vocab/dcterms.clj") (at "resources/kimun/vocab/sources/dcterms.ttl"))
(compiled-from (at "resources/kimun/vocab/dc.clj") (at "resources/kimun/vocab/sources/dc.ttl"))
(compiled-from (at "resources/kimun/vocab/foaf.clj") (at "resources/kimun/vocab/sources/foaf.rdf"))
(compiled-from (at "resources/kimun/vocab/prov.clj") (at "resources/kimun/vocab/sources/prov.ttl"))
(compiled-from (at "resources/kimun/vocab/time.clj") (at "resources/kimun/vocab/sources/time.ttl"))
(compiled-from (at "resources/kimun/vocab/org.clj") (at "resources/kimun/vocab/sources/org.ttl"))
(compiled-from (at "resources/kimun/vocab/dcat.clj") (at "resources/kimun/vocab/sources/dcat.ttl"))
(compiled-from (at "resources/kimun/vocab/odrl.clj") (at "resources/kimun/vocab/sources/odrl.ttl"))
(compiled-from (at "resources/kimun/vocab/qudt.clj") (at "resources/kimun/vocab/sources/qudt.ttl"))
(compiled-from (at "resources/kimun/vocab/sioc.clj") (at "resources/kimun/vocab/sources/sioc.rdf"))
(compiled-from (at "resources/kimun/vocab/geo.clj") (at "resources/kimun/vocab/sources/geo.rdf"))
(compiled-from (at "resources/kimun/vocab/vcard.clj") (at "resources/kimun/vocab/sources/vcard.ttl"))
(compiled-from (at "resources/kimun/vocab/vann.clj") (at "resources/kimun/vocab/sources/vann.rdf"))
(compiled-from (at "resources/kimun/vocab/schema.clj") (at "resources/kimun/vocab/sources/schema.ttl"))
(compiled-from (at "resources/kimun/vocab/sh.clj") (at "resources/kimun/vocab/sources/sh.ttl"))
(compiled-from (at "resources/kimun/vocab/oa.clj") (at "resources/kimun/vocab/sources/oa.ttl"))
(compiled-from (at "resources/kimun/vocab/hydra.clj") (at "resources/kimun/vocab/sources/hydra.ttl"))
(compiled-from (at "resources/kimun/vocab/earl.clj") (at "resources/kimun/vocab/sources/earl.ttl"))
