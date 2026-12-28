(ns kimun.out.interface.report
  "Public interface of the `out` component sub-namespace `report`: the answers of `declare about`, `declare without` and `publications` as a text that is read, delegating to `kimun.out.report`; callers require only this namespace."
  (:require [kimun.out.report :as impl]))

(def lines-counted "How the lines of a backing are counted (`kimun.out.report/lines-counted`)." impl/lines-counted)

(def anchor-lines-counted "How the lines of an anchor are counted (`kimun.out.report/anchor-lines-counted`)." impl/anchor-lines-counted)

(defn with "Delegates to `kimun.out.report/with`; see the component interface." [& args] (apply impl/with args))

(defn reported "Delegates to `kimun.out.report/reported`; see the component interface." [& args] (apply impl/reported args))

(defn short-id "Delegates to `kimun.out.report/short-id`; see the component interface." [& args] (apply impl/short-id args))

(defn about "Delegates to `kimun.out.report/about`; see the component interface." [& args] (apply impl/about args))

(defn sharing "Delegates to `kimun.out.report/sharing`; see the component interface." [& args] (apply impl/sharing args))

(defn without "Delegates to `kimun.out.report/without`; see the component interface." [& args] (apply impl/without args))

(defn publications-list "Delegates to `kimun.out.report/publications-list`; see the component interface." [& args] (apply impl/publications-list args))

(defn publication-show "Delegates to `kimun.out.report/publication-show`; see the component interface." [& args] (apply impl/publication-show args))

(defn publication-diff "Delegates to `kimun.out.report/publication-diff`; see the component interface." [& args] (apply impl/publication-diff args))
