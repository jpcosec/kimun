;; Which tests Babashka runs (`bb test` and `ON=bb scripts/test_jvm.sh`); the JVM runs them all.
;; Babashka only carries the CLI client, so its tests are the ones of the bricks of projects/cli,
;; plus the ones of projects/kimun that start a bb script, as long as nothing they require, directly
;; or through other namespaces of this repo, lives in a brick the client does not carry.
(ns test-selection
  (:require [babashka.fs :as fs]
            [clojure.string :as str]))

(load-file "scripts/project_paths.clj")

(def test-support
  "Bricks the tests may use besides the ones of the project."
  #{"components/test-util"})

(defn- file->ns [file]
  (-> (second (re-find #"(?:^|/)(?:src|test)/(.*)\.cljc?$" file))
      (str/replace "_" "-") (str/replace "/" ".") symbol))

(defn- brick [file]
  (re-find #"^(?:bases|components|projects)/[^/]+" file))

(defn- ns-requires
  "The namespaces the `ns` form of `file` requires."
  [file]
  (with-open [in (java.io.PushbackReader. (java.io.StringReader. (slurp file)))]
    (let [form (read {:read-cond :allow :eof nil} in)]
      (for [clause (when (seq? form) (filter seq? form))
            :when (= :require (first clause))
            spec (rest clause)]
        (if (symbol? spec) spec (first spec))))))

(defn- repo-files
  "Every source and test file of the repo, by namespace."
  []
  (into {} (for [dir ["components" "bases" "projects"]
                 path (fs/glob dir "*/{src,test}/**.{clj,cljc}")
                 :let [file (str/replace (str path) "\\" "/")]]
             [(file->ns file) file])))

(defn test-files
  "Every test file of the repo."
  []
  (->> (vals (repo-files))
       (filter #(re-find #"/test/.*_test\.cljc$" %))
       sort))

(defn- reached-bricks
  "The bricks of `file` and of everything it requires, followed through this repo."
  [files file]
  (loop [[f & more] [file] seen #{}]
    (cond
      (nil? f) (set (map brick seen))
      (seen f) (recur more seen)
      :else (recur (into (vec more) (keep files (ns-requires f))) (conj seen f)))))

(defn- starts-bb-script? [file]
  (let [text (slurp file)]
    (boolean (and (re-find #"scripts/[\w-]+\.clj" text) (str/includes? text "\"bb\"")))))

(defn test-nses
  "The test namespaces of `runtime`, sorted: `:jvm` all of them, `:bb` the client's."
  [runtime]
  (let [files (repo-files)
        client (set (keep brick ((resolve 'project-paths/paths) "cli")))
        allowed (into client (concat test-support ["projects/kimun"]))
        bb? (fn [file]
              (and (or (client (brick file))
                       (and (= "projects/kimun" (brick file)) (starts-bb-script? file)))
                   (every? allowed (reached-bricks files file))))]
    (->> (test-files)
         (filter (if (= :bb runtime) bb? any?))
         (map file->ns)
         sort)))
