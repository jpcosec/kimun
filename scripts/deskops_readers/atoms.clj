(ns desk.atoms (:require [desk.base :refer [isa tagged titled answers adr-supersedes adr-partially-supersedes ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/atoms/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        ;; la clase sale del archivo: atom_type atom.adr es una decision; crossroad-*.md, un cruce
        (cond (= "atom.adr" (get f "atom_type")) (isa id AtomAdr)
              (clojure.string/starts-with? (basename (:path doc)) "crossroad-") (isa id Crossroad)
              :else (isa id Atom))
        (each adr-supersedes id f "supersedes")
        (each adr-partially-supersedes id f "partial_supersedes")
        (when (seq (get f "title")) (titled id (get f "title")))
        (each answers id f "five_wh_one_plus")
        (each tagged id f "tags")))))
