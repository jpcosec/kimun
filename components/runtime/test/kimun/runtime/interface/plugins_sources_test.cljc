(ns kimun.runtime.interface.plugins-sources-test
  "The public `ops` interface exposes `project-sources` (consumers that vendor kimun
   open and reload the project session with it and must not require `kimun.runtime.plugins`)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is]]
            [kimun.runtime.interface.plugins :as plugins]
            [kimun.runtime.plugins :as impl]))

(deftest project-sources-is-public-and-delegates
  (let [dir (fs/create-temp-dir)]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "app.clj")) "(ns app \"App.\")\n")
      (let [srcs (plugins/project-sources (str dir))]
        (is (= (impl/project-sources (str dir)) srcs))
        (is (= ["kimun/app.clj"] (mapv :file srcs))))
      (finally (fs/delete-tree dir)))))
