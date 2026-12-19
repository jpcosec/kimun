(ns kimun.pkg.brick
  "Shared reader and validator for `brick.edn` manifests (code, bases, pods,
   and runtime adapters, `D1`) complementing `pkg.edn` (ontologies/data)."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [kimun.base.interface.schema :as schema]))

(def brick-schema
  "Declarative EDN schema (`D8`) for every `brick.edn` manifest."
  [:map {:closed? true}
   [:id :symbol]
   [:kind [:enum :component :base :pod :adapter]]
   [:layer [:enum :kernel :lib :ops :face :runtime-adapter]]
   [:ring [:enum 0 1 2 3 4]]
   [:optional? :boolean]
   [:implements [:vector :symbol]]
   [:provides [:vector :any]]
   [:requires [:vector :any]]
   [:external-libs [:vector :string]]
   [:fallback [:maybe :keyword]]])

(defn read-brick
  "Reads and parses a `brick.edn` manifest from `path`."
  [path]
  (edn/read-string (slurp (str path))))

(defn validate-brick
  "Validates a parsed `brick.edn` manifest map, returning `{:ok? bool :errors [...]}`."
  [manifest]
  (schema/validate brick-schema manifest))

(defn discover-bricks
  "Discovers and parses all `brick.edn` manifests under `roots`."
  [roots]
  (->> roots
       (filter fs/exists?)
       (mapcat #(fs/glob % "*/brick.edn"))
       distinct
       sort
       (mapv (fn [p] {:path (str p) :manifest (read-brick p)}))))

(defn check-brick-isolation
  "Validates Rule L4 (optional isolation) and ring monotonicity over `bricks`
   (`[{:path :manifest}]`). Returns a vector of violation strings."
  [bricks]
  (let [by-id (into {} (map (fn [{:keys [manifest]}] [(:id manifest) manifest]) bricks))]
    (vec
     (for [{:keys [path manifest]} bricks
           dep (:requires manifest)
           :let [dep-id (if (symbol? dep) dep (symbol "kimun" (str dep)))
                 dep-m (get by-id dep-id)]
           :when dep-m
           msg (cond-> []
                 (> (:ring dep-m) (:ring manifest))
                 (conj (str path " (" (:id manifest) "): ring violation (L2): ring "
                            (:ring manifest) " cannot require " dep-id " (ring " (:ring dep-m) ")"))
                 (and (= 0 (:ring manifest))
                      (false? (:optional? manifest))
                      (true? (:optional? dep-m)))
                 (conj (str path " (" (:id manifest) "): optional isolation violation (L4): core brick cannot require optional " dep-id)))]
       msg))))
