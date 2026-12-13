(ns kimun.face.cli.commands.models
  "The `kimun models` command group: `list` (the projections a project declares) and
   `show NAME` (the rules of one: class, shape, template and the fields it reads).
   Read-only, over the declarations of the project in `kimun/*.clj`."
  (:require [clojure.string :as str]
            [kimun.face.cli.args :as cli-args]
            [kimun.face.cli.out :as out]
            [kimun.ops.stores :as ops-stores]))

(defn- summary-of
  "What `models list` says of projection `p`: its name, class and shape, and the fields its
   spec declares."
  [p]
  (let [spec (:spec p)]
    {:name (:name p)
     :class (get spec :class)
     :shape (get spec :shape)
     :fields (vec (sort (map (comp name :key val) (get spec :fields))))}))

(defn list-cmd
  "`models list`: every `(def-projection …)` of the project, by name, with its class, its shape
   and the fields it reads."
  [args _opts {:keys [cwd]}]
  (when (seq args)
    (cli-args/usage! "models" "list" "`models list` takes no arguments" {:args (vec args)}))
  (let [[ps] (ops-stores/eval-ro cwd '(vec (projections)))
        rows (->> ps (map summary-of) (sort-by (comp str :name)) vec)]
    (out/ok "models list"
            {:data {:count (count rows) :models rows}})))

(defn show-cmd
  "`models show NAME`: the rules of projection NAME — class, shape, template, its fields and
   what a round trip may not keep — or `models/unknown` (1) when the project declares none
   with that name."
  [args _opts {:keys [cwd]}]
  (let [name (first args)
        _ (when-not (and (string? name) (not (str/blank? (str/trim name))))
            (cli-args/usage! "models" "show" "`models show` needs the projection name" {:args (vec args)}))
        name (str/trim name)
        [names] (ops-stores/eval-ro cwd '(vec (map (fn [p] (get p :name)) (projections))))]
    (if-not (some #{name} names)
      (out/failure :models/unknown
                   (str "the project declares no projection named " (pr-str name))
                   {:projection name :known (vec (sort (map str names)))} 1)
      (let [[rules] (ops-stores/eval-ro cwd (list 'projection-rules name))]
        (out/ok "models show" {:data rules})))))

(defn dispatch
  "Runs subcommand `sub` of `models` (`list` or `show`)."
  [sub args opts ctx]
  (case sub
    "list" (list-cmd (vec args) opts ctx)
    "show" (show-cmd (vec args) opts ctx)
    (out/failure :cli/usage
                 (str (if sub (str "unknown subcommand `models " sub "`") "missing subcommand for `models`")
                      "; expected one of: list, show")
                 {:group "models" :subcommand sub :known ["list" "show"]}
                 6)))
