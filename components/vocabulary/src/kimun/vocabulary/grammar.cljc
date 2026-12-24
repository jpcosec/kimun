(ns kimun.vocabulary.grammar
  "The grammar layer the RDF operations overlay on a project (`vocab.rdf`,
   `vocab.rdfs`, `vocab.owl`, `vocab.prov`, `vocab.sh`): a db holding those compiled
   vocabularies, built once from a fresh in-memory session. The reasoner takes it
   as `:grammar-db` instead of opening a session itself, so the reasoner stays below session."
  (:require [kimun.reasoner.interface :as reason]
            [kimun.session.interface.session :as session]))

(def ^:private grammar-cache
  "Lazy cached in-memory grammar vocabulary db (avoids Datalevin 511B limit)."
  (delay
    (let [s (session/open)]
      (try
        (doseq [p reason/grammar-prefixes]
          (session/ensure-vocab! s p))
        (:db (session/snapshot s))
        (finally (session/close! s))))))

(defn grammar-db
  "A cached in-memory `kimun.kernel.graph.db` holding the grammar vocabularies
   (`kimun.reasoner.core/grammar-prefixes`), without touching disk or Datalevin."
  []
  @grammar-cache)
