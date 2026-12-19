(ns kimun.pkg.interface.what-if
  "Public interface of `pkg` sub-namespace `what-if`: delegating wrapper over
   `kimun.pkg.what-if/what-if` (`T8`)."
  (:require [kimun.pkg.what-if :as impl]))

(defn what-if "Delegates to `kimun.pkg.what-if/what-if`." [& args] (apply impl/what-if args))
