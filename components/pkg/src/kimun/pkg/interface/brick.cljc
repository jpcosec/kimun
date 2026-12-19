(ns kimun.pkg.interface.brick
  "Public interface of `pkg` sub-namespace `brick`: delegating wrappers over
   `kimun.pkg.brick` for `brick.edn` manifests (`D1`, `L2`, `L4`)."
  (:require [kimun.pkg.brick :as impl]))

(def brick-schema "Delegates to `kimun.pkg.brick/brick-schema`." impl/brick-schema)
(defn read-brick "Delegates to `kimun.pkg.brick/read-brick`." [& args] (apply impl/read-brick args))
(defn validate-brick "Delegates to `kimun.pkg.brick/validate-brick`." [& args] (apply impl/validate-brick args))
(defn discover-bricks "Delegates to `kimun.pkg.brick/discover-bricks`." [& args] (apply impl/discover-bricks args))
(defn check-brick-isolation "Delegates to `kimun.pkg.brick/check-brick-isolation`." [& args] (apply impl/check-brick-isolation args))
