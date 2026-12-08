(ns desk.drawer-tasks (:require [desk.base :refer [isa tagged has-status depends-on uses has-pill at-node has-type touches has-owner-repo has-node-role has-requires has-parent-id has-children ref-id basename vals-of term]]))

(defmacro each [rel id f k]
  `(doseq [v# (~'vals-of ~f ~k)] (~rel ~id (~'term v#))))

(reading (files "desk/drawer/tasks/**/*.md")
  (fn [doc]
    (when-let [f (:front doc)]
      (let [id (term (get f "id"))]
        (isa id DrawerTask)
        (each has-status id f "status")
        (each has-owner-repo id f "owner_repo")
        (each has-node-role id f "node_role")
        (each has-requires id f "requires")
        (each has-parent-id id f "parent_id")
        (each has-children id f "children")
        (each at-node id f "current_node")
        (each has-type id f "task_type")
        (each depends-on id f "depends_on")
        (each uses id f "atoms")
        (each has-pill id f "pills")
        (each touches id f "files")
        (each tagged id f "tags")))))
