(ns kimun.service.escribir-servicio-test
  "Un `eval` que declara por el servicio (assert!) no reabre la sesión: la sesión queda
   igual que una abierta de nuevo, en archivo existente, archivo nuevo, archivo que otro
   requiere y con :replaces."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.project-session.interface :as project-session]
            [kimun.service.core :as service]
            [kimun.service-link.interface :as link]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(defn- ask
  "The answer of the service at `socket` to the request `req`, waiting for it to listen."
  [socket req]
  (let [deadline (+ (System/currentTimeMillis) 120000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- term-name
  "The name of a term as a query answers it (a term:x string) or as a proposition holds it (a {:term x} map)."
  [t]
  (cond
    (map? t) (str (:term t))
    (string? t) (str/replace t #"^term:" "")
    :else (str t)))

(defn- eval-value
  "The `:data :value` of `eval code` against the service at `socket` for the project `root`."
  [socket root code]
  (let [ran (ask socket {:op "run" :cwd (str root) :env {} :argv ["eval" code]})]
    (is (= 0 (:exit ran)) (:output ran))
    (get-in (json/parse-string (:output ran) true) [:data :value])))

(defn- last-sync-path
  "The `:path` of the `:last-sync` of the one session of the service at `socket`."
  [socket]
  (let [status (ask socket {:op "status"})]
    (get-in status [:last-syncs 0 :last-sync :path])))

(defn- project
  "A small project: `m/isa` declared in `kimun/m.clj`, and `kimun/n.clj` that requires `m`."
  []
  (let [dir (ktu/temp-dir "kimun-escribir-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "m.clj"))
          "(ns m)\n(relation isa \"A is a B.\" {:kind :object})\n(isa a B)\n(isa b C)\n")
    (spit (str (fs/path dir "kimun" "n.clj"))
          "(ns n (:require [m]))\n(isa c D)\n")
    dir))

(deftest assert!-por-el-servicio-no-reabre-la-sesion
  (let [root (project)
        rdir (ktu/temp-dir "kes-")
        socket (str (fs/path rdir "s"))]
    (try
      (let [running (future (service/serve-loop {:root (str root) :socket-path socket
                                                 :lock-path (str (fs/path rdir "l"))
                                                 :idle-ms 60000 :build "test"}))
            _ (ask socket {:op "ping"})
            ;; calienta: abre la sesión
            _ (is (= 3 (eval-value socket root "(count (q {:r 'm/isa}))")))
            ;; 1. assert! en archivo existente
            _ (eval-value socket root "(assert! {:r 'm/isa :a 'm/x :b 'm/Y} {:by \"t\"})")
            path-existente (last-sync-path socket)
            ;; 2. assert! en archivo nuevo
            _ (eval-value socket root "(assert! {:r 'm/isa :a 'm/y :b 'm/W} {:by \"t\" :to \"kimun/nuevo.clj\"})")
            path-nuevo (last-sync-path socket)
            ;; 3. assert! en el archivo que otro requiere (n requiere m)
            _ (eval-value socket root "(assert! {:r 'm/isa :a 'm/z :b 'm/V} {:by \"t\"})")
            path-requerido (last-sync-path socket)
            ;; 4. :replaces vuelve a un valor anterior
            id (eval-value socket root "(some->> (q {:r 'm/isa}) (filter (fn [p] (= \"B\" (:term (:b p))))) first :id)")
            _ (is (some? id) "hay una proposición que reemplazar")
            _ (eval-value socket root (str "(assert! {:r 'm/isa :a 'm/a :b 'm/B2} {:by \"t\" :replaces " (pr-str id) "})"))
            path-replaces (last-sync-path socket)
            ;; la sesión del servicio, leída por una consulta
            servicio (eval-value socket root "(d-q '[:find ?r ?a ?b :where [?p :prop/r ?r] [?p :prop/a ?a] [?p :prop/b ?b]])")
            servicio-tot (eval-value socket root "(summary)")
            servicio-rel (eval-value socket root "(count (relations))")
            servicio-errs (eval-value socket root "(count (declaration-errors))")
            ;; una sesión abierta de nuevo, en memoria, sobre el mismo disco
            fresca (project-session/open-project-session (str root) {:memory true})
            db-fresca (:db (kimun.session.interface.session/snapshot (:session fresca)))]
        (testing "ningún assert! reabrió la sesión"
          (is (not= :reopen path-existente) (str "existente: " path-existente))
          (is (not= :reopen path-nuevo) (str "nuevo: " path-nuevo))
          (is (not= :reopen path-requerido) (str "requerido: " path-requerido))
          (is (not= :reopen path-replaces) (str "replaces: " path-replaces)))
        (testing "la sesión del servicio es la de una abierta de nuevo"
          (is (= (set (map (fn [p] [(:r p) (term-name (:a p)) (term-name (:b p))]) (:propositions db-fresca)))
                 (set (map (fn [t] [(term-name (nth t 0)) (term-name (nth t 1)) (term-name (nth t 2))]) servicio)))
              "los mismos [r a b]")
          (is (= (:propositions (db/summary db-fresca)) (:propositions servicio-tot)))
          (is (= (count (:relations db-fresca)) servicio-rel))
          (is (= 0 servicio-errs)))
        (ask socket {:op "stop"})
        (is (= 0 (deref running 30000 :still-running)))
        (session/close! (:session fresca)))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))
