;; Cuántas transacciones escribe, y cuántas entidades deja a medias, la publicación que quita
;; resources/kimun/vocab/sh.clj de las proposiciones reales del repo. Usa solo lo que graph-store y
;; database exponen igual antes y después del cambio, así que corre sobre los dos códigos:
;;   cd <el código a medir> && clojure -J-Xmx2g -M:dev <este archivo> <dir vacío para la base> <proyecto a leer>
;; El proyecto que se lee es el mismo en las dos corridas: una copia del commit base (git archive).
(require '[kimun.project-session.interface :as ps]
         '[kimun.session.interface.session :as session]
         '[kimun.database.interface :as database]
         '[kimun.graph.interface.db :as gdb]
         '[kimun.graph-store.interface :as gs]
         '[kimun.graph-store.core :as gs-core])

(def dir (first *command-line-args*))
(def file "resources/kimun/vocab/sh.clj")
(defn ms [t] (/ (Math/round (/ (- (System/nanoTime) t) 1e5)) 10.0))
(defn n [query v] (or (ffirst (database/q query v)) 0))

(def info (ps/open-project-session (second *command-line-args*) {:memory true}))
(def db (:db (session/snapshot (:session info))))
(def db2 (gdb/retract-source-files db [file]))
(def ids (fn [d] (set (map :id (:propositions d)))))
(def removed (remove (ids db2) (ids db)))

(def conn (database/open {:storage-dir dir :project "kimun" :branch "main"}))
(def store (gs/open-store {:dir dir :project "kimun" :branch "main"}))
(defn measure []
  (let [v (database/db conn)]
    {:t (:t v)
     :con-prop-id-y-sin-prop-r (n '[:find (count ?p) :where [?p :prop/id] (not [?p :prop/r])] v)
     :anchorings-sin-proposicion (n '[:find (count ?a) :where [?a :anchoring/id] (not [?a :anchoring/prop])] v)
     :sourcings-sin-proposicion (n '[:find (count ?s) :where [?s :sourcing/id] (not [?s :sourcing/prop])] v)}))
(defn publish! [d delta]
  (let [t (System/nanoTime)]
    (gs/enqueue! store d delta)
    (let [read (gs-core/stored-db store)]        ; espera al escritor y lee lo publicado
      {:ms (ms t) :error (gs/store-error store) :leido-igual (= d read)})))

(def before-1 (:t (database/db conn)))
(def p1 (publish! db {:full-sync? true}))
(def m1 (measure))
(def p2 (publish! db2 {}))
(def m2 (assoc (measure)
               :quitadas-que-siguen-con-prop-id
               (or (ffirst (database/q '[:find (count ?p) :in $ [?id ...] :where [?p :prop/id ?id]]
                                       (database/db conn) (vec removed)))
                   0)))
(def p3 (publish! db {}))
(def m3 (measure))

(doseq [[k v] [[:proposiciones (count (:propositions db))]
               [:quitadas (count removed)]
               [:primera-carga (assoc p1 :transacciones (- (:t m1) before-1))]
               [:tras-la-primera-carga m1]
               [:baja-de-sh-clj (assoc p2 :transacciones (- (:t m2) (:t m1)))]
               [:tras-la-baja m2]
               [:vuelta-de-sh-clj (assoc p3 :transacciones (- (:t m3) (:t m2)))]
               [:tras-la-vuelta m3]]]
  (println k (pr-str v)))
(gs/release-store! store)
(database/close! conn)
(session/close! (:session info))
(shutdown-agents)
(System/exit 0)
