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
  "`models list`: every `(def-projection …)` of the project, by name, with its class, its shape,
   the fields it reads and how many documents it links, reads and cannot read."
  [args _opts {:keys [cwd]}]
  (when (seq args)
    (cli-args/usage! "models" "list" "`models list` takes no arguments" {:args (vec args)}))
  (let [[ps] (ops-stores/eval-ro cwd '(vec (projections)))
        [counts] (ops-stores/eval-ro cwd '(->> (projection-report) :per-projection))
        by-name (into {} (map (juxt (comp str :projection) identity) counts))
        rows (->> ps
                  (map (fn [p]
                         (let [c (get by-name (str (:name p)))]
                           (cond-> (summary-of p)
                             c (assoc :documents (:files c) :read (:read c) :unreadable (:unreadable c))))))
                  (sort-by (comp str :name)) vec)]
    (out/ok "models list"
            {:data {:count (count rows) :models rows}})))

(defn show-cmd
  "`models show NAME`: the rules of projection NAME — class, shape, its template, its fields and
   what a round trip may not keep — or `models/unknown` (1) when the project declares none
   with that name."
  [args _opts {:keys [cwd]}]
  (let [name (first args)
        _ (when (next args)
            (cli-args/usage! "models" "show" "`models show` takes exactly one model name"
                             {:args (vec args)}))
        _ (when-not (and (string? name) (not (str/blank? (str/trim name))))
            (cli-args/usage! "models" "show" "`models show` needs the projection name" {:args (vec args)}))
        name (str/trim name)
        [ps] (ops-stores/eval-ro cwd '(vec (projections)))
        names (mapv (comp str :name) ps)
        found (first (filter #(= name (str (:name %))) ps))]
    (if-not found
      (out/failure :models/unknown
                   (str "the project declares no projection named " (pr-str name))
                   {:projection name :known (vec (sort names))} 1)
      (let [[rules] (ops-stores/eval-ro cwd (list 'projection-rules name))]
        (out/ok "models show"
                {:data (assoc rules :template (get-in found [:spec :template]))})))))

(defn check-cmd
  "`models check [NAME]`: reads the documents the declared models link and says whether each one
   round-trips (`projection-report`). A document whose extraction or render loses something is
   `models/roundtrip` (3); a shape violation is `models/shape` (3). `NAME` limits it to one model."
  [args _opts {:keys [cwd]}]
  (let [name (first args)
        _ (when (next args)
            (cli-args/usage! "models" "check" "`models check` takes at most one model name"
                             {:args (vec args)}))
        _ (when (some? name)
            (when (str/blank? (str/trim name))
              (cli-args/usage! "models" "check" "`models check` takes at most one model name" {:args (vec args)})))
        name (when (some? name) (str/trim name))
        rep (if name
              (let [[names] (ops-stores/eval-ro cwd '(vec (map (fn [p] (get p :name)) (projections))))]
                (if (some #{name} names)
                  (first (ops-stores/eval-ro cwd (list 'projection-report name)))
                  (out/failure :models/unknown
                               (str "the project declares no projection named " (pr-str name))
                               {:projection name :known (vec (sort (map str names)))} 1)))
              (first (ops-stores/eval-ro cwd '(projection-report))))
        ;; A document that only loses what its model declares as `:lost` (YAML comments, style) is
        ;; not a failure: it is a warning. One that could not be read or written is.
        broken (vec (filter :error (:roundtrips rep)))
        inexact (vec (remove :exact? (:roundtrips rep)))
        violations (vec (:violations rep))
        data (cond-> {:read (:read rep)
                     :files (:files rep)
                     :findings (vec (:findings rep))
                     :roundtrips (:roundtrips rep)
                     :violations violations}
               name (assoc :model name))]
    (cond
      (and (map? rep) (false? (:ok rep))) rep
      (seq (:findings rep))
      (out/failure :models/unreadable
                   (str (count (:findings rep)) " document(s) cannot be read under their model")
                   data 3)
      (seq violations)
      (out/failure :models/shape
                   (str (count violations) " shape violation(s) in the documents of the declared models")
                   data 3)
      (seq broken)
      (out/failure :models/roundtrip
                   (str (count broken) " document(s) cannot be read or written under their model")
                   data 3)
      :else
      (out/ok "models check"
              {:data (assoc data :exact (- (count (:roundtrips rep)) (count inexact)))
               :warnings (mapv (fn [rt] {:path (:path rt) :losses (:losses rt)}) inexact)}))))

(defn dispatch
  "Runs subcommand `sub` of `models` (`list` or `show`)."
  [sub args opts ctx]
  (case sub
    "list" (list-cmd (vec args) opts ctx)
    "show" (show-cmd (vec args) opts ctx)
    "check" (check-cmd (vec args) opts ctx)
    (out/failure :cli/usage
                 (str (if sub (str "unknown subcommand `models " sub "`") "missing subcommand for `models`")
                      "; expected one of: check, list, show")
                 {:group "models" :subcommand sub :known ["check" "list" "show"]}
                 6)))
