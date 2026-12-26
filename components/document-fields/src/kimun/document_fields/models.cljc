(ns kimun.document-fields.models
  "The projections a project declares: listing them, reading their rules, editing the
   `:fields` map of their declaration as text (validated, else rolled back) and classifying
   whether their documents round-trip."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.journal.interface.journal :as activity]
            [kimun.project-session.interface :as project-session]))

(defn- summary-of
  "What `models list` says of projection `p`: its name, class and shape, and the fields its
   spec declares."
  [p]
  (let [spec (:spec p)]
    {:name (:name p)
     :class (get spec :class)
     :shape (get spec :shape)
     :fields (vec (sort (map (comp name :key val) (get spec :fields))))}))

(defn- projections
  "The `def-projection` entries of the project at `cwd`."
  [sdk cwd]
  (first (project-session/eval-ro sdk cwd '(vec (projections)))))

(defn- named
  "The projection of `ps` named `model`, or nil."
  [ps model]
  (first (filter #(= model (str (:name %))) ps)))

(defn- unknown
  "The answer for a model the project does not declare."
  [ps]
  {:status :unknown :known (vec (sort (map (comp str :name) ps)))})

(defn- rules-of
  "`(projection-rules model)`."
  [sdk cwd model]
  (first (project-session/eval-ro sdk cwd (list 'projection-rules model))))

(defn model-summaries
  "Every projection of the project, by name, with its class, shape and fields; `counts?` adds
   how many documents it links, reads and cannot read, which costs reading them all."
  [sdk cwd counts?]
  (let [ps (projections sdk cwd)
        counts (when counts?
                 (first (project-session/eval-ro sdk cwd '(->> (projection-report) :per-projection))))
        by-name (into {} (map (juxt (comp str :projection) identity) counts))]
    (->> ps
         (map (fn [p]
                (let [c (get by-name (str (:name p)))]
                  (cond-> (summary-of p)
                    c (assoc :documents (:files c) :read (:read c) :unreadable (:unreadable c))))))
         (sort-by (comp str :name))
         vec)))

(defn model-rules
  "`{:rules r}` of projection `model`, its template included, or `{:status :unknown :known names}`."
  [sdk cwd model]
  (let [ps (projections sdk cwd)]
    (if-let [found (named ps model)]
      {:rules (assoc (rules-of sdk cwd model) :template (get-in found [:spec :template]))}
      (unknown ps))))

(defn- map-end
  "Index of the `}` that closes the map opened at `start` in `text`, honouring strings (with
   `\\` escapes) and `;` comments; nil when it does not close."
  [text start]
  (loop [i (inc start)
         depth 1
         in-string? false]
    (when (< i (count text))
      (let [c (.charAt ^String text i)]
        (cond
          in-string?
          (cond (= c \\) (recur (+ i 2) depth true)
                (= c \") (recur (inc i) depth false)
                :else (recur (inc i) depth true))

          (= c \") (recur (inc i) depth true)
          (= c \;) (recur (let [nl (str/index-of text "\n" i)]
                            (if nl (inc nl) (count text)))
                          depth false)
          (= c \{) (recur (inc i) (inc depth) false)
          (= c \}) (if (= depth 1) i (recur (inc i) (dec depth) false))
          :else (recur (inc i) depth false))))))

(defn- fields-map
  "`{:start :end :indent}` of the `:fields {…}` map of the form that starts at `line` of `text`, or nil
   when that form has none: where a field entry goes and how it is indented."
  [text line]
  (let [lines (vec (str/split-lines text))
        offset (reduce + (map #(inc (count %)) (take (dec line) lines)))
        kw (str/index-of text ":fields" (or offset 0))
        open (when kw (str/index-of text "{" kw))
        end (when open (map-end text open))]
    (when (and open end)
      (let [line-start (or (str/last-index-of text "\n" open) -1)
            before (subs text (inc line-start) open)]
        {:start open
         :end end
         :indent (if (re-matches #"\s*" before) (str before "  ") "  ")}))))

(defn- field-entry
  "One `:fields` entry, indented with `indent`, for `term`."
  [indent term placement k title]
  (str indent term " {:key " (pr-str k) " :placement " placement
       (when (= :section placement) (str " :title " (pr-str title)))
       "}\n"))

(defn- check-loads!
  "Raises what the reader says when the project stops reading."
  [sdk cwd]
  (let [check (try (projections sdk cwd)
                   (catch clojure.lang.ExceptionInfo e e))]
    (when (instance? Throwable check)
      (throw check))))

(defn- write-model!
  "Writes `content` to the declaration `file` through the activity log, rolled back when
   `validate` throws: `{:ok result}` or `{:error exception}`."
  [cwd file content op actor validate]
  (try {:ok (activity/record-write!
             cwd [{:path file :content content}]
             {:op op :actor actor :validate validate})}
       (catch clojure.lang.ExceptionInfo e {:error e})))

(defn add-field!
  "Appends the entry of `term` to the `:fields` map of projection `model`, read from
   `placement` (`:key`, and `:title` for a section). Returns `{:status s}`: `:unknown`
   (+ `:known`), `:already-read`, `:no-fields-map`, `:rejected` (+ `:type :reason :file`, the
   file left as it was) or `:added` (+ `:file :activity`)."
  [sdk cwd {:keys [model term placement title actor] k :key}]
  (let [ps (projections sdk cwd)
        found (named ps model)]
    (cond
      (not found) (unknown ps)
      (some #(= term (str (:path %))) (:rules (rules-of sdk cwd model))) {:status :already-read}
      :else
      (let [file (str (get-in found [:at :file]))
            text (authoring/read-text (fs/path cwd file) file)
            fm (fields-map text (get-in found [:at :line]))]
        (if-not fm
          {:status :no-fields-map}
          (let [edited (str (subs text 0 (:end fm))
                            (field-entry (:indent fm) term placement k title)
                            (subs text (:end fm)))
                res (write-model! cwd file edited :models/add-field actor
                                  (fn [] (check-loads! sdk cwd)))]
            (if-let [e (:error res)]
              {:status :rejected :file file
               :type (or (:type (ex-data e)) "models/invalid")
               :reason (or (ex-message e) "the project stopped reading")}
              {:status :added :file file :activity (:activity (:ok res))})))))))

(defn- entry-range
  "`{:start :end}` of the `:fields` entry of `term` inside the map `{:start :end}` in
   `text`, or nil when the map does not list it: from the beginning of its line to the closing
   brace of its value, so taking it out leaves the rest of the map as it was."
  [text {:keys [start end]} term]
  (let [i (str/index-of text term start)]
    (when (and i (< i end)
               (some? (re-find #"^[ \t]*\{" (subs text (+ i (count term))
                                                   (min (count text) (+ i (count term) 8))))))
      (let [open (str/index-of text "{" i)
            close (when (and open (> open i) (< open end)) (map-end text open))]
        (when close
          {:start (inc (or (str/last-index-of text "\n" i) -1))
           :end (inc close)})))))

(defn- shape-names
  "How many shape violations the reader reports over `prefix` documents, or 0 when the shapes
   cannot be checked (no python engine): the comparison that tells whether removing a field left
   a shape with nothing to read it."
  [sdk cwd prefix]
  (try (count (:value (project-session/eval-ro sdk
                       cwd
                       (list '-> (list 'validate-shapes) :results
                             (list 'filter (list 'fn '[(quote r)]
                                                 (list 'clojure.string/includes?
                                                       (list 'str (list 'get 'r :focus)) prefix)))
                             (list 'count)))))
       (catch Throwable _ 0)))

(defn remove-field!
  "Takes the entry of `term` out of the `:fields` map of projection `model`. Returns
   `{:status s}`: `:unknown` (+ `:known`), `:not-read`, `:not-an-entry`, `:rejected`
   (+ `:type :reason :file`, the file left as it was) or `:removed` (+ `:file :activity`)."
  [sdk cwd {:keys [model term actor]}]
  (let [ps (projections sdk cwd)
        found (named ps model)]
    (cond
      (not found) (unknown ps)
      (not (some #(= term (str (:path %))) (:rules (rules-of sdk cwd model)))) {:status :not-read}
      :else
      (let [file (str (get-in found [:at :file]))
            text (authoring/read-text (fs/path cwd file) file)
            fm (fields-map text (get-in found [:at :line]))
            range (when fm (entry-range text fm term))]
        (if-not range
          {:status :not-an-entry}
          (let [prefix (str (get-in found [:spec :class]))
                before (shape-names sdk cwd prefix)
                edited (str (subs text 0 (:start range)) (subs text (:end range)))
                res (write-model! cwd file edited :models/remove-field actor
                                  (fn []
                                    (check-loads! sdk cwd)
                                    (when (> (shape-names sdk cwd prefix) before)
                                      (err/raise :models/shape
                                                 "a shape needs it and no other projection reads it"
                                                 {:model model :field term}))))]
            (if-let [e (:error res)]
              {:status :rejected :file file
               :type (or (:type (ex-data e)) "models/invalid")
               :reason (or (ex-message e) "the project stopped reading")}
              {:status :removed :file file :activity (:activity (:ok res))})))))))

(defn- classify
  "The verdict over a `projection-report`: what `check-models` answers. A document that only
   loses what its model declares as `:lost` (YAML comments, style) is not a failure: it is a
   warning. One that could not be read or written is."
  [rep model]
  (let [broken (vec (filter :error (:roundtrips rep)))
        inexact (vec (remove :exact? (:roundtrips rep)))
        violations (vec (:violations rep))
        data (cond-> {:read (:read rep)
                      :files (:files rep)
                      :findings (vec (:findings rep))
                      :roundtrips (:roundtrips rep)
                      :violations violations}
               model (assoc :model model))]
    (cond
      (seq (:findings rep)) {:status :unreadable :count (count (:findings rep)) :data data}
      (seq violations) {:status :shape :count (count violations) :data data}
      (seq broken) {:status :roundtrip :count (count broken) :data data}
      :else {:status :ok
             :data (assoc data :exact (- (count (:roundtrips rep)) (count inexact)))
             :warnings (mapv (fn [rt] {:path (:path rt) :losses (:losses rt)}) inexact)})))

(defn check-models
  "Reads the documents the declared models link (only those of `model` when given) and
   classifies their round trip: `{:status :ok|:unreadable|:shape|:roundtrip :data …}`, or
   `{:status :unknown :known names}`."
  [sdk cwd model]
  (if model
    (let [[names] (project-session/eval-ro sdk cwd '(vec (map (fn [p] (get p :name)) (projections))))]
      (if (some #{model} names)
        (classify (first (project-session/eval-ro sdk cwd (list 'projection-report model))) model)
        {:status :unknown :known (vec (sort (map str names)))}))
    (classify (first (project-session/eval-ro sdk cwd '(projection-report))) nil)))
