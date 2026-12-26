(ns kimun.versioned-write.interface.write
  "Public interface of the `versioned-write` component sub-namespace `write`: delegating wrappers over `kimun.versioned-write.write` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.versioned-write.write :as impl]))

(defn content-hash "Delegates to `kimun.versioned-write.write/content-hash`; see the component interface." [& args] (apply impl/content-hash args))

(defn file-hash "Delegates to `kimun.versioned-write.write/file-hash`; see the component interface." [& args] (apply impl/file-hash args))

(defn save! "Delegates to `kimun.versioned-write.write/save!`; see the component interface." [& args] (apply impl/save! args))

(defn save-many! "Delegates to `kimun.versioned-write.write/save-many!`; see the component interface." [& args] (apply impl/save-many! args))

(defn with-write-lock! "Delegates to `kimun.versioned-write.write/with-write-lock!`; see the component interface." [& args] (apply impl/with-write-lock! args))

(defn check-expected-hash! "Delegates to `kimun.versioned-write.write/check-expected-hash!`; see the component interface." [& args] (apply impl/check-expected-hash! args))

(defn lock-path "Delegates to `kimun.versioned-write.write/lock-path`; see the component interface." [& args] (apply impl/lock-path args))

(defn real-target "Delegates to `kimun.versioned-write.write/real-target`; see the component interface." [& args] (apply impl/real-target args))

(defn entry-path "Delegates to `kimun.versioned-write.write/entry-path`; see the component interface." [& args] (apply impl/entry-path args))

(def absent "See `kimun.versioned-write.write/absent`." impl/absent)

(defn watching-changes "Delegates to `kimun.versioned-write.write/watching-changes`; see the component interface." [& args] (apply impl/watching-changes args))
