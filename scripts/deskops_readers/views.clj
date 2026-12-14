(ns desk.views (:require [desk.base :refer [isa tagged has-notation ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "deskops/data/views/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id View)
        (each has-notation id f "notation")
        (each tagged id f "tags")))))
