(ns kimun.renderer.interface
  "Public interface of the `renderer` component: delegating wrappers over `kimun.renderer.render`, `kimun.renderer.validate`; callers require only this namespace."
  (:require [kimun.renderer.render :as render]
            [kimun.renderer.validate :as validate]))

(defn render "Delegates to `kimun.renderer.render/render`; see the component interface." [& args] (apply render/render args))

(defn render-template "Delegates to `kimun.renderer.render/render-template`; see the component interface." [& args] (apply render/render-template args))

(defn validate "Delegates to `kimun.renderer.validate/validate`; see the component interface." [& args] (apply validate/validate args))
