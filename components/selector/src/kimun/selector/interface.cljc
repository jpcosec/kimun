(ns kimun.selector.interface
  "Public interface of the `selector` component: delegating wrappers over `kimun.selector.selector`, `kimun.selector.selector-cst`, `kimun.selector.capture`; callers require only this namespace."
  (:require [kimun.selector.selector :as selector]
            [kimun.selector.selector-cst :as selector-cst]
            [kimun.selector.capture :as capture]))

(defn extract-selector "Delegates to `kimun.selector.selector/extract-selector`; see the component interface." [& args] (apply selector/extract-selector args))

(defn extract-located "Delegates to `kimun.selector.selector/extract-located`; see the component interface." [& args] (apply selector/extract-located args))

(defn cst-step? "Delegates to `kimun.selector.selector-cst/cst-step?`; see the component interface." [& args] (apply selector-cst/cst-step? args))

(defn capture-selector "Delegates to `kimun.selector.capture/capture-selector`; see the component interface." [& args] (apply capture/capture-selector args))
