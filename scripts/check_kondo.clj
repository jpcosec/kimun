#!/usr/bin/env bb
;; Standalone clj-kondo gate (Rule L8, T1c).
;; Runs `clj-kondo --lint components bases` when installed on PATH.
;; When clj-kondo is absent, validates `.clj-kondo/config.edn` structure and
;; exits 0 with a `[skip]` notice (or exit 2 when `--strict` is passed).
(ns check-kondo
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]))

(defn- validate-config!
  "Verifies `.clj-kondo/config.edn` exists and declares `:lint-as` mappings."
  []
  (let [p ".clj-kondo/config.edn"]
    (when-not (fs/exists? p)
      (println "kondo (L8): missing" p)
      (System/exit 1))
    (let [cfg (edn/read-string (slurp p))]
      (when-not (and (map? cfg) (map? (:lint-as cfg)) (seq (:lint-as cfg)))
        (println "kondo (L8): invalid" p "(expected map with non-empty :lint-as)")
        (System/exit 1))
      (count (:lint-as cfg)))))

(defn -main [& args]
  (let [strict? (boolean (some #{"--strict"} args))
        n-hooks (validate-config!)]
    (if-let [bin (some-> (fs/which "clj-kondo") str)]
      (let [res @(process/process {:out :inherit :err :inherit :continue true}
                                  bin "--lint" "components" "bases")]
        (System/exit (:exit res)))
      (do
        (println (str "kondo (L8) [skip]: clj-kondo binary not installed; config valid ("
                      n-hooks " :lint-as entries). Install: https://github.com/clj-kondo/clj-kondo#installation"))
        (System/exit (if strict? 2 0))))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
