(ns kimun.http.views
  "Shared pieces of the HTTP routes (`kimun.face.http.routes`): running a
   CLI command for a request, opening a read-only project session, returning
   an envelope under a status other than `status-of`'s, and the projection-backed
   views (`/schema`, `/graph`, `/save`, `/lint`, `/ast`) composed from
   declarations, projections, and authoring SDK calls."
  (:require [babashka.fs :as fs]
            [kimun.document-fields.interface :as ops-models]
            [cheshire.core :as json]
            [kimun.base.interface.err :as err]
            [kimun.envelope.interface :as env]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.projection.interface.write :as write-seen]
            [kimun.command.interface :as command]
            [kimun.search.interface.search :as sdk-corpus]))

(defn fail
  "A failure envelope `{:ok false :error {:type :message :data} :exit n}`."
  [type message data exit]
  (env/failure type message data exit))

(defn run-command
  "Runs `argv` through `kimun.command.interface/run`, with the SDK of this server's `ctx`
   and `--format json` appended (or inserted before any `--` terminator);
   returns its envelope."
  [ctx argv]
  (let [v (vec argv)
        extra ["--format" "json"]
        idx (.indexOf v "--")
        full (if (neg? idx)
               (into v extra)
               (-> (subvec v 0 idx) (into extra) (into (subvec v idx))))]
    (:envelope (command/run full (or (:env ctx) {}) (str (or (:cwd ctx) ".")) (select-keys ctx [:sdk :service])))))

(defn command-route
  "A route handler that runs a CLI command. `tokens` is the fixed command, e.g.
   `[\"stores\" \"health\"]`. Options: `:query` `{param \"--flag\"}` forwards
   those query/path parameters as flags when present; `:positional` `[param …]`
   appends those parameters as positional arguments; `:required` `[param …]`
   rejects a request lacking one with a usage failure (400); `:argv-fn`
   `(fn [request])` returning extra argv, for anything else. The result is the
   command's own envelope."
  [tokens & {:keys [query positional required argv-fn]}]
  (fn [request ctx]
    (let [params (merge (:query-params request) (:path-params request))
          missing (first (remove #(contains? params %) required))]
      (if missing
        (fail :serve/missing-parameter (str "Missing parameter: " (name missing)) {:parameter (name missing)} 6)
        (run-command ctx (-> (vec tokens)
                             (into (keep #(get params %) positional))
                             (into (mapcat (fn [[k flag]] (when (contains? params k) [flag (get params k)])) query))
                             (into (when argv-fn (argv-fn request)))))))))

(defn param
  "Query/path parameter `k` of `request`, or nil."
  [request k]
  (get (merge (:query-params request) (:path-params request)) k))

(defn missing-parameter
  "The usage failure (400) naming parameter `k`."
  [k]
  (fail :serve/missing-parameter (str "Missing parameter: " (name k)) {:parameter (name k)} 6))

(defn as-status
  "The Ring response of `envelope` under `status` (the route's override of
   `status-of`), for the cases where v1 answered another code."
  [status envelope]
  {:status status :headers {} :body (json/generate-string envelope)})

(defn- name-or-str [t] (if (keyword? t) (subs (str t) 1) (str t)))

(defn override
  "`envelope`, answered under `(statuses error-type)` when it is a failure
   whose type is in `statuses` (a map of error-type string to status); else
   `envelope` untouched (so `status-of` applies)."
  [statuses envelope]
  (if-let [s (and (not (:ok envelope)) (get statuses (some-> envelope :error :type name-or-str)))]
    (as-status s envelope)
    envelope))

(defn project-root-of
  "Resolved project root string from HTTP `ctx`."
  [ctx]
  (str (project-session/project-root (str (or (:cwd ctx) ".")))))

(defn with-session
  "Runs `(f db root)` against a read-only in-memory session of the project
   in `ctx`."
  [ctx f]
  (let [root (project-root-of ctx)]
    (project-session/with-project-session
     root
     {:memory true :read-only true :sdk (command/sdk-of (:sdk ctx))}
     (fn [{:keys [session]}]
       (f (ops-models/session-db session) root)))))

(defn with-temp-file
  "Writes `text` to a temp file called `fname`, calls `(f path)`, deletes it."
  [fname text f]
  (let [dir (fs/create-temp-dir {:prefix "kimun-serve-"})
        file (str (fs/path dir fname))]
    (try (spit file text) (f file) (finally (fs/delete-tree dir)))))

(defn with-payload
  "Calls `(f path)` with a temp JSON file holding `payload`."
  [payload f]
  (with-temp-file "payload.json" (json/generate-string payload) f))

;; ------------------------------------------------------------------- schema / graph

(defn- field-view [{:keys [name type required description default]}]
  {:name name :kind type :required (boolean required) :description description :default default})

(defn schema
  "`GET /schema`: every `(def-projection ...)` in the project session with
   `{:id :model :model_ref :version :fields :containment :references :semantics
   :template}`; projections that fail compilation are returned in `:unavailable`."
  [_request ctx]
  (with-session
   ctx
   (fn [db _root]
     (let [views (for [p (sort-by :name (vals (:projections db)))]
                   (try
                     (let [d (ops-models/descriptor db p)]
                       {:ok {:id (:name p)
                             :model (:name p)
                             :model_ref (:name p)
                             :version 1
                             :fields (mapv field-view (:fields d))
                             :base (or (:base d) [])
                             :containment (or (:containment d) {})
                             :references (or (:references d) [])
                             :semantics (vec (get d :semantics []))
                             :template (:template d)
                             :state :active}})
                     (catch #?(:clj Exception :cljs :default) e
                       {:unavailable {:model (:name p) :model_ref (:name p) :reason (ex-message e)}})))]
       (env/ok "schema"
               {:data {:models (vec (keep :ok views))
                       :unavailable (vec (keep :unavailable views))}})))))

(defn graph
  "`GET /graph`: every document matched by a declared projection as
   `{:id :model_name :path :version :payload :semantic_tags}` (`version` is
   the SHA-256 digest of the file)."
  [_request ctx]
  (with-session
   ctx
   (fn [db root]
     (let [by-name (into {} (map (juxt :name identity)) (vals (:projections db)))
           assigned (ops-models/assign-files db root (vals by-name))
           pairs (sort-by :path
                          (for [[proj-name paths] assigned
                                :let [proj (get by-name proj-name)]
                                :when proj
                                p paths]
                            {:path p :projection proj}))
           views (for [{:keys [path projection]} pairs]
                   (try
                     (let [bytes (fs/read-all-bytes (fs/path root path))
                           payload (ops-models/raw-fields projection (String. ^bytes bytes "UTF-8"))
                           ver (write-seen/content-hash bytes)]
                       {:ok {:id path
                             :model_name (:name projection)
                             :path path
                             :version ver
                             :payload payload
                             :semantic_tags []}})
                     (catch #?(:clj Exception :cljs :default) e
                       {:unavailable {:model (:name projection)
                                      :model_ref (:name projection)
                                      :doc path
                                      :reason (ex-message e)}})))]
       (env/ok "graph"
               {:data {:documents (vec (keep :ok views))
                       :unavailable (vec (keep :unavailable views))}})))))

;; ------------------------------------------------------------------------- save

(def ^:private save-order {"create" 0 "update" 1 "delete" 2})

(defn- save-documents
  "Runs `project-writer/save-projections!` over `changes` as a command of this
   server: its envelope is the one of `eval`, `:value` one result per change."
  [ctx changes]
  (let [entries (mapv (fn [{:keys [id payload expected]}]
                        {:path (ops-models/normalize-path id)
                         :fields (or payload {})
                         :expected-hash (some-> expected str)})
                      changes)
        cwd (str (or (:cwd ctx) "."))
        group (fn [_ _ opts _]
                (project-session/with-project-session
                 cwd opts
                 (fn [{:keys [root session] :as info}]
                   (let [results (writer/save-projections! session nil (str root) entries)]
                     (env/ok "eval" {:warnings (project-session/warnings info)
                                     :data {:root (str root)
                                            :value (env/safe-data results)}})))))
        e (:envelope (command/run ["save" "--format" "json"] (or (:env ctx) {}) cwd
                                  {:sdk (:sdk ctx) :groups {"save" group}}))
        {:keys [type data]} (:error e)]
    (if (= "authoring/conflict" type)
      (fail :serve/stale (str (:id data) " changed on disk; reload to avoid overwriting it.") {:id (:id data)} 4)
      e)))

(defn save
  "`POST /save`. Batch: `{changes: [{id action model payload expected}]}` or
   single `{doc payload}`; all the documents are written, or none."
  [request ctx]
  (let [{:keys [changes doc payload]} (:json request)]
    (cond
      (and (string? doc) (map? payload))
      (let [e (save-documents ctx [{:id doc :payload payload}])]
        (if (:ok e)
          (assoc e :data (assoc (:data e) :value (first (:value (:data e))) :saved [doc] :doc doc))
          e))

      (not (and (sequential? changes)
                (every? #(and (map? %)
                              (string? (:id %))
                              (contains? #{"create" "update"} (:action %)))
                        changes)))
      (fail :serve/bad-body "Expected {changes: [{id, action: create|update, payload}]} or {doc, payload}." {} 6)

      :else
      (let [ordered (sort-by (comp save-order :action) changes)
            e (save-documents ctx ordered)]
        (if (:ok e)
          (assoc e :command "save" :data {:saved (mapv :id ordered)})
          e)))))

;; ------------------------------------------------------------------ lint / ast

(defn lint
  "`GET /lint`: `stores health` anchor findings merged with unresolved Markdown
   `[[links]]` from `kimun.search.core/lint-links-project`, formatted as `{:count :problems
   [{:kind :severity :doc :detail}]}`."
  [_request ctx]
  (let [e (run-command ctx ["stores" "health"])
        d (:data e)
        link-res (sdk-corpus/lint-links-project (project-root-of ctx))
        problems (vec
                  (concat
                   (when-not (:ok e)
                     [{:kind (name-or-str (get-in e [:error :type]))
                       :severity "error"
                       :doc nil
                       :detail (get-in e [:error :message])}])
                   (for [p (:missing d)]
                     {:kind "anchors/missing" :severity "error" :doc p :detail (str "missing anchored path: " p)})
                   (for [p (:moved d)]
                     {:kind "anchors/moved" :severity "warning" :doc p :detail (str "moved anchor lines: " p)})
                   (for [p (:loose d)]
                     {:kind "anchors/loose" :severity "warning" :doc p :detail (str "loose anchor hash: " p)})
                   (for [lp (:problems link-res)]
                     (cond-> {:kind (or (:kind lp) "links/unresolved")
                              :severity "error"
                              :doc (:doc lp)
                              :target (:target lp)
                              :reason (:reason lp)
                              :detail (str "unresolved link [[" (:target lp) "]] (" (:reason lp) ")")}
                       (:predicate lp) (assoc :predicate (:predicate lp))))))]
    (env/ok "lint" {:data {:count (count problems) :problems problems}})))

(defn ast
  "`GET /ast?doc=`: `{:name :model :payload :sections}` parsed from the project
   document and its matching projection."
  [request ctx]
  (if-let [d (param request :doc)]
    (let [rel (ops-models/normalize-path d)]
      (with-session
       ctx
       (fn [db root]
         (let [abs (fs/path root rel)]
           (if-not (fs/regular-file? abs)
             (fail :docs/missing (str "document not found: " rel) {:path rel} 1)
             (let [text (slurp (str abs))
                   proj (ops-models/linked-projection db root rel)
                   payload (when proj
                             (ops-models/raw-fields proj text))
                   sections (ops-models/headings text)]
               (env/ok "ast"
                       {:data {:name rel
                               :model (:name proj)
                               :payload payload
                               :sections {:document rel :sections sections}}})))))))
    (missing-parameter :doc)))
