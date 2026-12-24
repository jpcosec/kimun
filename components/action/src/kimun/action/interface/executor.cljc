(ns kimun.action.interface.executor
  "Who runs the code of a hook."
  (:require [kimun.action.executor :as impl]))

(def Executor "Delegates to `kimun.action.executor/Executor`; see the component interface." impl/Executor)
