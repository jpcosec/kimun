(ns kimun.sdk.core
  "What a group of SDK functions is and how the groups become the functions of a
   session. A group is `{:name :catalog :fns}`: `:catalog` its help entries and
   `:fns` a function of the session context that answers `{name function}`. The
   context is `{:root :session-box :allow-writes? :reload-fn :contributors
   :cache-opts :external-roots}`. Every group lives with the component that owns
   its operations; the caller says which ones it offers."
  (:require [kimun.kernel.interface.err :as err]))

(def ^:private own-catalog
  [{:name "sdk-catalog"
    :signature "(sdk-catalog)"
    :category "meta"
    :read-only true
    :doc "Return structured metadata for all Kernel REPL and SDK S-expression forms."
    :example "(sdk-catalog)"}])

(defn- check-unique!
  "Raises `:sdk/duplicate-name` when `names` repeats one."
  [names]
  (when-let [dup (some (fn [[n c]] (when (< 1 c) n)) (frequencies names))]
    (err/raise :sdk/duplicate-name (str "two SDK groups offer `" dup "`") {:name (str dup)})))

(defn catalog
  "The help entries of `sdk-catalog` itself and of `groups`."
  [groups]
  (let [entries (into own-catalog (mapcat :catalog) groups)]
    (check-unique! (map :name entries))
    entries))

(defn compose
  "The function a session takes to build its SDK from `groups`: given the session
   context it answers the symbol -> function map of every group, plus
   `sdk-catalog`, which lists `repl-entries` (the forms of the REPL) and the
   catalog of `groups` only. A repeated name raises `:sdk/duplicate-name`."
  [groups repl-entries]
  (let [entries (catalog groups)]
    (fn [ctx]
      (let [maps (cons {'sdk-catalog (fn [] {:repl repl-entries :sdk entries})}
                       (map (fn [g] ((:fns g) ctx)) groups))]
        (check-unique! (mapcat keys maps))
        (into {} maps)))))
