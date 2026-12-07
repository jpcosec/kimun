(ns desk.reviews (:require [desk.base :refer [isa tagged has-kind has-fact has-subject has-engine has-actor has-verdict has-subject-ref]]))

;; Referencias: doc:Model:id@sha256:HASH, doc:Model:id y Model:id pasan a id.
;; Todo lo demas queda igual.
(defn ref-id [v]
  (if-let [m (re-matches #"(?:doc:)?[A-Z][A-Za-z0-9]*:([^@\s]+)(?:@sha256:[0-9a-fA-F]+)?" v)]
    (second m)
    v))

(defn basename [path]
  (let [n (last (clojure.string/split path #"/"))]
    (if (clojure.string/ends-with? n ".md") (subs n 0 (- (count n) 3)) n)))

;; Valores de una clave: una cadena no vacia o una lista de cadenas no vacias.
(defn vals-of [f k]
  (let [v (get f k)]
    (cond (string? v) (if (clojure.string/blank? v) [] [v])
          (sequential? v) (filter #(and (string? %) (not (clojure.string/blank? %))) v)
          :else [])))

(defn term [v] (symbol (ref-id v)))

;; (each has-kind id f "kind"): una proposicion por valor de la clave. Es macro porque
;; las relaciones lo son: no se pueden pasar como valor.
(defmacro each [rel id f k]
  `(doseq [v# (vals-of ~f ~k)] (~rel ~id (term v#))))

;; --- fin de los helpers compartidos

;; El frontmatter con lineas en blanco dentro de un escalar YAML de varias lineas ya lo lee kimun
;; (`profile/frontmatter-end` acepta YAML multilinea): la lectura de respaldo de 2026-11-16 salio
;; el 2026-12-07, tras comprobar que sin ella se leen las mismas 1156 reviews y 7420 proposiciones.
(reading (files "desk/reviews/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Review)
        (each has-kind id f "kind")
        (each has-fact id f "fact")
        (each has-subject id f "subject")
        (each has-subject-ref id f "subject_ref")
        (each has-engine id f "engine")
        (each has-actor id f "actor")
        (each has-verdict id f "verdict")
        (each tagged id f "tags")))))
