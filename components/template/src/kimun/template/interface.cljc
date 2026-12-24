(ns kimun.template.interface
  "Public interface of the `template` component: delegating wrappers over `kimun.template.marker`, `kimun.template.recipe`, `kimun.template.descriptor`, `kimun.template.compile`, `kimun.template.edit`; callers require only this namespace."
  (:require [kimun.template.marker :as marker]
            [kimun.template.recipe :as recipe]
            [kimun.template.descriptor :as descriptor]
            [kimun.template.compile :as compile]
            [kimun.template.edit :as edit]))

(def pattern "Delegates to `kimun.template.marker/pattern`; see the component interface." marker/pattern)

(defn parse "Delegates to `kimun.template.marker/parse`; see the component interface." [& args] (apply marker/parse args))

(defn data? "Delegates to `kimun.template.marker/data?`; see the component interface." [& args] (apply marker/data? args))

(defn optional? "Delegates to `kimun.template.marker/optional?`; see the component interface." [& args] (apply marker/optional? args))

(defn trait? "Delegates to `kimun.template.marker/trait?`; see the component interface." [& args] (apply marker/trait? args))

(defn table-columns "Delegates to `kimun.template.marker/table-columns`; see the component interface." [& args] (apply marker/table-columns args))

(defn text-pattern "Delegates to `kimun.template.marker/text-pattern`; see the component interface." [& args] (apply marker/text-pattern args))

(defn recipes "Delegates to `kimun.template.recipe/recipes`; see the component interface." [& args] (apply recipe/recipes args))

(defn data-fields "Delegates to `kimun.template.recipe/data-fields`; see the component interface." [& args] (apply recipe/data-fields args))

(defn validate! "Delegates to `kimun.template.descriptor/validate!`; see the component interface." [& args] (apply descriptor/validate! args))

(defn finalize "Delegates to `kimun.template.descriptor/finalize`; see the component interface." [& args] (apply descriptor/finalize args))

(defn type-valid? "Delegates to `kimun.template.descriptor/type-valid?`; see the component interface." [& args] (apply descriptor/type-valid? args))

(defn template->spec16 "Delegates to `kimun.template.compile/template->spec16`; see the component interface." [& args] (apply compile/template->spec16 args))

(defn add-field "Delegates to `kimun.template.edit/add-field`; see the component interface." [& args] (apply edit/add-field args))

(defn remove-field "Delegates to `kimun.template.edit/remove-field`; see the component interface." [& args] (apply edit/remove-field args))

(defn set-template "Delegates to `kimun.template.edit/set-template`; see the component interface." [& args] (apply edit/set-template args))

(defn rev-fields "Delegates to `kimun.template.edit/rev-fields`; see the component interface." [& args] (apply edit/rev-fields args))
