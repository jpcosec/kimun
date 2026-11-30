(ns kimun.kernel.base.envelope-test
  "Pure result envelopes in Ring 0 (`kimun.kernel.base.envelope`, docs/v2/06 §1)
   and delegation from `kimun.face.cli.out`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.out :as out]
            [kimun.kernel.base.envelope :as env]))

(deftest type-name-normalizes-keywords-and-strings
  (is (= "store/error" (env/type-name :store/error)))
  (is (= "usage" (env/type-name :usage)))
  (is (= "serve/no-runner" (env/type-name "serve/no-runner"))))

(deftest ok-builds-standard-success-envelope
  (testing "full extra map preserves fields and coerces warnings to a vector"
    (is (= {:ok true
            :command "stores check"
            :store {:name "p" :path "/tmp/p/.kimun"}
            :revision "rev-1"
            :data {:trees 2}
            :warnings [{:type "w" :message "note"}]}
           (env/ok "stores check" {:store {:name "p" :path "/tmp/p/.kimun"}
                                   :revision "rev-1"
                                   :data {:trees 2}
                                   :warnings '({:type "w" :message "note"})}))))
  (testing "minimal/nil extra defaults store, revision, data to nil and warnings to []"
    (is (= {:ok true
            :command "help"
            :store nil
            :revision nil
            :data nil
            :warnings []}
           (env/ok "help" nil)))))

(deftest failure-builds-standard-error-envelope
  (is (= {:ok false
          :error {:type "cli/no-store" :message "missing store" :data {:path "/x"}}
          :exit 5}
         (env/failure :cli/no-store "missing store" {:path "/x"} 5)))
  (is (= {:ok false
          :error {:type "custom/err" :message "boom" :data {}}
          :exit 3}
         (env/failure "custom/err" "boom" nil 3))))

(deftest exit-code-extracts-envelope-exit-status
  (is (= 0 (env/exit-code (env/ok "version" {:data {:version "2"}}))))
  (is (= 4 (env/exit-code (env/failure :store/stale "stale" {} 4))))
  (is (= 70 (env/exit-code {:ok false :error {:type "x" :message "m" :data {}}}))))

(deftest cli-out-delegates-to-kernel-envelope
  (is (= (env/type-name :serve/no-runner) (out/type-name :serve/no-runner)))
  (is (= (env/ok "stores show" {:data {:a 1}}) (out/ok "stores show" {:data {:a 1}})))
  (is (= (env/failure :cli/usage "bad" {:k 1} 6) (out/failure :cli/usage "bad" {:k 1} 6)))
  (is (= 6 (out/exit-code (out/failure :cli/usage "bad" {} 6)))))
