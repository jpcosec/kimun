(ns desk.runs (:require [desk.base :refer [isa tagged has-kind has-outcome run-of-task run-by-role ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "runs/subagents/**/run.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Run)
        (each run-of-task id f "task_id")
        (each run-by-role id f "role_id")
        (each has-kind id f "kind")
        (each has-outcome id f "outcome")
        (each tagged id f "tags")))))
