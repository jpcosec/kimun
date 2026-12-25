(ns kimun.notation.sdk
  "SDK functions that draw a view with a notation and export it."
  (:require [kimun.project-root.interface :as roots]
            [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.notation.notation :as notation-impl]
            [kimun.notation.spec-export :as spec-export-impl]
            [kimun.notation.interface.spec-read :as spec-read]
            [kimun.session.interface.session :as session]
            [kimun.views.interface.views :as views]))

(defn- project-notations
  "`{id notation}` of `<root>/kimun/notations/*.edn` (the id is the file
   name), read with `notation-impl/read-notation`."
  [root]
  (let [dir (some-> (roots/declarations-dir root) (fs/path "notations"))]
    (if (and dir (fs/directory? dir))
      (into {} (for [f (sort (map str (fs/glob dir "*.edn")))
                     :let [id (str/replace (str (fs/file-name f)) #"\.edn$" "")]]
                 [id (notation-impl/read-notation id (slurp f) (str "kimun/notations/" id ".edn"))]))
      {})))

(def ^:private catalog
  [{:name "notations"
    :signature "(notations)"
    :category "views"
    :read-only true
    :doc "List the notations a view can be drawn with: the ten builtin (spec2viz's eight, mindmap, hierarchy) and kimun/notations/*.edn of the project, which replace a builtin of the same id: [{:id :title :diagram_type :level :layout :origin}]."
    :example "(notations)"}
   {:name "render-view"
    :signature "(render-view spec-or-name) | (render-view spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Draw a view with a notation (spec2viz notation contract §11): {:spec :title :diagram_type :notation :palette :level :layout :nodes :links :fragments :skipped :legend}. The view is a spec map or the name of a (def-view ...); the notation defaults to hierarchy for a :hierarchy spec and component otherwise. Fails with notation/unknown, notation/invalid or notation/no-glyph."
    :example "(render-view {:hierarchy \"UI\"} \"hierarchy\")"}
   {:name "export-spec"
    :signature "(export-spec spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "The specIR spec YAML (a string) of a view drawn with a notation: statechart -> state, uml-class -> class, component -> component, activity -> activity. id is the declared view name sanitized to [a-z0-9-] (else kimun-view), title its doc (else the focus label, else the id), version \"1\"; validate it with `sldb notations validate FILE`. Fails with notation/unknown, export/unsupported (a notation without a spec type) or export/empty."
    :example "(export-spec {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "export-check"
    :signature "(export-check spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Export a view drawn with a notation (as export-spec) and check it by reading the YAML back: {:yaml :projection {:rules :conserves :check :roundtrip :lost {:nodes [view ids not in the spec] :edges [[source relation target] of the view not in the spec]}}}. Nodes match by their spec id, relations by relation_type from source to target. Fails as export-spec."
    :example "(export-check {:focus \"Machine\" :depth 2} \"statechart\")"}])

(defn- fns
  "The functions of the `notation` group over the session context."
  [{:keys [root session-box]}]
  (let [current-db #(session/box-db session-box)
        view-opts (fn [] {:default-edges "all" :query-fn (session/query-fn @session-box)})
        exportable
          (fn [x nid]
            ;; [drawn-view export-opts] of view x drawn with notation nid
            (let [x (if (symbol? x) (str x) x)
                  db (current-db)
                  n (notation-impl/notation (project-notations root) (str nid))
                  _ (spec-export-impl/spec-type (:id n))
                  vd (views/view-data db x (view-opts))
                  declared (when (:view vd) (get-in db [:views (:view vd)]))]
              [(notation-impl/resolve-view vd n)
               {:view (:view vd) :doc (:doc declared) :focus (:focus (:spec vd))}]))]
      {'notations
       (fn [] (notation-impl/catalog (project-notations root)))

       'render-view
       (fn
         ([x] (let [vd (views/view-data (current-db) (if (symbol? x) (str x) x) (view-opts))]
                (notation-impl/resolve-view vd (notation-impl/notation (project-notations root)
                                                             (notation-impl/default-id (:spec vd))))))
         ([x nid] (let [vd (views/view-data (current-db) (if (symbol? x) (str x) x) (view-opts))]
                    (notation-impl/resolve-view vd (notation-impl/notation (project-notations root) (str nid))))))

       'export-spec
       (fn [x nid]
         (let [[r opts] (exportable x nid)]
           (spec-export-impl/view->yaml r opts)))

       'export-check
       (fn [x nid]
         (let [[r opts] (exportable x nid)]
           (spec-export-impl/export-check r opts spec-read/read-spec)))}))

(def group
  "The `notation` functions of the SDK: `{:name :catalog :fns}`."
  {:name "notation"
   :catalog catalog
   :fns fns})
