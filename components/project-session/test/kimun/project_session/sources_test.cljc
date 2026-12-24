(ns kimun.project-session.sources-test
  "The public `ops` interface exposes `project-sources` (consumers that vendor kimun
   open and reload the project session with it and must not require `kimun.project-session.core`)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.project-session.core :as project-session]
            [kimun.project-session.core :as impl]))

(deftest project-sources-is-public-and-delegates
  (let [dir (fs/create-temp-dir)]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "app.clj")) "(ns app \"App.\")\n")
      (let [srcs (project-session/project-sources (str dir))]
        (is (= (impl/project-sources (str dir)) srcs))
        (is (= ["kimun/app.clj"] (mapv :file srcs))))
      (finally (fs/delete-tree dir)))))
