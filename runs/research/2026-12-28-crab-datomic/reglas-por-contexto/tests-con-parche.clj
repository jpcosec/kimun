;; D9: qué tests existentes cambian de resultado si `validate-shapes` valida cada contexto por
;; separado. No cambia el producto: redefine en el proceso `kimun.shacl.core/validate-shapes`
;; (todos los llamadores pasan por ella) y corre los tests pedidos.
;;
;;   bb --config <repo>/bb.edn tests-con-parche.clj VARIANTE[,VARIANTE…] NS…      (desde la raíz del repo)
;;   clojure -J-Xmx1500m -M:dev:test tests-con-parche.clj VARIANTE[,VARIANTE…] NS…   (en la JVM: los que bb no corre)
;;
;; VARIANTE: hoy (sin parche) | a (solo el contexto de la forma) | a+vocab (más los vocabularios)
;;           | b (más el cierre de los `:require` del `ns`, leídos de kimun/**/*.clj con `:read-now`)
;;           | b+jer (b más kimun.hierarchy)
;;           | b2 (una corrida por contexto evaluado D: las formas y los hechos de D y del cierre de sus
;;             `:require`; el resultado es la unión de las corridas)
(require '[babashka.fs :as fs]
         '[clojure.edn :as edn]
         '[clojure.string :as str]
         '[clojure.test :as t]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic]
         '[kimun.shacl.core :as core])

(def variantes (mapv keyword (str/split (first *command-line-args*) #",")))
(def variante-actual (atom (first variantes)))
(def nses (mapv symbol (rest *command-line-args*)))
(def repo (str (fs/canonicalize ".")))

(defn ns-requires [text]
  (let [form (try (edn/read-string {:default (fn [_ v] v)} text) (catch Exception _ nil))]
    (when (and (seq? form) (= 'ns (first form)))
      [(str (second form))
       (into #{} (comp (filter #(and (seq? %) (= :require (first %)))) (mapcat rest)
                       (map #(str (if (vector? %) (first %) %))))
             (drop 2 form))])))

(def vocab-requires
  (delay (into {} (keep (comp ns-requires slurp str)) (fs/glob (fs/path repo "resources/kimun/vocab") "*.clj"))))

(defn requires-map [{:keys [paths read-now]}]
  (reduce (fn [m [c rs]] (update m c (fnil into #{}) rs))
          @vocab-requires
          (keep #(some-> (read-now %) ns-requires)
                (when read-now (filter #(re-matches #"kimun/.*\.clj" (str %)) paths)))))

(defn closure [reqs c]
  (loop [seen #{} todo [c]]
    (if-let [x (peek todo)]
      (if (seen x) (recur seen (pop todo)) (recur (conj seen x) (into (pop todo) (get reqs x))))
      seen)))

(defn restrict [db ctxs]
  (let [in? #(contains? ctxs (str (:context %)))]
    (-> db
        (update :propositions #(filterv in? %))
        (update :types #(into {} (filter (comp in? val)) %))
        (update :type-bindings #(into {} (filter (comp in? val)) %)))))

(defn shape-contexts [db]
  (sort (into (set (map (comp str :context val) (:types db)))
              (comp (filter #(and (#{"isa" "rdf/type" "vocab.rdf/type"} (:r %)) (= {:term "vocab.sh/NodeShape"} (:b %))))
                    (map (comp str :context)))
              (:propositions db))))

(def original core/validate-shapes)
(def llamadas (atom {:total 0 :por-contexto 0 :varios-contextos 0}))

(defn por-contexto
  ([host db opts] (por-contexto host db (or (:engine opts) (semantic/engine)) opts))
  ([host db eng opts]
   (swap! llamadas update :total inc)
   (let [ctxs (shape-contexts db)
         all (set (map (comp str :context) (:propositions db)))
         vocabs (into #{} (keep (fn [[c m]] (when (str/starts-with? (str (get-in m [:at :file])) "resources/kimun/vocab/") (str c)))) (merge (:contexts (:grammar-db opts)) (:contexts db)))
         reqs (delay (requires-map opts))
         visible (fn [c] (case @variante-actual
                           :a #{c}
                           :a+vocab (conj vocabs c)
                           :b (closure @reqs c)
                           :b+jer (conj (closure @reqs c) "kimun.hierarchy")))]
     (when (< 1 (count all)) (swap! llamadas update :varios-contextos inc))
     (cond
       (empty? ctxs)
       (original host db eng opts)

       (= :b2 @variante-actual)
       (let [parts (for [d (sort all)
                         :let [sub (restrict db (closure @reqs d))]
                         :when (str/includes? (core/shapes-graph sub opts) "NodeShape")]
                     (original host sub eng opts))]
         (swap! llamadas update :por-contexto inc)
         (if (empty? parts)
           (original host (restrict db #{}) eng opts)
           {:engine (:engine (first parts))
            :conforms (every? :conforms parts)
            :results (vec (sort-by (juxt (comp str :focus) (comp str :path) (comp str :constraint) (comp str :value) (comp str :message))
                                   (distinct (mapcat :results parts))))}))

       :else
       (let [parts (for [c ctxs
                         :let [shapes-db (restrict db #{c})]
                         :when (str/includes? (core/shapes-graph shapes-db opts) "NodeShape")]
                     ;; las formas de c sobre los datos visibles desde c: el db lleva las formas de c
                     ;; (viven en c, que siempre es visible) y ninguna otra
                     (original host
                               (let [vis (restrict db (visible c))]
                                 (assoc vis
                                        :propositions (filterv #(or (= c (str (:context %)))
                                                                    (not (and (#{"isa" "rdf/type" "vocab.rdf/type"} (:r %))
                                                                              (= {:term "vocab.sh/NodeShape"} (:b %)))))
                                                               (:propositions vis))
                                        :types (into {} (filter #(= c (str (:context (val %))))) (:types vis))))
                               eng opts))]
         (swap! llamadas update :por-contexto inc)
         (if (empty? parts)
           (original host (restrict db #{}) eng opts)
           {:engine (:engine (first parts))
            :conforms (every? :conforms parts)
            :results (vec (sort-by (juxt (comp str :focus) (comp str :path) (comp str :constraint) (comp str :value) (comp str :message))
                                   (mapcat :results parts)))}))))))

(System/setProperty "kimun.test.tmp" (str (fs/create-temp-dir {:prefix "kt-d9-"})))
(doseq [n nses]
  (try (require n) (catch Throwable e (println "CRASH al cargar" n (ex-message e)))))
(doseq [v variantes]
  (reset! variante-actual v)
  (reset! llamadas {:total 0 :por-contexto 0 :varios-contextos 0})
  (alter-var-root #'core/validate-shapes (constantly (if (= :hoy v) original por-contexto)))
  (println "variante:" (name v))
  (let [results (mapv (fn [n]
                        (let [r (try (t/run-tests n)
                                     (catch Throwable e (println "CRASH" n (ex-message e)) {:test 0 :pass 0 :fail 0 :error 1}))]
                          (assoc (select-keys r [:test :pass :fail :error]) :ns n)))
                      nses)]
    (println)
    (doseq [r results] (println "NS" (name v) (:ns r) (pr-str (dissoc r :ns))))
    (println "LLAMADAS" (name v) "a validate-shapes" (pr-str @llamadas))
    (println "TOTAL" (name v) (pr-str (apply merge-with + (map #(select-keys % [:test :pass :fail :error]) results))))))
(fs/delete-tree (System/getProperty "kimun.test.tmp"))
;; el proceso de la JVM no termina solo (quedan hilos del adaptador): se sale a mano para soltar el candado
(System/exit 0)
