(ns desk.board (:require [desk.base :refer [isa tagged has-scope has-tasks has-pills has-rituals ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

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
        (doseq [p (vals-of f "rituals")]
          (has-rituals id (symbol (basename p))))))))
