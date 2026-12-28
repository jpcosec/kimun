(require '[kimun.project-session.interface :as ps]
         '[kimun.session.interface.session :as session]
         '[kimun.graph.interface.db :as gdb]
         '[kimun.graph-store.interface :as gs]
         '[kimun.graph-store.core :as gs-core]
         '[kimun.graph-store.stored :as stored]
         '[kimun.database.interface :as database])
(def out (first *command-line-args*))
(defn ms [t] (/ (Math/round (/ (- (System/nanoTime) t) 1e5)) 10.0))
(def info (ps/open-project-session (System/getProperty "user.dir") {:memory true}))
(def db (:db (session/snapshot (:session info))))
(println "props" (count (:propositions db)) "relations" (count (:relations db)) "contexts" (count (:contexts db)))
(println "claves de proposición:" (pr-str (frequencies (mapcat keys (:propositions db)))))
(let [t (System/nanoTime)
      {:keys [ops]} (stored/publication stored/empty-state db)]
  (println "publication (sin escribir) ms" (ms t) "ops" (count ops)
           (pr-str (frequencies (map #(cond (not (map? %)) :retract (:prop/r %) :prop (:anchoring/id %) :anchoring
                                            (:sourcing/id %) :sourcing (:member/id %) :member (:blob/id %) :blob
                                            (:rel/doc %) :relation (:context/iri %) :context :else :node) ops)))))
(def top-file
  (key (apply max-key val
              (frequencies (keep #(when (= :observed (:how %)) (or (get-in % [:source :path]) (get-in % [:at :file])))
                                 (:propositions db))))))
(def db2 (gdb/retract-source-files db [top-file]))
(def dir (str out "/base"))
(defn round [label value]
  (let [store (gs/open-store {:dir dir})
        t (System/nanoTime)]
    (gs/enqueue! store value {:full-sync? true})
    (gs/release-store! store)
    (println label "publicar ms" (ms t) "error" (pr-str (gs/publish-error dir "main"))))
  (let [t (System/nanoTime)
        store (gs/open-store {:dir dir})
        read (gs/latest-db store)]
    (println label "abrir ms" (ms t) "igual al escrito:" (= value read)
             "props" (count (:propositions read)))
    (gs/release-store! store)))
(round "pub 1 (todo)" db)
(round (str "pub 2 (sin " top-file ")") db2)
(round "pub 3 (todo de vuelta)" db)
(let [conn (database/open {:storage-dir dir})
      v (database/db conn)
      q (fn [query] (database/q query v))]
  (println "proposiciones con relación por ref:" (q '[:find (count ?p) . :where [?p :prop/r ?r] [?r :rel/name]]))
  (println "relaciones en uso:" (q '[:find (count-distinct ?r) . :where [?p :prop/r ?r]])
           "declaradas:" (q '[:find (count ?r) . :where [?r :rel/doc]])
           "en uso sin declarar:" (pr-str (q '[:find [?n ...] :where [?p :prop/r ?r] [?r :rel/name ?n] (not [?r :rel/doc])])))
  (println "contextos en uso:" (q '[:find (count-distinct ?c) . :where [?p :prop/context ?c]])
           "declarados:" (q '[:find (count ?c) . :where [?c :context/iri]])
           "en uso sin declarar:" (pr-str (q '[:find [?n ...] :where [?p :prop/context ?c] [?c :context/name ?n] (not [?c :context/iri])])))
  (println "relaciones en uso que son A de alguna proposición:" (q '[:find (count-distinct ?r) . :where [?p :prop/r ?r] [?q :prop/a ?r]]))
  (println "count por relación (top 3):" (pr-str (take 3 (sort-by (comp - second) (q '[:find ?n (count ?p) :where [?p :prop/r ?r] [?r :rel/name ?n]])))))
  (println "con :prop/source:" (q '[:find (count ?p) . :where [?p :prop/source]])
           "términos IRI:" (q '[:find (count ?t) . :where [?t :term/iri? true]])
           "literales long:" (q '[:find (count ?t) . :where [?t :literal/long]])
           "booleanos:" (q '[:find (count ?t) . :where [?t :literal/boolean]])
           "miembros de colección:" (q '[:find (count ?t) . :where [?t :member/id]])
           "trozos de blob:" (q '[:find (count ?t) . :where [?t :blob/id]]))
  (println "atributos extra-edn en el esquema:" (pr-str (database/q '[:find [?i ...] :in $ [?i ...] :where [?a :db/ident ?i]] v [:prop/extra-edn :anchoring/extra-edn :prop/source-file])))
  (database/close! conn))
(shutdown-agents)
(System/exit 0)
