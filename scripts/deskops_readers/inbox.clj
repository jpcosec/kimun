(ns desk.inbox (:require [desk.base :refer [isa tagged has-kind has-sender-project has-target-project has-status has-acknowledged-by ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/inbox/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (symbol (basename (:path doc)))]
        (isa id InboxNote)
        (each has-kind id f "kind")
        (each has-sender-project id f "sender_project")
        (each has-target-project id f "target_project")
        (each has-status id f "status")
        (each has-acknowledged-by id f "acknowledged_by")
        (each tagged id f "tags")))))
