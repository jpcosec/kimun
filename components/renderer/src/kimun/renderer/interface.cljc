(ns kimun.renderer.interface
  "Public interface of the `renderer` component: delegating wrappers over `kimun.renderer.render`, `kimun.renderer.segments`, `kimun.renderer.validate`, `kimun.renderer.payload`; callers require only this namespace."
  (:require [kimun.renderer.render :as render]
            [kimun.renderer.segments :as segments]
            [kimun.renderer.validate :as validate]
            [kimun.renderer.payload :as payload]))

(defn render "Delegates to `kimun.renderer.render/render`; see the component interface." [& args] (apply render/render args))

(defn render-template "Delegates to `kimun.renderer.render/render-template`; see the component interface." [& args] (apply render/render-template args))

(defn segment-tree "Delegates to `kimun.renderer.segments/segment-tree`; see the component interface." [& args] (apply segments/segment-tree args))

(defn segments "Delegates to `kimun.renderer.segments/segments`; see the component interface." [& args] (apply segments/segments args))

(defn extract-segments "Delegates to `kimun.renderer.segments/extract-segments`; see the component interface." [& args] (apply segments/extract-segments args))

(defn document-segments "Delegates to `kimun.renderer.segments/document-segments`; see the component interface." [& args] (apply segments/document-segments args))

(defn sections "Delegates to `kimun.renderer.segments/sections`; see the component interface." [& args] (apply segments/sections args))

(defn field-lines "Delegates to `kimun.renderer.segments/field-lines`; see the component interface." [& args] (apply segments/field-lines args))

(defn field-owners "Delegates to `kimun.renderer.segments/field-owners`; see the component interface." [& args] (apply segments/field-owners args))

(defn fields-of-section "Delegates to `kimun.renderer.segments/fields-of-section`; see the component interface." [& args] (apply segments/fields-of-section args))

(defn validate "Delegates to `kimun.renderer.validate/validate`; see the component interface." [& args] (apply validate/validate args))

(defn read-file "Delegates to `kimun.renderer.payload/read-file`; see the component interface." [& args] (apply payload/read-file args))
