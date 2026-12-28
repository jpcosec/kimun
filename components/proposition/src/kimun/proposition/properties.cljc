(ns kimun.proposition.properties
  "A context is the properties a series of statements share (JP, 2026-12-29;
   docs/v2/06-superficies-y-cli.md, «Indexar un hecho»). A property of a statement is either
   one it BRINGS by how it was said, read from its own fields (its context of origin, how it
   arrived, the reader, where it was declared, the source and the language of the source),
   or one somebody WROTE about it: one more statement whose A is that statement (or the name
   of a context), with its own author and place. Pure, and it never interprets the name of
   a relation: which relation says what is the project's to choose. Nothing here says
   whether a statement holds. The one place that reads some of them when kimun judges is
   `kimun.proposition.validity`: the four that say until when a statement counts."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]))

(def ^:private languages
  "The language a source is written in, by the ending of its file."
  {"md" "Markdown" "markdown" "Markdown" "yaml" "YAML" "yml" "YAML" "json" "JSON" "edn" "EDN"
   "toml" "TOML" "xml" "XML" "html" "HTML" "htm" "HTML" "csv" "CSV" "txt" "plain text" "pdf" "PDF"
   "ttl" "Turtle" "trig" "TriG" "nt" "N-Triples" "rdf" "RDF/XML" "owl" "RDF/XML" "jsonld" "JSON-LD"
   "scxml" "SCXML" "sql" "SQL" "sh" "Shell" "clj" "Clojure" "cljc" "Clojure" "cljs" "ClojureScript"
   "py" "Python" "js" "JavaScript" "mjs" "JavaScript" "jsx" "JavaScript" "ts" "TypeScript"
   "tsx" "TypeScript" "java" "Java" "rs" "Rust" "go" "Go" "rb" "Ruby" "c" "C" "h" "C" "cpp" "C++"})

(defn source-language
  "The language the source at `path` is written in, deduced from the ending of its file and
   from nothing else: `{:language s :from \".md\"}`. An ending kimun has no name for is its
   own language (`.zzz`); a file without ending has none (nil)."
  [path]
  (when-let [[_ ext] (re-find #"\.([A-Za-z0-9]+)$" (str/replace (str path) #"^.*/" ""))]
    (let [from (str "." (str/lower-case ext))]
      {:language (get languages (str/lower-case ext) from) :from from})))

(def brought-names
  "The names of the properties a statement brings, as `spec` and `sharing` take them. The
   last one, the publication since which it is said, is not in the statement: the database
   of the project answers it, so `brought` does not give it and `sharing` leaves it to
   whoever has that database."
  ["context" "how" "by" "reader" "declared-at" "source" "source-language" "said-since"])

(defn value-text
  "The value `node` of a property as the text it is written and compared with: the name of
   a term, the path of a part of a file, the id of a statement, the text of a literal."
  [node]
  (cond
    (string? node) node
    (keyword? node) (name node)
    (not (map? node)) (str node)
    (contains? node :term) (str (:term node))
    (contains? node :proposition) (str (:proposition node))
    (contains? node :anchor) (str (get-in node [:anchor :path]))
    (contains? node :files) (str (:files node))
    (contains? node :generated) (str (get-in node [:generated :path]))
    (contains? node :literal) (str (:literal node))
    :else (pr-str node)))

(defn brought
  "The properties statement `p` brings by how it was said, read from its fields and written
   by nobody: `[{:property name :value text …}]`, in the order of `brought-names`. `context`
   is its context of origin; `how` the way kimun knows it; `reader` each reader that read it
   (the declaration file and line of its `(reading …)`) and `by` who signed it when it was
   declared; `declared-at` each declaration file, with its `:lines`; `source` each file it
   was read from, and `source-language` the language of each (`source-language`, with
   `:from` the ending it was deduced from)."
  [p]
  (let [places (cons (assoc (:at p) :how (:how p) :by (:by p)) (:also-at p))
        readers (distinct (keep #(second (re-matches #"reading (.+)" (str (:by %)))) places))
        signed (distinct (remove #(or (nil? %) (re-matches #"reading .+" (str %))) (map :by places)))
        sources (distinct (keep :path (or (seq (:sources p)) (when (:source p) [(:source p)]))))
        langs (distinct (keep source-language sources))]
    (vec (concat
          (when (:context p) [{:property "context" :value (str (:context p))}])
          (when (:how p) [{:property "how" :value (name (:how p))}])
          (map #(hash-map :property "by" :value (str %)) signed)
          (map #(hash-map :property "reader" :value %) readers)
          (for [[file ps] (group-by :file (filter :file places))]
            {:property "declared-at" :value file :lines (vec (keep :line ps))})
          (map #(hash-map :property "source" :value %) sources)
          (map #(hash-map :property "source-language" :value (:language %) :from (:from %)) langs)))))

(defn- written-row [p]
  (array-map :property (str (:r p)) :value (value-text (:b p)) :node (:b p) :by (:by p)
             :declared-at (select-keys (:at p) [:file :line]) :context (:context p) :id (:id p)))

(defn properties
  "Every property of what `target` names among the statements `props`: `{:proposition id}`,
   a statement, or `{:term name}`, a name such as that of a context. `{:brought [row]
   :written [row] :shortened [row]}` and, of a name some statement was written under,
   `:origin {:statements n :files [declaration file]}`: it is their context of origin.
   `:brought` is `brought` of the statement (none for a name, or for a statement nobody says
   now). `:written` is one row per statement whose A is the target, in the order they were
   said: `{:property relation :value text :node b :by author-or-nil :declared-at {:file
   :line} :context c :id id}`; `:by` nil is a form nobody signed. A statement that has the
   target as B is not a property of it (so the ones that join it to its sources are left
   out). `:shortened` are the rows, each with `:given`, of the statements whose A is the
   START of the id of the statement asked for: in a declaration file an id goes whole, so
   they name another statement, nobody's, and are told apart instead of counted."
  [props target]
  (let [id (:proposition target)
        record (when id (first (filter #(= id (:id %)) props)))
        about? (fn [p] (if id (= id (get-in p [:a :proposition])) (= (:term target) (get-in p [:a :term]))))
        short (fn [p] (let [g (get-in p [:a :proposition])]
                        (when (and id (string? g) (< 5 (count g) (count id)) (str/starts-with? id g)) g)))
        under (when-not id (filter #(= (:term target) (:context %)) props))]
    (cond-> {:brought (if record (brought record) [])
             :written (mapv written-row (filter about? props))
             :shortened (vec (for [p props :let [g (short p)] :when g] (assoc (written-row p) :given g)))}
      (seq under) (assoc :origin {:statements (count under)
                                  :files (vec (sort (distinct (keep #(get-in % [:at :file]) under))))}))))

(defn spec
  "The property `text` names, `NAME=VALUE`: `{:property name :value text}`. NAME is one of
   `brought-names` or a relation, which has a `/` (`vocab.dcterms/subject`); anything else
   is `:cli/usage`."
  [text]
  (let [[_ k v] (re-matches #"(?s)([^=]+)=(.+)" (str text))
        bad (fn [why] (err/raise :cli/usage
                                 (str "`" text "` is not a property: " why ". A property is NAME=VALUE, NAME one of "
                                      (str/join ", " brought-names) " or a relation (vocab.dcterms/subject=documentacion)")
                                 {:group "declare" :subcommand "sharing" :given (str text)}))]
    (cond
      (not k) (bad "it has no NAME=VALUE")
      (not (or (str/includes? k "/") (some #{k} brought-names))) (bad (str "`" k "` is neither a relation nor a property a statement brings"))
      :else {:property k :value v})))

(defn- has?
  "Whether the pairs `have` (`#{[name value]}`) hold the property `{:property :value}`: a
   statement is named by its id or the start of it, and a declaration by its file or file:line."
  [have {:keys [property value]}]
  (or (contains? have [property value])
      (and (< 5 (count value))
           (some (fn [[k v]] (and (= k property) (re-matches #"[0-9a-f]{64}" v) (str/starts-with? v value))) have))))

(defn sharing
  "The statements of `props` that have EVERY property of `specs` (`spec`), brought or
   written about them: `{:properties [spec] :results [proposition]}`, in the order of
   `props`. A relation is named as the answers show it; one a vocabulary kimun brings may
   leave out `vocab.` (`dcterms/subject`), and `:properties` answers the name it was read
   as. A statement is its id or the start of it; `declared-at` takes the file, or
   file:line. Only what is written about the statement itself counts: what is said of the
   name of its context is not carried to it."
  [props specs]
  (let [relations (into #{} (map (comp str :r)) props)
        specs (mapv (fn [{:keys [property] :as s}]
                      (if (and (not (contains? relations property)) (contains? relations (str "vocab." property)))
                        (assoc s :property (str "vocab." property))
                        s))
                    specs)
        written (reduce (fn [m p] (if-let [id (get-in p [:a :proposition])]
                                    (update m id (fnil conj #{}) [(str (:r p)) (value-text (:b p))])
                                    m))
                        {} props)
        pairs (fn [p] (into (get written (:id p) #{})
                            (mapcat (fn [{:keys [property value lines]}]
                                      (cons [property value] (map #(vector property (str value ":" %)) lines))))
                            (brought p)))]
    {:properties specs
     :results (vec (if (seq specs) (filter #(let [have (pairs %)] (every? (partial has? have) specs)) props) []))}))
