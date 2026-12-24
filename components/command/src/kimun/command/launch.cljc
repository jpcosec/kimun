(ns kimun.command.launch
  "How this process starts another kimun process: the same runtime (JVM or
   Babashka), the same classpath, another main namespace."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]))

(defn- babashka?
  "True when this process runs on Babashka."
  []
  (some? (System/getProperty "babashka.version")))

(defn- current-executable
  "Path of the executable running this process, else `fallback`."
  [fallback]
  (let [cmd (.. (java.lang.ProcessHandle/current) info command (orElse nil))]
    (if (and cmd (fs/executable? cmd)) cmd fallback)))

(defn command
  "The command vector that runs `-main` of `main-ns` with `args` in a new
   process. On Babashka, `:config? true` prefers the `bb.edn` this process was
   started with over its classpath."
  ([main-ns args] (command main-ns args {}))
  ([main-ns args {:keys [config?]}]
   (let [cp (System/getProperty "java.class.path")
         cfg (System/getProperty "babashka.config")]
     (into (if (babashka?)
             (into [(current-executable "bb")]
                   (if (and config? (not (str/blank? cfg)) (fs/regular-file? cfg))
                     ["--config" cfg]
                     ["-cp" cp]))
             [(current-executable "java") "-cp" cp "clojure.main"])
           (concat ["-m" (str main-ns)] args)))))
