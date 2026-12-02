(ns kimun.ops.pkg
  "Ring 3 package creation and verification operations (`pkg new` / `pkg-new!`),
   writing per-ring package skeletons safely inside the project root and
   verifying the resulting manifest graph with `kimun.lib.pkg.resolver`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.base.err :as err]
            [kimun.lib.declare.authoring :as authoring]
            [kimun.lib.pkg.resolver :as resolver]
            [kimun.lib.pkg.scaffold :as scaffold]))

(defn create-package!
  "Generates and writes a new package conforming to Ring `1..4` under `root`.
   Defaults target directory to `kimun/packages/<ns>/<name>` (or `:dir` inside
   `root`), writes `pkg.edn`, source, and contract test, then runs
   `resolver/check-project` on `root`. Raises `:pkg/exists` if target `pkg.edn`
   already exists unless `:force? true`."
  [root {:keys [ring id dir prefix iri quarantine? retire-when force?]}]
  (let [built (scaffold/scaffold-files {:ring ring
                                        :id id
                                        :prefix prefix
                                        :iri iri
                                        :quarantine? quarantine?
                                        :retire-when retire-when})
        sym (:id built)
        default-rel (str "kimun/packages/" (namespace sym) "/" (name sym))
        {:keys [abs rel]} (authoring/safe-project-path root (or dir default-rel) {:must-exist? false})
        manifest-file (fs/path abs "pkg.edn")]
    (when (and (not force?) (fs/exists? manifest-file))
      (err/raise :pkg/exists
                 (str "package already exists at " rel "/pkg.edn")
                 {:dir rel :id (str sym)}))
    (doseq [[sub-rel content] (sort-by key (:files built))]
      (let [dst (fs/path abs sub-rel)]
        (fs/create-dirs (fs/parent dst))
        (spit (str dst) content)))
    (let [written (vec (sort (map #(str rel "/" %) (keys (:files built)))))
          check (resolver/check-project (str root))]
      {:ok (:ok check)
       :id (str sym)
       :ring (:ring built)
       :dir rel
       :files written
       :check check})))
