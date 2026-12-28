(ns kimun.declaration-files.interface.declaration-files
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.declaration-files.backing :as backing]
            [kimun.declaration-files.core :as impl]))

(defn about-backed "Delegates to `kimun.declaration-files.backing/about`; see the component interface." [& args] (apply backing/about args))

(defn sharing "Delegates to `kimun.declaration-files.backing/sharing`; see the component interface." [& args] (apply backing/sharing args))

(defn without "Delegates to `kimun.declaration-files.backing/without`; see the component interface." [& args] (apply backing/without args))

(defn about "Delegates to `kimun.declaration-files.core/about`; see the component interface." [& args] (apply impl/about args))

(defn add-form! "Delegates to `kimun.declaration-files.core/add-form!`; see the component interface." [& args] (apply impl/add-form! args))

(defn anchors "Delegates to `kimun.declaration-files.core/anchors`; see the component interface." [& args] (apply impl/anchors args))

(defn generate! "Delegates to `kimun.declaration-files.core/generate!`; see the component interface." [& args] (apply impl/generate! args))

(defn members "Delegates to `kimun.declaration-files.core/members`; see the component interface." [& args] (apply impl/members args))

(defn preview "Delegates to `kimun.declaration-files.core/preview`; see the component interface." [& args] (apply impl/preview args))

(defn read-files "Delegates to `kimun.declaration-files.core/read-files`; see the component interface." [& args] (apply impl/read-files args))

(defn remove-form! "Delegates to `kimun.declaration-files.core/remove-form!`; see the component interface." [& args] (apply impl/remove-form! args))

(defn terms "Delegates to `kimun.declaration-files.core/terms`; see the component interface." [& args] (apply impl/terms args))

(defn anchors-about "Delegates to `kimun.declaration-files.core/anchors-about`; see the component interface." [& args] (apply impl/anchors-about args))
