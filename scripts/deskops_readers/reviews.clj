(ns desk.reviews (:require [desk.base :refer [isa tagged has-kind has-fact has-subject has-engine has-actor has-verdict has-subject-ref ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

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
