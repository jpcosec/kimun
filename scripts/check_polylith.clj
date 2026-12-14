#!/usr/bin/env bb
;; Checks the Polylith view declared in workspace.edn (docs/v2/19-polylith.md):
;; every brick is an existing package (its pkg.edn exists and parses, its
;; interface/entry file exists), brick requires name existing bricks (never a
;; base) and never a higher ring, and every base assembly file exists.
;; Exit 0 and a summary line when clean; exit 1 listing findings otherwise.
(ns check-polylith
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]))

(defn- name-str
  "Normalizes a brick name (symbol, keyword or string) to its `ns/name` string."
  [x]
  (cond
    (symbol? x) (str x)
    (keyword? x) (if-let [ns (namespace x)] (str ns "/" (name x)) (name x))
    (string? x) x
    :else (str x)))

(defn- read-edn-file
  "Reads the EDN at `path`; returns `{:ok value}` or `{:error message}`."
  [path]
  (try
    {:ok (edn/read-string (slurp (str path)))}
    (catch Exception e
      {:error (or (.getMessage e) (str e))})))

(defn- resolve-entry
  "The existing entry file for `entry` (from a package manifest): relative to the
   package implementation directory, the repo root, or `resources/` (bundled
   vocab packages keep their entry under resources)."
  [root impl entry]
  (let [candidates [(fs/path root impl entry)
                    (fs/path root entry)
                    (fs/path root "resources" entry)]]
    (first (filter fs/regular-file? candidates))))

(defn- check-brick
  "Findings for one brick `b` of workspace.edn."
  [root b brick-by-name base-names]
  (let [nm (:name b)
        n (name-str nm)
        own-ring (:ring b)
        impl (:implementation b)
        manifest-path (when (and (string? impl) (not (str/blank? impl)))
                        (fs/path root impl "pkg.edn"))
        manifest-res (when manifest-path
                       (if (fs/regular-file? manifest-path)
                         (read-edn-file manifest-path)
                         {:error (str "missing pkg.edn at " (str manifest-path))}))
        manifest (when (:ok manifest-res) (:ok manifest-res))]
    (concat
     (when-not (and (symbol? nm) (not (str/blank? n)))
       [(str "brick " (pr-str nm) ": :name must be a non-blank symbol")])
     (when-not (and (string? impl) (fs/directory? (fs/path root (or impl ""))))
       [(str "brick " n ": implementation directory missing: " (pr-str impl))])
     (when-let [err (:error manifest-res)]
       [(str "brick " n ": pkg.edn missing or unparseable: " err)])
     (when (and manifest (not (map? manifest)))
       [(str "brick " n ": pkg.edn is not a map: " (pr-str manifest))])
     (when (and (string? (:interface b))
                (not (fs/regular-file? (fs/path root (:interface b)))))
       [(str "brick " n ": interface/entry file missing: " (:interface b))])
     (when-not (and (string? (:interface b)) (not (str/blank? (:interface b))))
       [(str "brick " n ": :interface must be a path to its entry file")])
     (when-not (number? own-ring)
       [(str "brick " n ": :ring must be a number, got " (pr-str own-ring))])
     (when (and manifest (map? manifest))
       (concat
        (when (and (:id manifest) (not= (name-str (:id manifest)) n))
          [(str "brick " n ": pkg.edn :id is " (pr-str (:id manifest)) " (workspace says " n ")")])
        (when (and (number? (:ring manifest)) (not= (:ring manifest) own-ring))
          [(str "brick " n ": ring mismatch: workspace " (pr-str own-ring)
                ", pkg.edn " (pr-str (:ring manifest)))])
        (when (and (string? (:entry manifest))
                   (not (resolve-entry root impl (:entry manifest))))
          [(str "brick " n ": pkg.edn :entry file missing: " (:entry manifest))])
        (let [m-reqs (set (map (comp name-str key) (:requires manifest)))
              w-reqs (set (map (comp name-str key) (:requires b)))]
          (when (not= m-reqs w-reqs)
            [(str "brick " n ": :requires differs from pkg.edn: workspace "
                  (pr-str (sort w-reqs)) ", pkg.edn " (pr-str (sort m-reqs)))]))))
     (let [reqs (:requires b)]
       (if-not (map? reqs)
         [(str "brick " n ": :requires must be a map of brick -> version")]
         (mapcat
          (fn [[dep _version]]
            (let [dn (name-str dep)
                  dep-brick (get brick-by-name dn)]
              (cond
                (contains? base-names dn)
                [(str "brick " n " requires base " dn ": a brick cannot depend on a base")]

                (nil? dep-brick)
                [(str "brick " n " requires unknown brick " dn)]

                (and (number? own-ring) (number? (:ring dep-brick))
                     (> (:ring dep-brick) own-ring))
                [(str "brick " n " (Ring " own-ring ") requires " dn
                      " (Ring " (:ring dep-brick) "): ring violation")]

                :else nil)))
          (sort-by (comp name-str key) reqs)))))))

(defn- check-base
  "Findings for one base `b` of workspace.edn."
  [root b brick-names seen-bases]
  (let [nm (:name b)
        n (name-str nm)
        asm (:assembly b)]
    (concat
     (when-not (and (symbol? nm) (not (str/blank? n)))
       [(str "base " (pr-str nm) ": :name must be a non-blank symbol")])
     (when (contains? seen-bases n)
       [(str "base " n ": duplicate base name")])
     (when (contains? brick-names n)
       [(str "base " n ": name collides with a brick")])
     (when-not (and (string? asm) (fs/regular-file? (fs/path root asm)))
       [(str "base " n ": assembly file missing: " (pr-str asm))]))))

(defn check-workspace
  "Checks the workspace declared at `root`; returns `{:bricks n :bases m :findings [...]}`."
  [root]
  (let [ws-path (fs/path root "workspace.edn")
        res (if (fs/regular-file? ws-path)
              (read-edn-file ws-path)
              {:error (str "no workspace.edn at " ws-path)})]
    (if-let [err (:error res)]
      {:bricks 0 :bases 0 :findings [(str "workspace: " err)]}
      (let [ws (:ok res)]
        (if-not (map? ws)
          {:bricks 0 :bases 0 :findings ["workspace: workspace.edn must be a map"]}
          (let [bricks (:bricks ws)
                bases (:bases ws)
                bricks (if (sequential? bricks) (vec bricks) [])
                bases (if (sequential? bases) (vec bases) [])
                brick-by-name (into {}
                                    (map (fn [b] [(name-str (:name b)) b]))
                                    bricks)
                brick-names (set (keys brick-by-name))
                base-names (set (map (comp name-str :name) bases))
                dup-findings (for [[n c] (frequencies (map (comp name-str :name) bricks))
                                   :when (> c 1)]
                               (str "brick " n ": duplicate brick name (" c ")"))
                shape-findings (concat
                                (when-not (sequential? (:bricks ws))
                                  ["workspace: :bricks must be a vector"])
                                (when-not (sequential? (:bases ws))
                                  ["workspace: :bases must be a vector"]))
                brick-findings (mapcat #(check-brick root % brick-by-name base-names) bricks)
                base-findings (loop [bs bases seen #{} acc []]
                                (if-let [b (first bs)]
                                  (recur (rest bs)
                                         (conj seen (name-str (:name b)))
                                         (into acc (check-base root b brick-names seen)))
                                  acc))
                findings (vec (concat shape-findings dup-findings brick-findings base-findings))]
            {:bricks (count bricks) :bases (count bases) :findings findings}))))))

(defn -main [& args]
  (let [root (or (first args) ".")
        {:keys [bricks bases findings]} (check-workspace root)]
    (if (seq findings)
      (do
        (doseq [f findings] (println "POLYLITH:" f))
        (println (count findings) "violation(s) in" bricks "bricks and" bases "bases")
        (System/exit 1))
      (println "polylith ok:" bricks "bricks," bases "bases (workspace.edn)"))))

(when (= *file* (System/getProperty "babashka.file")) (apply -main *command-line-args*))
