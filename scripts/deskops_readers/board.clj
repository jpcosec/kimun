(ns desk.board (:require [desk.base :refer [isa tagged has-scope has-tasks has-pills has-rituals ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

;; `:ids` (docs/v2/06 §3): el lector ve `{ruta id}` de los documentos del proyecto que declaran
;; `id` en su frontmatter, para resolver una ruta listada en el Board al nodo de su documento.
(reading (files "desk/tasks/Board.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Board)
        (each has-scope id f "scope")
        (each tagged id f "tags")
        ;; cada ruta de tarea se reduce a su nombre sin .md: el id de la tarea
        (doseq [p (vals-of f "tasks")]
          (has-tasks id (symbol (basename p))))
        (doseq [p (vals-of f "pills")]
          (has-pills id (symbol (basename p))))
        ;; un ritual se nombra por su ruta: la ruta se resuelve al id que el documento declara
        ;; (`ritual-phase`), y si el archivo no lo declara se cae al nombre sin .md
        (doseq [p (vals-of f "rituals")]
          (has-rituals id (symbol (or (get (:ids doc) p) (basename p))))))))
  :ids)
