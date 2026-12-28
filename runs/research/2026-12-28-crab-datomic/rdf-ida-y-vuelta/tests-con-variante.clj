;; Qué tests existentes cambian de resultado con cada variante del traductor y del export.
;; No cambia el producto: comun.clj redefine en el proceso las funciones (todos los llamadores
;; pasan por ellas) y aquí se corren los tests pedidos, una vez por variante.
;;
;;   bb --config <repo>/bb.edn tests-con-variante.clj VARIANTE[,VARIANTE…] NS…     (desde la raíz del repo)
;;
;; Un test que lanza otro proceso (`bin/kimun`) no ve el parche: esos resultados no cambian aquí
;; aunque cambiarían con el producto cambiado.
(require (quote [babashka.fs]))
(load-file (str (babashka.fs/parent *file*) "/comun.clj"))
(require '[babashka.fs :as fs] '[clojure.string :as str] '[clojure.test :as t] '[comun :as c])

(def variantes (str/split (first *command-line-args*) #","))
(def nses (mapv symbol (rest *command-line-args*)))
(defn conjunto [v] (if (= "hoy" v) #{} (set (map keyword (str/split v #"\+")))))

(System/setProperty "kimun.test.tmp" (str (fs/create-temp-dir {:prefix "kt-l2a-"})))
(doseq [n nses]
  (try (require n) (catch Throwable e (println "CRASH al cargar" n (ex-message e)))))
(doseq [v variantes]
  (reset! c/variante (conjunto v))
  (reset! c/grafos {})
  (println "variante:" v)
  (let [results (mapv (fn [n]
                        (let [r (try (t/run-tests n)
                                     (catch Throwable e (println "CRASH" n (ex-message e)) {:test 0 :pass 0 :fail 0 :error 1}))]
                          (assoc (select-keys r [:test :pass :fail :error]) :ns n)))
                      nses)]
    (println)
    (doseq [r results] (println "NS" v (:ns r) (pr-str (dissoc r :ns))))
    (println "TOTAL" v (pr-str (apply merge-with + (map #(select-keys % [:test :pass :fail :error]) results))))))
(fs/delete-tree (System/getProperty "kimun.test.tmp"))
(System/exit 0)
