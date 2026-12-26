(ns kimun.http.models-fields-test
  "Projection-backed HTTP routes: `/schema`, `/graph`, `/lint`, `/fields`,
   `/extract`, `/render`, `/ast`, and `/save` against a real server."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.http.routes :as routes]
            [kimun.http.support :refer [req run with-server]]))

(def ^:private decls
  "(ns app.proj
  \"Projection test fixture.\"
  {:iri \"urn:kimun:test:app:\" :how :declared :by \"test\"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.sh :as sh]))

(relation isa \"Binds file to class.\" {:kind :object})
(relation setup \"Setup section.\" {:kind :datatype})

(rdf/type app.proj/SimpleClass rdfs/Class)
(rdf/type app.proj/GuideClass rdfs/Class)

(sh/NodeShape app.proj/SimpleShape
  {sh/targetClass app.proj/SimpleClass
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})

(sh/NodeShape app.proj/GuideShape
  {sh/targetClass app.proj/GuideClass
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path app.proj/setup sh/maxCount 1 sh/datatype xsd/string}]})

(def-projection SimpleBook
  \"Simple book projection.\"
  {:class app.proj/SimpleClass
   :shape app.proj/SimpleShape
   :template \"# ⸢rev•title⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}}})

(def-projection BookWithSetup
  \"Guide book projection.\"
  {:class app.proj/GuideClass
   :shape app.proj/GuideShape
   :template \"# ⸢rev•title⸥\\n\\n## Setup\\n\\n⸢optrev•setup⸥\\n\"
   :fields {dcterms/title {:key \"title\" :placement :title}
            app.proj/setup {:key \"setup\" :placement :section :title \"Setup\"}}})

(isa (files \"book.md\") app.proj/SimpleClass)
(isa (files \"guide.md\") app.proj/GuideClass)
")

(defn- write! [proj name text]
  (spit (str proj "/" name) text)
  name)

(defn- chapter-setup [proj]
  (fs/create-dirs (str proj "/kimun"))
  (write! proj "kimun/models.clj" decls)
  (write! proj "book.md" "# My Book\n")
  (write! proj "guide.md" "# My Book\n\n## Setup\n\nSet it up.\n"))

(defn- get-json [base path]
  (let [r (req :get (str base path))] [(:status r) (:json r)]))

(defn- post-json [base path body]
  (let [r (req :post (str base path) body)] [(:status r) (:json r)]))

(deftest schema-graph-and-lint-endpoints
  (with-server chapter-setup
    (fn [base _]
      (let [[st sc] (get-json base "/schema")]
        (is (= 200 st))
        (is (= #{"SimpleBook" "BookWithSetup"} (set (map :model (get-in sc [:data :models]))))))
      (let [[st gr] (get-json base "/graph")]
        (is (= 200 st))
        (is (= #{"book.md" "guide.md"} (set (map :path (get-in gr [:data :documents]))))))
      (let [[st lint] (get-json base "/lint")]
        (is (= 200 st))
        (is (= 0 (get-in lint [:data :count])))))))

(deftest fields-list-and-single-path
  (with-server chapter-setup
    (fn [base _]
      (let [[st body] (get-json base "/fields?doc=book.md")]
        (is (= 200 st))
        (is (= {:doc "book.md" :projection "SimpleBook" :model "SimpleBook" :fields {"title" "My Book"}}
               (update-in (:data body) [:fields] (fn [m] (into {} (map (fn [[k v]] [(name k) v])) m))))))
      (let [[st body] (get-json base "/fields?doc=book.md&path=title")]
        (is (= 200 st))
        (is (= "My Book" (get-in body [:data :value]))))
      (let [[st body] (get-json base "/fields?doc=book.md&path=missing")]
        (is (= 404 st))
        (is (false? (:ok body)))))))

(deftest ast-exposes-payload-and-sections
  (with-server chapter-setup
    (fn [base _]
      (let [[st body] (get-json base "/ast?doc=guide.md")
            d (:data body)]
        (is (= 200 st))
        (is (= ["guide.md" "BookWithSetup"] ((juxt :name :model) d)))
        (is (= "Set it up." (get-in d [:payload :setup])))
        (is (some #(= "Setup" (:title %)) (get-in d [:sections :sections])))))))

(deftest extract-render-and-save
  (with-server chapter-setup
    (fn [base _]
      (let [[st body] (get-json base "/extract?doc=book.md")]
        (is (= 200 st))
        (is (= {:title "My Book"} (get-in body [:data :payload]))))
      (let [[st body] (get-json base "/render?doc=book.md")]
        (is (= 200 st))
        (is (= "# My Book" (str/trimr (get-in body [:data :markdown])))))
      (let [[st body] (get-json base "/render?model=SimpleBook")]
        (is (= 200 st))
        (is (= "# ⸢rev•title⸥" (str/trimr (get-in body [:data :template])))))
      (let [[_ graph] (get-json base "/graph")
            seen (some #(when (= "book.md" (:path %)) (:version %)) (get-in graph [:data :documents]))
            [st sv] (post-json base "/save" {:doc "book.md" :payload {:title "Updated Book"} :expected seen})]
        (is (= 200 st) (pr-str sv))
        (is (= ["book.md"] (get-in sv [:data :saved])))
        (is (= "Updated Book" (get-in (get-json base "/extract?doc=book.md") [1 :data :payload :title])))))))

(deftest reader-routes-validate-params
  (with-server chapter-setup
    (fn [base _]
      (let [[st body] (get-json base "/fields")]
        (is (= 400 st))
        (is (str/includes? (get-in body [:error :message]) "doc")))
      (doseq [path ["/ast?doc=ghost.md" "/render?doc=ghost.md" "/extract?doc=ghost.md"]]
        (let [[st body] (get-json base path)]
          (is (= 404 st) path)
          (is (false? (:ok body)) path))))))

(deftest every-route-is-in-the-docs
  ;; `docs/v2/06 §4` is the only map of `serve`. It names routes literally or by a brace family
  ;; (`/api/graph/{node,edges-from,…}`); both count as naming the route. A route the doc never
  ;; names is a surface nobody can find.
  (let [doc (slurp "docs/v2/06-superficies-y-cli.md")
        paths (sort (distinct (map :path routes/routes)))
        covered? (fn [p]
                   (or (str/includes? doc p)
                       (let [i (str/last-index-of p "/")
                             prefix (subs p 0 (inc i))
                             last-seg (subs p (inc i))
                             re (re-pattern (str (java.util.regex.Pattern/quote prefix) "\\{([^}]*)\\}"))]
                         (boolean (some (fn [[_ g]] (some #{last-seg} (map str/trim (str/split g #","))))
                                        (re-seq re doc))))))]
    (is (seq paths))
    (is (= [] (vec (sort (remove covered? paths))))
        "routes `docs/v2/06 §4` does not name")))
