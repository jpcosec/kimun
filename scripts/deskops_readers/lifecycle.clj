(ns desk.lifecycle (:require [desk.base :refer [isa tagged has-subject has-severity has-moment relation-source relation-target relation-type has-name has-direction has-cardinality has-axis has-source-types has-target-types task-activates task-completes task-hands-to-closeout task-returns-to-execution task-hands-to-testing superseded resolved-by legacy-resolved supersedes ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

;; Un archivo del ciclo de vida es una de tres cosas, segun su frontmatter:
;; - RelationDoc (tiene source_id): la arista misma, (R A B), mas sus datos;
;; - RelationTypeDoc (tiene name y direction): el tipo de relacion;
;; - RuleDoc (lo demas): la regla.
;; Una lectura no puede nombrar una relacion con un dato, asi que la arista de un RelationDoc
;; se emite con la relacion declarada en desk.base para cada RelationTypeDoc del desk.
(defn edge! [rt a b]
  (case rt
    "task_activates" (task-activates a b)
    "task_completes" (task-completes a b)
    "task_hands_to_closeout" (task-hands-to-closeout a b)
    "task_returns_to_execution" (task-returns-to-execution a b)
    "task_hands_to_testing" (task-hands-to-testing a b)
    "superseded" (superseded a b)
    "resolved-by" (resolved-by a b)
    "legacy-resolved" (legacy-resolved a b)
    "supersedes" (supersedes a b)
    nil))

(defn read-lifecycle-doc [doc]
  (when-let [f (:front doc)]
    (let [id (symbol (basename (:path doc)))]
      (cond
        (contains? f "source_id")
        (do (isa id LifecycleRelation)
            (each relation-source id f "source_id")
            (each relation-target id f "target_id")
            (each relation-type id f "relation_type")
            (edge! (get f "relation_type") (term (get f "source_id")) (term (get f "target_id")))
            (each tagged id f "tags"))

        (and (contains? f "name") (contains? f "direction"))
        (let [rid (symbol (get f "name"))]
          (isa rid RelationType)
          (each has-direction rid f "direction")
          (each has-cardinality rid f "cardinality")
          (each has-axis rid f "axis")
          (each has-source-types rid f "source_types")
          (each has-target-types rid f "target_types"))

        :else
        (do (isa id LifecycleRule)
            (each has-subject id f "subject")
            (each has-severity id f "severity")
            (each has-moment id f "moment")
            (each tagged id f "tags"))))))

(reading (files "desk/lifecycle/**/*.md") read-lifecycle-doc)
(reading (files "desk/supersessions/**/*.md") read-lifecycle-doc)
(reading (files "sldb/relation_types/*.md") read-lifecycle-doc)
