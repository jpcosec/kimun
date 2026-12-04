(ns kimun.kernel.anchoring.declared
  "The anchors written in declarations, resolved against the files and compared
   with what git keeps (docs/v2/drafts/diseno-evaluar.md §5, cut 2), for whatever
   languages the caller hands in (`:languages`, a vector of
   `kimun.kernel.trees.language` maps; the default registry is
   `kimun.lib.languages/default`). Pure: the texts arrive through `read-now` /
   `read-then` (`(fn [path] text-or-nil)`) and the paths git reports as changed
   arrive as data; nothing is read from disk or stored, and nothing is hashed here
   but a whole file (`canon/digest` of its text); the parts and their hashes are the
   language's.

   FORMS of `(at path & locator)` (the locator is what follows the path; the
   evaluator keeps it as the vector `:locator`), and what each becomes:
   - `[]`                          the whole file (kind `:file`: the hash of its
                                   text, any file type);
   - anything else                 read by the language that accepts the path
                                   (`:accepts?`, then `:locator`). With the default
                                   registry: in a Markdown file (`.md`,
                                   `.markdown`) `[PATH]` a section (`:section`),
                                   `[PATH {:type T :n N}]` a block of it (`:block`),
                                   `[PATH {:type T :n N} [S E]]` a range inside the
                                   block (`:span`), PATH a vector of titles, each
                                   `\"Title\"` or `[\"Title\" K]` (K and N 1-based,
                                   `[S E]` graphemes of the plain text, end
                                   excluded; `kimun.lib.markdown.anchors`); in a
                                   `.clj`/`.cljc` file the single-key selector
                                   `{:defn \"name\"}` (also `:def`, `:ns`,
                                   `:docstring`, `:ns-docstring`) of a top-level
                                   element (`kimun.lib.clojure.anchors`).
   An inner locator the accepting language does not read, or one on a path no
   language accepts, is read only by the language of the registry marked
   `:reads-unaccepted` (`kimun.kernel.trees.language`; only to name its kind, and
   never the order of the registry; a malformed one is still
   `declare/bad-locator`) and is `:unsupported`, with the `:unsupported` reason of
   the language that could not place it. Without such a language it stays kind
   `:inner`.

   A badly formed locator, or a path that is absolute or leaves the project, is
   `:declare/bad-locator` carrying the `:file` and `:line` of the declaration."
  (:require [clojure.string :as str]
            [kimun.kernel.base.canon :as canon]
            [kimun.kernel.base.ref :as ref]
            [kimun.kernel.trees.language :as language]))

(defn- bad
  "Raises `declare/bad-locator` for the declaration at `at`."
  [at msg data]
  (language/bad-locator at msg data))

(defn- clean-path
  "`path` without a leading `./`, or a bad-locator when it is blank, absolute or leaves the
   project directory."
  [at path]
  (let [p (str/replace (str path) #"^(\./)+" "")]
    (when (or (str/blank? p) (str/starts-with? p "/") (re-find #"(^|/)\.\.(/|$)" p) (re-find #"^[A-Za-z]:[\\/]" p))
      (bad at (str "the path of `at` must be a file inside the project, relative to its directory: " (pr-str path)) {:path (str path)}))
    p))

(def ^:private generic-unsupported
  "The reason of an `:unsupported` anchor when no language gives one."
  "no language reads this inner locator for this file; it can only be anchored whole: (at \"path\")")

(defn translate
  "The anchor `{:path :locator}` of a declaration (`at` = its `{:file :line}`) as
   `{:path p :language id :kind k :locator l}` read with `(:languages opts)`: `id` is
   that of the language that accepts the path (nil when none does), `k` is `:file`
   (with `l` nil) or the kind the language reads, `l` the locator the language
   understands; plus `:unsupported` (the reason) when the anchor cannot be placed
   (see the namespace docstring). Raises `:declare/bad-locator` when the form is not
   one of the documented ones, `trees/bad-language` when `:languages` is not a vector
   of language maps."
  [at {:keys [path locator]} {:keys [languages]}]
  (language/check-all languages)
  (let [p (clean-path at path)
        own (language/accepting languages p)
        base {:path p :language (:id own)}]
    (when-not (vector? locator)
      (language/malformed at p locator "the locator must be a sequence"))
    (if (empty? locator)
      (assoc base :kind :file :locator nil)
      (if-let [r (when own ((:locator own) at p locator))]
        (merge base (select-keys r [:kind :locator]))
        (let [ru (language/unaccepted-reader languages)
              [reader r] (when (and ru (not (identical? ru own)))
                           (when-let [r ((:locator ru) at p locator)] [ru r]))]
          (assoc base
                 :kind (if r (:kind r) :inner)
                 :locator (if r (:locator r) locator)
                 :unsupported (or (:unsupported (or own reader)) generic-unsupported)))))))

(defn- first-found
  "`{:hash :lines}` (plus `:text` when present, e.g. Markdown `:span`) of the
   one part `found` holds, or `{:why s}` (the reason the language attached to an
   empty answer) when it holds none."
  [found]
  (if-let [r (first found)]
    (cond-> {:hash (:hash r) :lines (:lines r)}
      (string? (:text r)) (assoc :text (:text r)))
    {:why (:why (meta found))}))

(defn- found-candidate
  "A part offered as a candidate, with its range and hash so duplicates can be told
   apart even though their locator is the same."
  [d]
  {:locator (:locator d) :reason :locator :lines (:lines d) :hash (:hash d)})

(defn- find-state
  "The state of `t` in a language with no `:states`, from `:find` alone, against
   the parts read now and, with a comparison, at `:since` (both readers memoized
   per path). Every matching part is a candidate; more than one is always
   `:ambiguous` and none is chosen, so an ambiguous row has no top-level `:hash` or
   `:lines` that would highlight an arbitrary one."
  [{:keys [compare? now then now-parts then-parts]} lang t]
  (let [path (:path t)
        find (:find lang)
        before-text (when compare? (then path))
        now-text (now path)
        before (when before-text (then-parts path))
        now-ps (when now-text (now-parts path))
        found-before (when before (find before (:locator t)))
        found-now (when now-ps (find now-ps (:locator t)))
        candidates (mapv found-candidate found-now)
        before-hash (:hash (first found-before))]
    (cond
      (and compare? (nil? before-text))
      {:status :unknown :reason :file-not-at-since :candidates [] :opened true}

      (and compare? (empty? found-before))
      {:status :unknown :reason :unresolved-at-since :candidates [] :opened true}

      (and compare? (> (count found-before) 1))
      {:status :unknown :reason :ambiguous-at-since :candidates [] :opened true}

      (nil? now-text)
      {:status (if compare? :missing :file-missing) :candidates [] :opened true}

      (empty? found-now)
      (cond-> {:status (if compare? :missing :unresolved) :candidates [] :opened true}
        compare? (assoc :before before-hash)
        (and (not compare?) (:why (meta found-now))) (assoc :why (:why (meta found-now))))

      (> (count found-now) 1)
      (cond-> {:status :ambiguous :candidates candidates :opened true}
        compare? (assoc :before before-hash))

      :else
      (let [b (first found-before)
            n (first found-now)]
        (if compare?
          (cond-> {:status (if (= (:hash b) (:hash n)) :anchored :mutated)
                   :hash (:hash n) :before (:hash b) :lines (:lines n) :candidates [] :opened true}
            (string? (:text n)) (assoc :text (:text n)))
          (cond-> {:status :resolved :hash (:hash n) :lines (:lines n) :candidates [] :opened true}
            (string? (:text n)) (assoc :text (:text n))))))))

(defn- states-state
  "The state of `t` in a language with `:states` (its own candidates, by hash): the
   status and candidates come from `:states`, the hash and lines now from `:find`."
  [{:keys [compare? now then now-parts then-parts]} lang t]
  (let [path (:path t)
        find (:find lang)
        resolve-in (fn [parts] (first-found (find parts (:locator t))))]
    (if-not compare?
      (let [text (now path)]
        (if (nil? text)
          {:status :file-missing :candidates [] :opened true}
          (let [r (resolve-in (now-parts path))]
            (if (:hash r)
              (cond-> {:status :resolved :hash (:hash r) :candidates [] :opened true}
                (:lines r) (assoc :lines (:lines r))
                (string? (:text r)) (assoc :text (:text r)))
              (cond-> {:status :unresolved :candidates [] :opened true}
                (:why r) (assoc :why (:why r)))))))
      (let [before-text (then path)
            now-text (now path)
            before (when before-text (resolve-in (then-parts path)))]
        (cond
          (nil? before-text) {:status :unknown :reason :file-not-at-since :candidates [] :opened true}
          (nil? (:hash before)) {:status :unknown :reason :unresolved-at-since :candidates [] :opened true}
          (nil? now-text) {:status :missing :before (:hash before) :candidates [] :opened true}
          :else
          (let [now-ps (now-parts path)
                s ((:states lang) (then-parts path) now-ps
                   {:kind (:kind t) :locator (:locator t) :hash (:hash before)})
                now-a (resolve-in now-ps)]
            (cond-> {:status (:status s) :before (:hash before)
                     :candidates (vec (:candidates s)) :opened true}
              (:hash now-a) (assoc :hash (:hash now-a))
              (:lines now-a) (assoc :lines (:lines now-a))
              (string? (:text now-a)) (assoc :text (:text now-a)))))))))

(defn- file-state
  "The state of a whole-file anchor `t`: the hash of its text, now and at `:since`."
  [host {:keys [compare? now then]} t]
  (let [path (:path t)]
    (if-not compare?
      (let [text (now path)]
        (if (nil? text)
          {:status :file-missing :candidates [] :opened true}
          {:status :resolved :hash (canon/digest host text) :candidates [] :opened true}))
      (let [before-text (then path)
            now-text (now path)]
        (cond
          (nil? before-text) {:status :unknown :reason :file-not-at-since :candidates [] :opened true}
          (nil? now-text) {:status :missing :before (canon/digest host before-text) :candidates [] :opened true}
          :else
          (let [b (canon/digest host before-text)
                h (canon/digest host now-text)]
            {:status (if (= h b) :anchored :mutated) :hash h :before b :candidates [] :opened true}))))))

(defn- state
  "The state of the declared anchor `t`. `ctx` holds the memoized readers (`:now`/`:then`
   return the text or nil; `:now-parts`/`:then-parts` the parts of a path in its
   language, or nil), `:languages` by id, `:compare?` and `:changed` (set of paths)."
  [host {:keys [compare? changed by-id] :as ctx} t]
  (cond
    (:unsupported t)
    {:status :unsupported :reason (:unsupported t) :candidates [] :opened false}

    (and compare? (not (contains? changed (:path t))))
    {:status :anchored :candidates [] :opened false}

    (= :file (:kind t))
    (file-state host ctx t)

    :else
    (let [lang (by-id (:language t))]
      (if (:states lang)
        (states-state ctx lang t)
        (find-state ctx lang t)))))

(defn- nodes-of
  "`[[role node other-node] …]` for the `{:anchor …}` arguments of proposition `p`."
  [p]
  (concat (when (and (map? (:a p)) (:anchor (:a p))) [[:a (:a p) (:b p)]])
          (when (and (map? (:b p)) (:anchor (:b p))) [[:b (:b p) (:a p)]])))

(defn states
  "The state of every anchor written in `propositions` (as `kimun.lib.declare.declare`
   returns them), one row per `{:anchor …}` node used as `:a` or `:b`, in order:
   `{:proposition id :role :a|:b :r :other node :anchor {:path :locator} (as declared)
   :kind :declared-at {:file :line} :status :candidates :opened :ref :other-ref …}` plus `:hash`
   (now), `:before`, `:reason` or `:why` when they apply. `:ref` is the canonical reference of
   the anchor and `:other-ref` that of the other endpoint (nil for a literal), both as
   `kimun.kernel.base.ref/endpoint-ref`. `:how` and `:by` are those of the proposition, when it has them. The shape of every locator is validated first (any bad one
   raises before a file is read).

   `opts`: `:read-now` and `:read-then` `(fn [path] text-or-nil)`; `:changed` the set of
   paths git reports as changed, or nil for no comparison; `:languages` the vector of
   `kimun.kernel.trees.language` maps the paths are read with (required; the default
   registry is `kimun.lib.languages/default`). Without comparison the status is
   `:resolved`, `:unresolved` (with `:why` when the language says why) or `:file-missing`
   (`:candidates` is then empty but for an ambiguous locator, whose matches are all
   listed). With it, `:anchored :mutated :ambiguous :missing` (the
   `kimun.kernel.anchoring.marks/mark-states` table when the language has `:states`, else
   read from `:find`; candidates listed and none chosen) or `:unknown` with `:reason`
   `:file-not-at-since` / `:unresolved-at-since` / `:ambiguous-at-since` (the locator
   already matched more than one part at the commit, so no single baseline is chosen). A
   path git does not report as changed is not opened: `:anchored`, `:opened false`. An
   inner locator that no language can place is `:unsupported` with `:reason`."
  [host propositions {:keys [read-now read-then changed languages] :as opts}]
  (let [items (vec (for [p propositions
                         [role node other] (nodes-of p)]
                     {:p p :role role :other other :anchor (:anchor node) :t (translate (:at p) (:anchor node) opts)}))
        memo (fn [f] (let [m (atom {})]
                       (fn [k] (if (contains? @m k) (get @m k) (let [v (f k)] (swap! m assoc k v) v)))))
        now (memo read-now)
        then (memo (or read-then (constantly nil)))
        parts-of (fn [read]
                   (memo (fn [path]
                           (when-let [t (read path)]
                             (when-let [lang (language/accepting languages path)]
                               ((:parts lang) host t))))))
        ctx {:compare? (some? changed) :changed (set changed) :now now :then then
             :by-id (into {} (map (juxt :id identity)) languages)
             :now-parts (parts-of now) :then-parts (parts-of then)}]
    (mapv (fn [{:keys [p role other t anchor]}]
            (merge (cond-> {:proposition (:id p) :role role :r (:r p) :other other
                            :anchor anchor :kind (:kind t)
                            :ref (ref/endpoint-ref {:anchor anchor}) :other-ref (ref/endpoint-ref other)
                            :declared-at (:at p)}
                     (:how p) (assoc :how (:how p) :by (:by p)))
                   (state host ctx t)))
          items)))
