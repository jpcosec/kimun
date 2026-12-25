(ns kimun.pdf.interface.extract
  "Public interface of the `pdf` component: delegating wrappers over
   `kimun.pdf.extract` for the vars used outside the component; callers
   require only this namespace."
  (:require [kimun.pdf.extract :as impl]))

(defn available? "Delegates to `kimun.pdf.extract/available?`; see the component interface." [& args] (apply impl/available? args))

(defn blocks "Delegates to `kimun.pdf.extract/blocks`; see the component interface." [& args] (apply impl/blocks args))
