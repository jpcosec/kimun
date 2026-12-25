(ns kimun.arch-test
  "The interface rule of `bb arch` (scripts/check_arch.clj) as a process: a definition that
   nothing outside its brick names fails."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.test-util.interface :as ktu]))

(def repo (System/getProperty "user.dir"))
(def script (str (fs/path repo "scripts" "check_arch.clj")))

(defn- arch-of
  "Result of the interface rule over a temporary root holding `files` (`{relative-path source}`)."
  [files]
  (let [root (ktu/temp-dir "kimun-arch-")]
    (doseq [[rel source] files
            :let [file (fs/path root rel)]]
      (fs/create-dirs (fs/parent file))
      (spit (str file) source))
    (p/shell {:out :string :err :string :continue true :dir repo} "bb" script "interfaces" root)))

(def ^:private used
  {"components/yaml/src/kimun/yaml/interface.cljc"
   "(ns kimun.yaml.interface)\n(defn parts [] 1)\n(defn generated [] 2)\n"
   "components/code/src/kimun/code/core.cljc"
   (str "(ns kimun.code.core (:require [kimun.yaml.interface :as yaml]))\n"
        "(defn f [] (yaml/parts))\n"
        ;; generated code, assembled from pieces
        "(def template (str \"(:require [kimun.yaml.interface :as y])\" \"(y/generated)\"))\n")})

(deftest an-interface-used-outside-its-brick-passes
  (let [{:keys [exit out err]} (arch-of used)]
    (is (= 0 exit) (str out err))))

(deftest a-surplus-interface-definition-fails-naming-brick-and-definition
  (let [surplus (-> used
                    (update "components/yaml/src/kimun/yaml/interface.cljc" str "(defn surplus [] 3)\n")
                    ;; the test of the brick itself is not a use
                    (assoc "components/yaml/test/kimun/yaml/x_test.cljc"
                           "(ns kimun.yaml.x-test (:require [kimun.yaml.interface :as yaml]))\n(yaml/surplus)\n"))
        {:keys [exit out]} (arch-of surplus)]
    (is (= 1 exit) out)
    (is (str/includes? out "brick `yaml`: interface definition kimun.yaml.interface/surplus") out)
    (is (str/includes? out "1 architecture violation(s)") out)))
