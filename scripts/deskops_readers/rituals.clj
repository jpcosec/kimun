(ns desk.rituals (:require [desk.base :refer [isa tagged ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/rituals/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Ritual)
        (each tagged id f "tags")))))
