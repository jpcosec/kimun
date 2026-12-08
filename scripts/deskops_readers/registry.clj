(ns desk.registry (:require [desk.base :refer [isa tagged has-status has-path ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/registry/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Repository)
        (each has-path id f "path")
        (each has-status id f "status")
        (each tagged id f "tags")))))
