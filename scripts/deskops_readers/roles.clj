(ns desk.roles (:require [desk.base :refer [isa tagged has-name has-kind has-model has-fallback-models has-tools has-system-prompt-mode has-default-context ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/roles/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Role)
        (each has-name id f "name")
        (each has-kind id f "kind")
        (each has-model id f "model")
        (each has-fallback-models id f "fallback_models")
        (each has-tools id f "tools")
        (each has-system-prompt-mode id f "system_prompt_mode")
        (each has-default-context id f "default_context")
        (each tagged id f "tags")))))
