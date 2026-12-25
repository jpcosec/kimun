(ns kimun.kernel.interface.merkle
  "Public interface of the `kernel` component sub-namespace `merkle`: delegating wrappers over `kimun.kernel.merkle` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.kernel.merkle :as impl]))

(defn build-tree "Delegates to `kimun.kernel.merkle/build-tree`; see the component interface." [& args] (apply impl/build-tree args))

(defn diff-trees "Delegates to `kimun.kernel.merkle/diff-trees`; see the component interface." [& args] (apply impl/diff-trees args))
