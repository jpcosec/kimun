(ns desk.runtimes (:require [desk.base :refer [isa tagged has-status has-kind has-binary has-model-flag has-fallback-models-flag has-fallback-models-join has-tools-flag has-tools-join has-system-prompt-flag has-system-prompt-delivery has-session-flag has-extra-args has-unsupported-role-fields ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/runtimes/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id Runtime)
        (each has-status id f "status")
        (each has-kind id f "kind")
        (each has-binary id f "binary")
        (each has-model-flag id f "model_flag")
        (each has-fallback-models-flag id f "fallback_models_flag")
        (each has-fallback-models-join id f "fallback_models_join")
        (each has-tools-flag id f "tools_flag")
        (each has-tools-join id f "tools_join")
        (each has-system-prompt-flag id f "system_prompt_flag")
        (each has-system-prompt-delivery id f "system_prompt_delivery")
        (each has-session-flag id f "session_flag")
        (each has-extra-args id f "extra_args")
        (each has-unsupported-role-fields id f "unsupported_role_fields")
        (each tagged id f "tags")))))
