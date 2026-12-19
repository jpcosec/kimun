(ns kimun.brick-manifest-test
  "Golden parity, L2/L3/L4 negative gates, D2 interface check, and degraded-mode
   boot tests for `brick.edn` manifests (`T2`)."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.pkg.interface.brick :as brick]))

(load-file "scripts/check_rings.clj")

(deftest all-brick-manifests-valid-and-golden-parity-test
  (let [bricks (brick/discover-bricks ["components" "bases" "pods" "adapters"])]
    (is (>= (count bricks) 42))
    (doseq [{:keys [path manifest]} bricks]
      (let [res (brick/validate-brick manifest)]
        (is (true? (:ok? res)) (str path " invalid: " (pr-str (:errors res))))))
    (testing "L2/L4 isolation passes across real manifests"
      (is (= [] (brick/check-brick-isolation bricks))))
    (testing "golden parity with check_rings tables"
      (doseq [{:keys [manifest]} (brick/discover-bricks ["components"])
              :let [cname (name (:id manifest))
                    layer (:layer manifest)
                    pfx (case layer
                          :kernel (get check-rings/kernel-component-prefixes cname)
                          :lib (get check-rings/component-prefixes cname)
                          :ops (str "kimun." cname ".")
                          :face (str "kimun." cname "."))
                    expected-ext (vec (sort (get check-rings/external-libs pfx #{})))]]
        (is (= expected-ext (:external-libs manifest))
            (str "external-libs drift in brick.edn for " cname))))
    (testing "D2: zero mixed flat + sub-interface bricks"
      (is (= [] (vec (check-rings/check-mixed-interfaces
                      (filter fs/directory? (fs/list-dir "components")))))))))

(deftest negative-l2-l3-l4-gates-test
  (testing "L2 ring monotonicity violation caught"
    (let [errs (brick/check-brick-isolation
                [{:path "a/brick.edn" :manifest {:id 'kimun/a :ring 0 :optional? false :requires ['kimun/b]}}
                 {:path "b/brick.edn" :manifest {:id 'kimun/b :ring 3 :optional? false :requires []}}])]
      (is (some #(str/includes? % "L2") errs))))

  (testing "L4 core brick cannot require optional brick"
    (let [errs (brick/check-brick-isolation
                [{:path "core/brick.edn" :manifest {:id 'kimun/core :ring 0 :optional? false :requires ['kimun/opt]}}
                 {:path "opt/brick.edn" :manifest {:id 'kimun/opt :ring 0 :optional? true :requires []}}])]
      (is (some #(str/includes? % "L4") errs))))

  (testing "L3 missing ontology term fails check-ontology-terms"
    (let [errs (check-rings/check-ontology-terms
                [{:id 'demo/base :provides {:ontologies [:demo/Foo]} :requires {}}
                 {:id 'demo/app :provides {} :requires {'demo/base "1"} :uses-terms [:demo/Foo :demo/Missing]}])]
      (is (= 1 (count errs)))
      (is (str/includes? (first errs) "Missing")))))

(deftest degraded-mode-without-optional-backends-test
  (let [res @(process/process
              {:out :string :err :string :continue true
               :extra-env {"KIMUN_POD" "/nonexistent/pod-kimun-treesitter"
                           "KIMUN_EMBEDDINGS" "0"}}
              "bb" "-e"
              (str "(require '[kimun.ports.interface.treesitter :as ts] "
                   "'[kimun.ports.interface.default :as host] "
                   "'[kimun.specir-core.interface :as specir]) "
                   "(let [d (specir/compile-spec host/host [{:op :brick :name 'x :doc \"ok\"}])] "
                   "(println :avail (ts/available?) :ok (:ok? (specir/check-spec d))))"))]
    (is (= 0 (:exit res)) (:err res))
    (is (str/includes? (:out res) ":ok true"))))
