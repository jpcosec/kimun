(ns kimun.package-contract.interface
  "Public interface of the `package-contract` component: executable contracts and conformance
   verifiers for package Rings 1-4 and the Ring 0 service ports."
  (:require [kimun.package-contract.core :as impl]))

(def DerivedEngine "Delegates to `kimun.package-contract.core/DerivedEngine`; see the component interface." impl/DerivedEngine)

(defn verify "Delegates to `kimun.package-contract.core/verify`; see the component interface." [& args] (apply impl/verify args))

(defn verify-ring2-engine "Delegates to `kimun.package-contract.core/verify-ring2-engine`; see the component interface." [& args] (apply impl/verify-ring2-engine args))

(defn make-datalog-engine "Delegates to `kimun.package-contract.core/make-datalog-engine`; see the component interface. Used by scaffold-generated code." [& args] (apply impl/make-datalog-engine args))

(defn make-datalevin-engine "Delegates to `kimun.package-contract.core/make-datalevin-engine`; see the component interface." [& args] (apply impl/make-datalevin-engine args))

(defn ring3-envelope "Delegates to `kimun.package-contract.core/ring3-envelope`; see the component interface. Used by scaffold-generated code." [& args] (apply impl/ring3-envelope args))

(defn verify-ring1-package "Delegates to `kimun.package-contract.core/verify-ring1-package`; see the component interface. Used by scaffold-generated code." [& args] (apply impl/verify-ring1-package args))

(defn verify-ring3-projection "Delegates to `kimun.package-contract.core/verify-ring3-projection`; see the component interface. Used by scaffold-generated code." [& args] (apply impl/verify-ring3-projection args))

(defn verify-ring4-face "Delegates to `kimun.package-contract.core/verify-ring4-face`; see the component interface. Used by scaffold-generated code." [& args] (apply impl/verify-ring4-face args))

(defn sync! "Delegates to `kimun.package-contract.core/sync!` (DerivedEngine protocol method); see the component interface. Used by the multiprocess session fixture." [& args] (apply impl/sync! args))

(defn check-parser-port-contract "Delegates to `kimun.package-contract.core/check-parser-port-contract`; see the component interface." [& args] (apply impl/check-parser-port-contract args))

(defn check-workspace-io-contract "Delegates to `kimun.package-contract.core/check-workspace-io-contract`; see the component interface." [& args] (apply impl/check-workspace-io-contract args))

(defn check-language-reader-contract "Delegates to `kimun.package-contract.core/check-language-reader-contract`; see the component interface." [& args] (apply impl/check-language-reader-contract args))

(defn check-capability-provider-contract "Delegates to `kimun.package-contract.core/check-capability-provider-contract`; see the component interface." [& args] (apply impl/check-capability-provider-contract args))
