(ns kimun.selector.interface
  "Public interface of the `selector` component: delegating wrappers over `kimun.selector.selector`, `kimun.selector.selector-cst`; callers require only this namespace."
  (:require [kimun.selector.selector :as selector]
            [kimun.selector.selector-cst :as selector-cst]))

(defn extract-selector "Delegates to `kimun.selector.selector/extract-selector`; see the component interface." [& args] (apply selector/extract-selector args))

(defn cst-step? "Delegates to `kimun.selector.selector-cst/cst-step?`; see the component interface." [& args] (apply selector-cst/cst-step? args))
