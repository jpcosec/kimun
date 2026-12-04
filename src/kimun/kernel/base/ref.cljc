(ns kimun.kernel.base.ref
  "Canonical references between views (docs/v2/drafts/diseno-vistas-y-grafo.md
   §3.1): one string names a thing of kimun's world. Pure Ring 0, no I/O:
   `parse` a string into `{:kind …}`, `render` it back, and `label` it.

   | prefix          | kind           | fields              |
   |-----------------|----------------|---------------------|
   | (none), `term:` | `:term`        | `:name`             |
   | `at:`           | `:anchor`      | `:path` `:locator`  |
   | `doc:`          | `:doc`         | `:path`             |
   | `files:`        | `:files`       | `:pattern`          |
   | `generated:`    | `:generated`   | `:path`             |
   | `prop:`         | `:proposition` | `:id`               |
   | `rel:`          | `:relation`    | `:name`             |
   | `view:`         | `:view`        | `:name`             |
   | `[store:]st/…`  | `:struct`      | see below           |
   | `[store:]se/…`  | `:semantic`    | `:tag` (`:store`)   |

   The two address spaces of sldb's grammar
   (`SLDB_1/sldb/docs/architecture/one-address-grammar-two-spaces.md` §2), under
   an optional `store:` (omitted = the local store):

   | address                            | map                                            |
   |------------------------------------|------------------------------------------------|
   | `st/<Model>`                       | `{:kind :struct :model M}`                     |
   | `st/<Model>/@<field>`              | `… :field-schema f}`                           |
   | `st/<Model>/<doc>`                 | `… :doc d}`                                    |
   | `st/<Model>/<doc>/<field>/<sub>…`  | `… :doc d :field-path [f sub …]}`              |
   | `st/<Model>/<doc>#<section>`       | `… :doc d :section s}`                         |
   | `se/<tag.with.dots>`               | `{:kind :semantic :tag t}`                     |

   A structural `#<section>` is the heading text after the first `#` and is
   never read as EDN: only `at:` carries an EDN locator (`#[…]`), so the prefix
   decides which one a `#` opens.

   An anchor renders as `at:<path>` when its locator is empty and as
   `at:<path>#<pr-str of the locator vector>` otherwise, the same IDs
   `node-id` (formerly of the graph adapter) has always produced. A term renders
   without prefix, unless its bare name would parse as another kind."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.kernel.base.err :as err]))

(def prefixes
  "Prefix string of every kind that carries one (a term needs none)."
  {:term "term:"
   :anchor "at:"
   :doc "doc:"
   :files "files:"
   :generated "generated:"
   :proposition "prop:"
   :relation "rel:"
   :view "view:"})

(def ^:private field-of
  "The single string field of every kind but `:anchor`."
  {:term :name :doc :path :files :pattern :generated :path
   :proposition :id :relation :name :view :name})

(def ^:private ns-term-re
  "Matches a namespaced term `ns:nombre` whose namespace obeys `^[a-z][a-z0-9-]*$`."
  #"^([a-z][a-z0-9-]*):(.+)$")

(def address-spaces
  "The two address spaces of sldb's grammar, by their reserved head."
  {"st" :struct "se" :semantic})

(def ^:private address-re
  "`[store:](st|se)/<body>`: group 1 the optional store, group 2 the space,
   group 3 the body."
  #"^(?:([a-z][a-z0-9-]*):)?(st|se)/(.*)$")

(defn- invalid
  "Raises `:ref/invalid` with message `msg` for input `x`."
  [msg x]
  (err/raise :ref/invalid msg {:ref x}))

(defn- non-blank
  "`s` when it is a non-blank string, else raises `:ref/invalid` for `whole`."
  [s whole what]
  (if (and (string? s) (not (str/blank? s)))
    s
    (invalid (str "reference " (pr-str whole) " has an empty " what) whole)))

(defn- parse-locator
  "Reads the EDN `text` of an anchor locator; must be a vector."
  [text whole]
  (let [v (err/rescue-any (fn [_] ::bad) (edn/read-string text))]
    (if (vector? v)
      v
      (invalid (str "reference " (pr-str whole) " has a locator that is not an EDN vector") whole))))

(defn- parse-anchor
  "`{:kind :anchor :path :locator}` from the text after `at:`. The locator
   starts at the first `#[`."
  [body whole]
  (let [i (str/index-of body "#[")]
    (if (nil? i)
      {:kind :anchor :path (non-blank body whole "path") :locator []}
      {:kind :anchor
       :path (non-blank (subs body 0 i) whole "path")
       :locator (parse-locator (subs body (inc i)) whole)})))

(defn- segment
  "`s` when it is a non-blank address segment without `/`, else raises."
  [s whole what]
  (let [s (non-blank s whole what)]
    (if (or (str/includes? s "/") (str/includes? s "#"))
      (invalid (str "reference " (pr-str whole) " has a " what " with `/` or `#`") whole)
      s)))

(defn- parse-semantic
  "`{:kind :semantic :tag t}` from the text after `se/`: a dotted tag whose
   segments are all non-blank."
  [body whole]
  (let [t (segment body whole "tag")]
    (when (some str/blank? (str/split t #"\." -1))
      (invalid (str "reference " (pr-str whole) " has a tag with an empty dotted segment") whole))
    {:kind :semantic :tag t}))

(defn- parse-struct
  "`{:kind :struct …}` from the text after `st/` (see the namespace table)."
  [body whole]
  (let [i (str/index-of body "#")
        path (if i (subs body 0 i) body)
        section (when i (non-blank (subs body (inc i)) whole "section"))
        [model second-seg & more :as segs] (str/split path #"/" -1)
        _ (doseq [x segs] (non-blank x whole "segment"))
        model (segment model whole "model")]
    (when (str/starts-with? model "@")
      (invalid (str "reference " (pr-str whole) " names a field where the model goes") whole))
    (cond
      (nil? second-seg)
      (if section
        (invalid (str "reference " (pr-str whole) " has a section without a document") whole)
        {:kind :struct :model model})

      (str/starts-with? second-seg "@")
      (if (or (seq more) section)
        (invalid (str "reference " (pr-str whole) " goes below a field of the schema") whole)
        {:kind :struct :model model :field-schema (non-blank (subs second-seg 1) whole "field")})

      (seq more)
      (if section
        (invalid (str "reference " (pr-str whole) " has a section below a field") whole)
        {:kind :struct :model model :doc second-seg :field-path (vec more)})

      :else
      (cond-> {:kind :struct :model model :doc second-seg}
        section (assoc :section section)))))

(defn address
  "The parsed structural or semantic address of `s` (`[store:]st/…`,
   `[store:]se/…`), or nil when `s` is not written in one of the two spaces.
   Raises `:ref/invalid` when it is, but breaks the grammar."
  [s]
  (when (string? s)
    (when-let [[_ store space body] (re-matches address-re s)]
      (when-not (and store (contains? (set (vals prefixes)) (str store ":")))
        (cond-> (if (= "se" space) (parse-semantic body s) (parse-struct body s))
          store (assoc :store store))))))

(defn- render-address
  "The canonical string of a `:struct` or `:semantic` map."
  [m]
  (let [store (some-> (:store m) (non-blank m "store"))
        body (if (= :semantic (:kind m))
               (str "se/" (:tag m))
               (let [{:keys [model field-schema doc field-path section]} m]
                 (str "st/" model
                      (cond field-schema (str "/@" field-schema)
                            doc (str "/" doc (apply str (map #(str "/" %) field-path))
                                     (when section (str "#" section)))))))
        s (str (when store (str store ":")) body)]
    (if (= (dissoc m :label) (address s))
      s
      (invalid (str "address map " (pr-str m) " is not canonical") m))))

(defn- prefixed
  "`[kind body]` when `s` starts with one of `prefixes`, else nil."
  [s]
  (some (fn [[k p]] (when (str/starts-with? s p) [k (subs s (count p))]))
        prefixes))

(defn parse
  "Parses the reference string `s` into `{:kind k …}` (see the namespace
   table). A string `<ns>:<name>` with `<ns>` matching `^[a-z][a-z0-9-]*$` not
   in `prefixes` parses as `{:kind :term :ns ns :name name}`; any other string
   without a known prefix is a bare term `{:kind :term :name s}`. Raises
   `:ref/invalid` on a blank string, an empty name or path, or a locator that
   is not an EDN vector."
  [s]
  (when-not (string? s)
    (invalid (str "a reference is a string, got " (pr-str s)) s))
  (non-blank s s "name")
  (if-let [[k body] (prefixed s)]
    (if (= :anchor k)
      (parse-anchor body s)
      {:kind k (field-of k) (non-blank body s (name (field-of k)))})
    (or (address s)
        (if-let [[_ ns-str nm-str] (re-matches ns-term-re s)]
          {:kind :term :ns ns-str :name (non-blank nm-str s "name")}
          {:kind :term :name s}))))

(defn render
  "Renders the reference map `m` (as `parse` returns it) to its canonical
   string; `(render (parse s))` is `s` for a canonical `s`. Raises
   `:ref/invalid` on an unknown kind or a missing field."
  [m]
  (let [k (:kind m)]
    (case k
      :anchor (let [p (non-blank (:path m) m "path")
                    loc (:locator m)]
                (if (seq loc)
                  (str "at:" p "#" (pr-str (vec loc)))
                  (str "at:" p)))
      (:struct :semantic) (render-address m)
      :term (let [n (non-blank (:name m) m "name")
                  ns-str (:ns m)]
              (if (some? ns-str)
                (str (non-blank ns-str m "namespace") ":" n)
                (if (or (prefixed n) (re-matches ns-term-re n) (re-matches address-re n))
                  (str "term:" n)
                  n)))
      (if-let [f (field-of k)]
        (str (prefixes k) (non-blank (get m f) m (name f)))
        (invalid (str "unknown reference kind " (pr-str k)) m)))))

(defn label
  "A short human label for the reference map `m`: the name, path or pattern;
   an anchor adds its locator; a proposition shows the first 10 characters of
   its id."
  [m]
  (case (:kind m)
    :anchor (if (seq (:locator m))
              (str (:path m) " " (pr-str (vec (:locator m))))
              (:path m))
    :proposition (let [id (str (:id m))] (subs id 0 (min 10 (count id))))
    (:struct :semantic) (render m)
    :term (if-let [ns-str (:ns m)]
            (str ns-str ":" (:name m))
            (str (:name m)))
    (str (get m (field-of (:kind m))))))

(defn term-ref
  "The reference map of the term named `n`: its address when `n` is written
   in one of the two spaces (`address`), else `{:kind :term :name n}`. A term
   node of the graph whose name is an address is that address."
  [n]
  (or (err/rescue-any (fn [_] nil) (address n))
      {:kind :term :name n}))

(defn endpoint-ref
  "The canonical reference string (`render`) of the normalized proposition
   endpoint `node`, nil for a literal. It is the only implementation:
   `node-id` and `kimun.kernel.anchoring.declared` use it,
   so a view never rebuilds it from JSON."
  [node]
  (when (map? node)
    (some-> (cond
              (contains? node :term) (term-ref (:term node))
              (contains? node :anchor) {:kind :anchor :path (get-in node [:anchor :path])
                                        :locator (vec (get-in node [:anchor :locator]))}
              (contains? node :files) {:kind :files :pattern (:files node)}
              (contains? node :generated) {:kind :generated :path (get-in node [:generated :path])}
              (contains? node :proposition) {:kind :proposition :id (:proposition node)}
              :else nil)
            render)))

(defn node-id
  "Maps a normalized proposition endpoint node to a stable graph node ID: its
   canonical reference string (`endpoint-ref`), `col:<ids>` for a collection
   vector, or `lit:<edn>` for a literal. A typed literal is
   `lit:\"<form>\"^^<datatype>` and a text with a language `lit:\"<text>\"@<tag>`
   (the RDF way of writing them), so the id does not depend on map key order."
  [node]
  (or (endpoint-ref node)
      (when (vector? node)
        (str "col:" (pr-str (mapv node-id node))))
      (when (and (map? node) (contains? node :literal))
        (str "lit:" (pr-str (:literal node))
             (if (contains? node :lang)
               (str "@" (:lang node))
               (str "^^" (:datatype node)))))
      (str "lit:" (pr-str node))))
