(ns kimun.notation.spec-import
  "A specIR spec written by hand turned into the text of a declaration file,
   without writing it. A `state` spec becomes a `vocab.scxml` machine; a
   `component` spec, one term per node that the spec term holds with
   `dcterms/hasPart`, the relations `contains` and those of its edges, and a
   node `kind` other than `core` as `dcterms/type`. Node labels and the title are
   `dcterms/title`, the label of an edge `skos/prefLabel` on its proposition, the origin `dcterms/identifier` and `dcterms/source`.

   The ids of a spec only mean something inside it, so its states and nodes are
   named under it (`door.open`, `shop.part.Basket`) with their id as
   `dcterms/identifier`, which is what the export writes: two specs that repeat
   an id do not share the thing. That it is the same one is for a declaration to
   say. An id that cannot be a name, or is repeated, is told and never guessed.

   What did not convert is found, not listed by hand: the declarations are
   loaded in memory, the view that draws them is exported and compared with
   the spec (`kimun.notation.spec-diff`)."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.notation.notation :as notation-impl]
            [kimun.notation.spec-diff :as spec-diff]
            [kimun.notation.spec-export :as spec-export]
            [kimun.notation.interface.spec-read :as spec-read]
            [kimun.scxml.interface :as scxml]
            [kimun.session.interface.session :as session]
            [kimun.views.interface.views :as views]))

(def ^:private notations
  "Spec type -> the builtin notation that exports it."
  {"state" "statechart" "component" "component"})

(defn- term
  "The symbol naming `s`, or nil when `s` cannot be written as a term."
  [s]
  (when (and (string? s)
             (re-matches #"[A-Za-z_][A-Za-z0-9_.\-]*" s)
             (not (#{"nil" "true" "false"} s)))
    (symbol s)))

(defn- skipped
  "A `:lost` entry for the `what` with `value` that was not declared as written."
  [what value why]
  {:what what :value value :why why})

(defn- named
  "`{:ids {spec-id symbol} :entries [[spec-id entry]] :lost […]}` of the
   `[id entry]` pairs `entries`, each a `what` named under `prefix`: a repeated
   id keeps its first entry, and one that is no term is left out."
  [what prefix entries]
  (let [out (reduce (fn [{:keys [ids] :as acc} [id e]]
                      (cond
                        (contains? ids id) (update acc :lost conj (skipped what id "the id is repeated: only the first is declared"))
                        (not (term id)) (update acc :lost conj (skipped what id "the id cannot be written as a term"))
                        :else (-> acc (assoc-in [:ids id] (symbol (str prefix "." id))) (update :entries conj [id e]))))
                    {:ids {} :entries [] :lost []}
                    entries)
        exported (spec-export/node-ids (map first (:entries out)))]
    (update out :lost into
            (for [[id _] (:entries out) :when (not= id (exported id))]
              (skipped what id (str "declared, but it exports as `" (exported id) "`"))))))

(defn- title-form
  "`(dcterms/title x label)` when `label` says more than the name `x`."
  [x label]
  (when (and label (not= (str label) (str x)))
    (list 'dcterms/title x (str label))))

(defn- named-forms
  "The id and the title (its label, or the id) of each `[id entry]` of `entries`."
  [ids entries]
  (mapcat (fn [[id e]]
            [(list 'dcterms/identifier (ids id) id)
             (title-form (ids id) (get e "label" id))])
          entries))

(defn- origin-forms
  [x id path]
  (cond-> [(list 'dcterms/identifier x id)]
    path (conj (list 'dcterms/source x (str path)))))

(defn- state-forms
  "`{:requires :forms :lost}` of a `state` spec declared as machine `m`."
  [m {:strs [data] :as spec}]
  (let [{:keys [ids entries lost]} (named "state" m (for [s (get data "states")] [(str (get s "id")) s]))
        entity (term (get data "entity"))
        initial (get ids (str (get data "initial")))
        transitions (for [t (get data "transitions")
                          :let [from (get ids (str (get t "from")))
                                to (get ids (str (get t "to")))]]
                      {:t t :from from :to to})
        ;; a state may be called t1 too: that name is left to it
        names (remove (set (vals ids)) (map #(symbol (str m ".t" %)) (iterate inc 1)))
        kept (map #(assoc %1 :name %2) (filter #(and (:from %) (:to %)) transitions) names)]
    (when-not initial
      (err/raise :export/unreadable
                 (str "the initial `" (get data "initial") "` is not a state of the spec that can be declared")
                 {:initial (get data "initial")}))
    {:requires '[[vocab.rdf :as rdf] [vocab.scxml :as scxml] [vocab.sh :as sh] [vocab.dcterms :as dcterms]]
     :lost (vec (concat lost
                        (for [{:keys [t from to]} transitions :when (not (and from to))]
                          (skipped "transition" [(get t "from") (get t "to")] "an end is not a declared state"))
                        (when (and (get data "entity") (not entity))
                          [(skipped "entity" (get data "entity") "it cannot be written as a term")])))
     :forms (vec (concat
                  [(list 'rdf/type m 'scxml/scxml)]
                  (when (and entity (not= entity m)) [(list 'sh/targetClass m entity)])
                  [(list 'scxml/initial m initial)]
                  (for [[id s] entries]
                    (list (if (get s "final") 'scxml/final 'scxml/state) m (ids id)))
                  (named-forms ids entries)
                  (mapcat (fn [{:keys [t from to name]}]
                            (let [event (get t "event" (get t "on"))
                                  guard (get t "cond" (get t "guard"))]
                              (cond-> [(list 'scxml/transition from name)]
                                (seq (str event)) (conj (list 'scxml/event name (str event)))
                                (seq (str guard)) (conj (list 'scxml/cond name (str guard)))
                                true (conj (list 'scxml/target name to)))))
                          kept)))
     :view {:focus (str m)}}))

(defn- component-forms
  "`{:requires :forms :lost :view}` of a `component` spec held by term `d`."
  [d {:strs [data]}]
  (let [{:keys [ids entries lost]} (named "node" (str d ".part") (for [[id n] (get data "nodes")] [(str id) n]))
        children (for [[id n] entries child (get n "contains")] [id (str child)])
        edges (for [e (get data "edges")]
                {:from (get ids (str (get e "from")))
                 :to (get ids (str (get e "to")))
                 :relation (str (get e "relation" "uses"))
                 :edge e})
        ;; a relation of the file is a var: it cannot share a name with a form
        usable? #(and (term %) (not (#{"contains" "relation" "def-view"} %)))
        kept (filter #(and (:from %) (:to %) (usable? (:relation %))) edges)
        held (filter (fn [[_ c]] (ids c)) children)
        relations (distinct (concat (when (seq held) ["contains"]) (map :relation kept)))]
    {:requires '[[vocab.dcterms :as dcterms] [vocab.skos :as skos]]
     :lost (vec (concat lost
                        (for [[p c] children :when (not (ids c))]
                          (skipped "contains" [p c] "the child is not a declared node"))
                        (for [{:keys [from to relation edge]} edges
                              :when (not (and from to (usable? relation)))]
                          (skipped "edge" [(get edge "from") relation (get edge "to")]
                                   (if (and from to)
                                     "the relation cannot be declared by that name"
                                     "an end is not a declared node")))))
     :forms (vec (concat
                  (for [r relations] (list 'relation (symbol r) (str "Relation `" r "` of the component spec " d ".")))
                  (for [[id _] entries] (list 'dcterms/hasPart d (ids id)))
                  (named-forms ids entries)
                  (for [[id n] entries
                        :let [kind (get n "kind")]
                        :when (and kind (not= "core" kind))]
                    (list 'dcterms/type (ids id) (str kind)))
                  (for [[p c] held] (list 'contains (ids p) (ids c)))
                  (mapcat (fn [{:keys [from to relation edge]}]
                            (let [line (list (symbol relation) from to)
                                  label (str (get edge "label"))]
                              (cond-> [line]
                                (seq label) (conj (list 'skos/prefLabel line label)))))
                          kept)))
     ;; by name and not by a query: Datalog needs the JVM
     :view {:hierarchy (str d ".part")
            :limit (max 1 (count entries))}}))

(defn- exported
  "The spec map kimun exports today for declared view `view` of the declaration
   text `text`, loaded in memory."
  [text file view nid notations-of-project host]
  (let [s (session/open (cond-> {:sources [{:file file :text text}]} host (assoc :host host)))]
    (try
      (let [db (:db (session/snapshot s))
            vd (views/view-data db view {:default-edges "all" :query-fn (session/query-fn s)
                                       :standing-fn (session/standing-fn s)})
            machine (when (= "statechart" nid) (scxml/machine db (first (:focus-nodes vd))))
            drawn (if machine
                    (spec-export/machine-view machine view (views/declared-titles db) (views/local-ids db))
                    (notation-impl/resolve-view vd (notation-impl/notation notations-of-project nid)))]
        (spec-diff/parse (:yaml (spec-export/export-check drawn
                                                          {:view view :doc (get-in db [:views view :doc])}
                                                          spec-read/read-spec))))
      (finally (session/close! s)))))

(defn import-spec
  "`{:ns :view :notation :forms :text :lost}` of the specIR spec YAML `text`:
   the forms of a declaration file (after its `ns`), the whole file text, the
   view it declares and what did not convert. Nothing is written. `opts`:
   `:path` where the spec lives, `:notations-of-project` the project notations and
   `:host`. Raises `:export/unsupported` for a type other than `state` and
   `component`, `:export/unreadable` for what is not a spec, and the errors of
   loading a declaration file when the text does not load."
  [text {:keys [path notations-of-project host]}]
  (let [spec (spec-diff/parse text)
        type (str (get spec "type"))
        nid (or (notations type)
                (err/raise :export/unsupported
                           (str "cannot import a spec of type `" type "`; importable: "
                                (str/join ", " (sort (keys notations))))
                           {:type type}))
        id (str (get spec "id"))
        view (spec-export/spec-id id)
        base (or (term id) (term view) (symbol (str "spec-" view)))
        title (str (get spec "title" id))
        ns-name (symbol (str "imported." view))
        {:keys [requires forms lost] vspec :view}
        ((if (= "state" type) state-forms component-forms) base spec)
        forms (vec (concat (when-let [f (title-form base title)] [f])
                           (origin-forms base id path)
                           forms
                           [(list 'def-view (symbol view) (if (str/blank? title) view title) vspec)]))
        ;; the relations come before whatever uses them
        forms (vec (concat (filter #(= 'relation (first %)) forms)
                           (remove #(= 'relation (first %)) forms)))
        file-text (str (str/join "\n" (map pr-str (cons (list 'ns ns-name (cons :require requires)) forms)))
                       "\n")
        back (exported file-text (str "kimun/imported/" view ".clj") view nid notations-of-project host)
        d (spec-diff/diff spec back)
        gone (concat
              (for [n (get-in d [:only-in-spec :nodes])] {:what "node" :value n :why "not in the export"})
              (for [e (get-in d [:only-in-spec :edges])] {:what "relation" :value e :why "not in the export"})
              (for [f (get-in d [:only-in-spec :fields])] (assoc f :what "field" :why "not in the export"))
              (for [f (:changed d)] (assoc f :what "changed" :why "the export says something else"))
              (for [f (get-in d [:only-in-view :fields])] (assoc f :what "added" :why "only in the export"))
              (for [n (get-in d [:only-in-view :nodes])] {:what "added" :value n :why "only in the export"})
              (for [e (get-in d [:only-in-view :edges])] {:what "added" :value e :why "only in the export"}))]
    {:ns ns-name
     :view view
     :notation nid
     :forms forms
     :text file-text
     :lost (vec (concat lost gone))}))
