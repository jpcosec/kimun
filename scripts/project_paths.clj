;; The source paths of a Polylith project, joined as a classpath: what its deps.edn includes with
;; :local/root. Babashka carries the libraries, so this is all `bb` needs to run or pack it.
;;   bb scripts/project_paths.clj kimun
(ns project-paths
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]))

(defn- read-deps [dir]
  (edn/read-string (slurp (str (fs/path dir "deps.edn")))))

(defn paths
  "Source directories of project `project`, relative to the repo root."
  [project]
  (let [dir (fs/path "projects" project)]
    (vec (for [{:local/keys [root]} (vals (:deps (read-deps dir)))
               :when root
               :let [lib (fs/normalize (fs/path dir root))]
               p (:paths (read-deps lib))]
           (str (fs/normalize (fs/path lib p)))))))

(when (= *file* (System/getProperty "babashka.file"))
  (println (str/join ":" (paths (first *command-line-args*)))))
