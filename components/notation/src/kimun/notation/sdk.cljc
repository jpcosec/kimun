(ns kimun.notation.sdk
  "SDK functions that draw a view with a notation and export it."
  (:require [kimun.project-root.interface :as roots]
            [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.envelope.interface :as envelope]
            [kimun.kernel.interface.err :as err]
            [kimun.notation.notation :as notation-impl]
            [kimun.notation.spec-diff :as spec-diff-impl]
            [kimun.notation.spec-export :as spec-export-impl]
            [kimun.notation.spec-import :as spec-import-impl]
            [kimun.notation.interface.spec-read :as spec-read]
            [kimun.scxml.interface :as scxml]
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
    :doc "The specIR spec YAML (a string) of a view drawn with a notation: statechart -> state, uml-class -> class, component -> component, activity -> activity. id is the declared view name sanitized to [a-z0-9-] (else kimun-view), title its doc (else the focus label, else the id), version \"1\". Nodes are labelled with their declared title (skos:prefLabel, rdfs:label, dcterms:title), a title declared on a proposition labels its line (the event of a transition), and a glyph other than the default gives the kind (in component, else the type declared as a text with dcterms/type); validate it with `sldb notations validate FILE`. A statechart view focused on a state machine (vocab.scxml/scxml) exports the machine, whatever else the view says: its states, initial, finals and transitions with event and cond. A view cut at its node limit, what a state spec cannot carry and relations of the view that the spec does not keep are told in the :warnings of the envelope (export-check lists them). Fails with notation/unknown, export/unsupported (a notation without a spec type), export/empty or export/all-relations-lost (the view shows relations of the graph and the spec keeps none; data :lost)."
    :example "(export-spec {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "export-check"
    :signature "(export-check spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Export a view drawn with a notation (as export-spec) and check it by reading the YAML back: {:yaml :loss :projection {:rules :conserves :check :roundtrip :lost {:nodes [view ids not in the spec] :edges [[source relation target] drawn but not read back from the spec] :skipped [[source relation target] the notation does not draw] :labels [[id label]] :kinds [[id kind]] :notes [[source relation target note]] :relation-names [[source relation target]], these four only when not empty, :truncated {:limit n}, only when the view was cut :machine [{:what relation :values [...] :transition t}], only for a state machine: what a state spec cannot carry, such as assign and the class it governs}}}. :loss is nil when nothing was left out, else {:total? :message}, also told in the :warnings of the envelope. Nodes match by their spec id, relations by relation_type from source to target. Fails with notation/unknown, export/unsupported or export/empty; a total loss does not fail it."
    :example "(export-check {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "spec-diff"
    :signature "(spec-diff text spec-or-name notation)"
    :category "views"
    :read-only true
    :doc "Compare the specIR spec YAML `text` with what export-spec would say of the view today, both ways: {:only-in-spec {:nodes [spec-id] :edges [[from relation to]] :fields [{:node|:edge|:diagram :field :value}]} :only-in-view {…} :changed [{:node|:edge|:diagram :field :spec :view}] :same?}. Nodes match by their spec id, relations by [from relation to] (contains is one); every field written on either side is compared, on/event and guard/cond being the same. A spec just exported of the same view gives no difference. What the view shows and no spec can carry is warned as export-check does. Fails as export-check, with export/unreadable (text that is not a spec) or export/unsupported (a spec of another type than the notation's)."
    :example "(spec-diff (:content (read-file \"docs/machine.yml\")) {:focus \"Machine\" :depth 2} \"statechart\")"}
   {:name "import-spec"
    :signature "(import-spec text) | (import-spec text path)"
    :category "views"
    :read-only true
    :doc "Turn a specIR spec YAML of type state or component into declarations, without writing them: {:ns :view :notation :forms :text :lost}. :text is a declaration file (save it under kimun/, or add its :forms with declare add): a state spec is a vocab.scxml machine, a component spec one term per node with contains and the relations of its edges; states and nodes are named under their spec (door.open, shop.part.Basket), so two specs that repeat an id do not mix; node labels, title and origin (spec id and, when given, path) are dcterms, the label of an edge a skos:prefLabel on its proposition. Exporting :view with :notation gives the spec back; :lost lists what does not come back or could not be declared. Fails with export/unsupported (another type) or export/unreadable (not a spec, or no initial state that can be declared)."
    :example "(import-spec (:content (read-file \"docs/machine.yml\")) \"docs/machine.yml\")"}])

(defn- fns
  "The functions of the `notation` group over the session context."
  [{:keys [root session-box]}]
  (let [current-db #(session/box-db session-box)
        view-opts (fn [] {:default-edges "all" :query-fn (session/query-fn @session-box)
                          :standing-fn (session/standing-fn @session-box)})
        exportable
          (fn [x nid]
            ;; [drawn-view export-opts] of view x drawn with notation nid; a
            ;; statechart focused on a state machine is the machine itself
            (let [x (if (symbol? x) (str x) x)
                  db (current-db)
                  n (notation-impl/notation (project-notations root) (str nid))
                  _ (spec-export-impl/spec-type (:id n))
                  vd (views/view-data db x (view-opts))
                  declared (when (:view vd) (get-in db [:views (:view vd)]))
                  [focus & others] (:focus-nodes vd)
                  machine (when (and (= "statechart" (:id n)) focus (not others))
                            (scxml/machine db focus))]
              [(if machine
                 (spec-export-impl/machine-view machine (:view vd) (views/declared-titles db) (views/local-ids db))
                 (notation-impl/resolve-view vd n))
               {:view (:view vd) :doc (:doc declared) :focus (:focus (:spec vd))}]))]
      (letfn [(checked [x nid]
                (let [[r opts] (exportable x nid)
                      answer (spec-export-impl/export-check r opts spec-read/read-spec)]
                  (some-> answer :loss :message envelope/notice!)
                  answer))]
        {'import-spec
         (fn
           ([text] (spec-import-impl/import-spec text {:notations-of-project (project-notations root)
                                                       :host (:host @session-box)}))
           ([text path] (spec-import-impl/import-spec text {:path path
                                                            :notations-of-project (project-notations root)
                                                            :host (:host @session-box)})))

         'spec-diff
         (fn [text x nid]
           (let [spec (spec-diff-impl/parse text)
                 type (str (get spec "type"))
                 wanted (spec-export-impl/spec-type (str nid))]
             (when (not= type wanted)
               (err/raise :export/unsupported
                          (str "the spec is of type `" type "`, but notation `" nid "` exports `" wanted "`")
                          {:type type :notation (str nid)}))
             (spec-diff-impl/diff spec (spec-diff-impl/parse (:yaml (checked x nid))))))

         'notations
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
           (:yaml (spec-export-impl/refuse-total-loss! (checked x nid))))

         'export-check
         (fn [x nid] (checked x nid))})))

(def group
  "The `notation` functions of the SDK: `{:name :catalog :fns}`."
  {:name "notation"
   :catalog catalog
   :fns fns})
