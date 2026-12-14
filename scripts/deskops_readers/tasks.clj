(ns desk.tasks (:require [desk.base :refer [isa tagged has-status depends-on uses has-pill at-node has-type touches cites inherits-from ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/tasks/**/task-*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Task)
        (each has-status id f "status")
        (each at-node id f "current_node")
        (each has-type id f "task_type")
        (each depends-on id f "depends_on")
        (each uses id f "atoms")
        (each has-pill id f "pills")
        (each touches id f "files")
        (each inherits-from id f "inherits_from")
        ;; references mezcla rutas, URLs y referencias Model:id: va como texto, sin reducir
        (doseq [v (vals-of f "references")] (cites id v))
        (each tagged id f "tags")))))
