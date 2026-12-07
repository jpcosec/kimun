(ns desk.sections (:require [desk.base :refer [has-section]]))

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

;; Las secciones de cada documento Markdown que el desk lleva: una proposicion por encabezado,
;; con la ruta de titulos (los de sus ancestros y el suyo) unida por " > ".
(defn read-sections [doc]
  (let [f (:front doc)
        id (if (and f (string? (get f "id")) (not (clojure.string/blank? (get f "id"))))
             (term (get f "id"))
             (symbol (basename (:path doc))))]
    (doseq [s (:sections doc)]
      (when-not (clojure.string/blank? (:title s))
        (has-section id (clojure.string/join " > " (:path s)))))))

(reading (files "desk/**/*.md") read-sections)
(reading (files "runs/subagents/**/run.md") read-sections)
(reading (files "deskops/data/views/*.md") read-sections)
(reading (files "sldb/relation_types/*.md") read-sections)
