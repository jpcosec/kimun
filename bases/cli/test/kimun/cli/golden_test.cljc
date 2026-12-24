(ns kimun.cli.golden-test
  "Frozen CLI envelopes (test/fixtures/cli/s0/*.json): the JSON rendering of
   `version` and usage output, with volatile fields normalized."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [clojure.walk :as walk]
            [clojure.edn :as edn]
            [cheshire.core :as json]
            [kimun.service.in-process :as main]
            [kimun.command.interface :as command]
            [kimun.out.interface.out :as out]))

(def env {"USER" "golden"})

(def volatile-keys
  "Keys whose values vary per machine, checkout or run."
  #{:path :bb :git :actor :capabilities :head :revision})

(defn normalize
  "Replaces every value under a volatile key with \"<norm>\", recursively."
  [v]
  (walk/prewalk (fn [x]
                  (if (map? x)
                    (into {} (map (fn [[k v]] [k (if (contains? volatile-keys k) "<norm>" v)])) x)
                    x))
                v))

(defn- rendered [argv cwd]
  (let [{:keys [envelope]} (main/run argv env cwd)]
    (normalize (json/parse-string (out/emit envelope "json") true))))

(defn- fixture [name]
  (json/parse-string (slurp (str "test/fixtures/cli/s0/" name ".json")) true))

(deftest golden-version
  (is (= (fixture "version") (rendered ["--version"] (System/getProperty "user.dir")))))

(deftest golden-help-lists-active-groups
  (let [r (rendered ["--help"] (System/getProperty "user.dir"))
        usage (get-in r [:data :usage])]
    (is (true? (:ok r)))
    (is (str/includes? usage "stores health"))
    (is (str/includes? usage "declare read"))
    (is (not (str/includes? usage "stores init")))))

(deftest golden-command-list-and-help
  ;; the groups, the options and the whole --help, frozen before the commands left the base
  ;; (2026-12-24): moving them must not change one of the three
  (let [{:keys [groups options usage]} (edn/read-string (slurp "test/fixtures/cli/s0/commands.edn"))]
    (is (= groups (vec (sort (main/group-names)))))
    (is (= options (vec (sort (keys command/group-specs)))))
    (is (= usage (get-in (main/run ["--help"] env (System/getProperty "user.dir")) [:envelope :data :usage])))))
