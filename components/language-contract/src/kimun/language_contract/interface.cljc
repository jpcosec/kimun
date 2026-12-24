(ns kimun.language-contract.interface
  "What a language must hold to be read into addressable parts, and the errors of its readers."
  (:require [kimun.language-contract.core :as impl]))

(defn accepting "Delegates to `kimun.language-contract.core/accepting`; see the component interface." [& args] (apply impl/accepting args))

(defn bad-locator "Delegates to `kimun.language-contract.core/bad-locator`; see the component interface." [& args] (apply impl/bad-locator args))

(defn check-all "Delegates to `kimun.language-contract.core/check-all`; see the component interface." [& args] (apply impl/check-all args))

(defn malformed "Delegates to `kimun.language-contract.core/malformed`; see the component interface." [& args] (apply impl/malformed args))

(defn unaccepted-reader "Delegates to `kimun.language-contract.core/unaccepted-reader`; see the component interface." [& args] (apply impl/unaccepted-reader args))
