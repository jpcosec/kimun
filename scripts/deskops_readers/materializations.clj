(ns desk.materializations (:require [desk.base :refer [isa tagged titled materializes target-kind contract-for ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/materializations/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Materialization)
        (when (seq (get f "title")) (titled id (get f "title")))
        (each target-kind id f "target_kind")
        (doseq [a (get f "source_atoms")]
          (contract-for id (term a))
          (when (seq (get f "target_identity"))
            (materializes (term a) (term (get f "target_identity")))))
        (each tagged id f "tags")))))
