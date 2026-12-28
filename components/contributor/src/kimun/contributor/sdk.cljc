(ns kimun.contributor.sdk
  "SDK functions of hooks and contributions (proposals, decisions about them and corrections) and
   of the state machines of the live db."
  (:require [kimun.proposition.interface :as props]
            [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.action.interface.contributions :as contributions]
            [kimun.action.interface.hooks :as hooks]
            [kimun.kernel.interface.err :as err]
            [kimun.contributor.interface.contributor :as contrib]
            [kimun.contributor.core :as core]
            [kimun.contributor.port :as port]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.project-writer.interface.project-writer :as writer]
            [kimun.scxml.interface :as scxml]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.project :as project]
            [kimun.support.interface.support :as support]
            [kimun.journal.interface.journal :as activity]
            [kimun.git.interface :as git]
            [kimun.project-files.interface.project-files :as sdk-files]))

(def contributions-file
  "The contribution log of a project: proposals and every decision about them, in
   order (`kimun.action.contributions`); versioned with the project."
  "kimun/contributions.edn")

(def default-contributions-target
  "Where an accepted model contribution is declared unless `:to` says otherwise."
  "kimun/contributions.clj")

(def default-corrections-target
  "Where `correct!` writes `(correction prop:<id> ...)` unless `:to` says otherwise."
  "kimun/corrections.clj")

(def ^:private catalog
  [{:name "correct!"
    :signature "(correct! prop-id reason) | (correct! prop-id reason {:by author :to file})"
    :category "semantic"
    :read-only false
    :doc "Mark a :calculated proposition prop-id (its id whole, or the start of it as in certainty) as corrected in kimun/corrections.clj via (correction prop:<id> reason) so subsequent (reason) runs exclude it. Fails with action/no-reason, action/unknown-proposal, or action/not-calculated."
    :example "(correct! (:id p) \"false positive\")"}
   {:name "hooks"
    :signature "(hooks)"
    :category "action"
    :read-only true
    :doc "List the hooks declared with (def-hook name \"doc\" {:on #{:manual :before-write :anchor-changed :contribution} :when datalog :effect :calculate|:observe|:propose|:reject|:decide :scope :calculate|:write-inside :run (fn [ctx] ...)}) in kimun/*.clj: [{:name :doc :on :when :effect :scope :by :context :at}] sorted by name (:by nil is «sin autor»). A :when that declares :in $ ?subject receives the subject of the event. :observe, :propose and :decide hooks must have :scope :calculate (else action/out-of-scope). A :decide hook is the contribution policy (see contribute!): its :on is #{:contribution}, and at most one is declared."
    :example "(hooks)"}
   {:name "run-hook"
    :signature "(run-hook name) | (run-hook name subject)"
    :category "action"
    :read-only false
    :doc "Fire a hook by hand (its :on must contain :manual). With a :when that answers nothing it does not run: {:status :skipped :reason :condition-false}. Its code gets {:event :manual :subject :db-summary}. A :calculate hook answers {:status :calculated :propositions [...]}: those propositions are added to the live session only (never to kimun/*.clj; reload! drops them) with :how :calculated and :by \"hook <name> (declared by <author>)\"; adding is blocked in --read-only mode. A :reject hook answers {:status :rejected :reason s} or {:status :passed}. Fails with action/unknown-hook, action/not-triggered, action/bad-result, action/out-of-scope or action/failed. A :before-write hook runs on every write (write-file!, save-blocks!, declare-add!, generate!) after the declarations check, in name order, its code getting {:event :before-write :subject path :text final-text :db-summary}: if one rejects, the write fails with action/rejected (data :hook :reason :subject) and the file is left as it was; what a :calculate one calculates is added to the session after the write."
    :example "(run-hook \"cuenta-explica\" \"guide.md\")"}
   {:name "react"
    :signature "(react)"
    :category "action"
    :read-only false
    :doc "Compute certainty exactly as (certainty) does, then run the :anchor-changed hooks once per node whose state is :moved or :loose (nodes by reference, hooks by name), the node as the subject; their code gets {:event :anchor-changed :subject ref :certainty state :db-summary}. Returns {:certainty {ref state} :hooks [run-hook answers, each with :subject and :certainty]}. What they calculate (:calculated), observe (:observed) or propose (:proposed) is added to the live session only, blocked in --read-only mode. (certainty) and every query never fire a hook. An :observe hook answers {:observed [{:r :a :value}]}: a value that is (at ...) is the endpoint and carries :fingerprint, the hash anchoring gives of that part now (action/bad-result when it does not resolve). A :propose hook answers {:propositions [[r a b] ...] :why s}: proposals with :id, :how :proposed, :by the hook and :why, also appended as :proposed events (:author-kind :hook) to kimun/contributions.edn unless that hook's proposal is already pending."
    :example "(react)"}
   {:name "proposals"
    :signature "(proposals)"
    :category "action"
    :read-only true
    :doc "The pending proposals, read from the contribution log kimun/contributions.edn (they survive reload!): [{:id :r :a :b :context :by :why :probability :author-kind}] in the order they were first proposed, :author-kind :hook (a :propose hook of react or run-hook) or :model (contribute!), :probability only when the author gave one. A proposal is pending while no :accepted, :dismissed or :replaced event of its :id follows its :proposed one; proposed twice, it keeps its first author. An unreadable log is action/bad-log with the :line."
    :example "(proposals)"}
   {:name "accept-proposal"
    :signature "(accept-proposal id) | (accept-proposal id {:to file :by author})"
    :category "action"
    :read-only false
    :doc "Declare a pending proposal: declare-add! of its (r a b) into :to (default: the kimun/*.clj file of the hook that proposed it, or of the proposal's context, kimun/contributions.clj for a model's), written as ^{:by author :at <now> :reason \"accepted proposal <id>\"} form, through the before-write hooks; the target's ns gets (:require [ctx]) when the relation lives in another context. :by defaults to KIMUN_AUTHOR, git user.name or \"kimun-sdk\". Appends the event :accepted to kimun/contributions.edn and adds (action/accepted prop:<id> author) to the session; what lived only in the session survives the reload. Fails with action/unknown-proposal or the declare-add! errors. Returns the declare-add! answer plus :accepted and :by."
    :example "(accept-proposal (:id (first (proposals))))"}
   {:name "dismiss-proposal"
    :signature "(dismiss-proposal id reason) | (dismiss-proposal id reason {:by author})"
    :category "action"
    :read-only false
    :doc "Dismiss a pending proposal without deleting it: appends the event :dismissed (with the reason and the author, as accept-proposal) to kimun/contributions.edn and adds (action/dismissed prop:<id> reason) to the live session. Fails with action/unknown-proposal or action/no-reason. Returns {:dismissed id :by :reason}."
    :example "(dismiss-proposal (:id (first (proposals))) \"no aplica\")"}
   {:name "replace-proposal"
    :signature "(replace-proposal id {:r :a :b} reason) | (replace-proposal id {:r :a :b} reason {:by author :to file})"
    :category "action"
    :read-only false
    :doc "A person corrects a pending proposal: declares the corrected (r a b) (r a declared relation) as accept-proposal would, written as ^{:by author :at <now> :reason reason} form, and appends the event :replaced with :replacement, the id of the new proposition. Fails with action/unknown-proposal, action/no-reason, action/bad-result (undeclared relation), action/bad-contribution or the declare-add! errors. Returns the declare-add! answer plus :replaced, :replacement and :by."
    :example "(replace-proposal (:id (first (proposals))) {:r \"revisar\" :a 'Decision :b \"el resumen\"} \"era el resumen\")"}
   {:name "contribute!"
    :signature "(contribute! {:r :a :b :by \"<model> <version>\" :why s :probability p}) | (contribute! contribution {:to file})"
    :category "action"
    :read-only false
    :doc "A model's contribution enters through the policy: the one hook declared with {:on #{:contribution} :effect :decide :scope :calculate :run (fn [ctx] {:decision :accept|:propose|:discard :reason s})} gets {:event :contribution :subject contribution :db-summary} (its :when, Datalog, may take the contribution as ?subject). No policy, or a :when that answers nothing or fails: :propose. :accept declares (r a b) into :to (default kimun/contributions.clj) as ^{:by <model> :at <now> :reason why :probability p} form, through the before-write hooks; :propose leaves it pending; :discard keeps it out of the graph. Every decision is an event of kimun/contributions.edn (:auto-accepted, :proposed, :auto-discarded) with :decided-by \"hook <name> (declared by <author>)\". :by is \"<model> <version>\" (a space), :why non-blank, :probability optional in [0, 1]; else action/bad-contribution with :field; a relation that is not declared is action/bad-result; two :decide hooks are action/ambiguous-policy when the session loads. Returns {:id :decision :reason :decided-by}."
    :example "(contribute! {:r \"revisar\" :a 'Decision :b \"el texto\" :by \"jev 0.3\" :why \"su ancla cambio\" :probability 0.72})"}
   {:name "contribution-log"
    :signature "(contribution-log) | (contribution-log {:by \"<model> <version>\"})"
    :category "action"
    :read-only true
    :doc "The events of kimun/contributions.edn in order, the learning data: [{:event :proposed|:auto-accepted|:auto-discarded|:accepted|:dismissed|:replaced :id :r :a :b :context :by :why :probability :author-kind :at :decided-by :reason :replacement}] without nil keys. With :by, the events of that author plus the decisions of a person about what it proposed."
    :example "(contribution-log {:by \"jev 0.3\"})"}
   {:name "ask-contributor!"
    :signature "(ask-contributor! name {:task :choice|:noul|:score :question s :options [...] :state {...}})"
    :category "action"
    :read-only false
    :doc "Ask the contributor registered under name (a kimun.contributor.port/Contributor; today only the fixed kimun.contributor.core/stub-contributor, no real model) and pass each contribution it answers through contribute!. Returns the contribute! answers in order. Fails with action/unknown-contributor, action/bad-request or action/bad-contributor."
    :example "(ask-contributor! \"stub\" {:task :noul :question \"¿revisar Decision?\"})"}])

(defn- fns
  "The functions of the `contributions` group over the session context."
  [{:keys [root session-box allow-writes? reload-fn contributors cache-opts]}]
  (let [reload-fn (activity/mirrored-reload root session-box reload-fn)
        ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        support-input #(project/support-input root cache-opts)
        author-of (fn [by] (git/sdk-author root by))
        context-file (fn [ctx] (writer/context-file root read-now ctx))
        target-context (fn [to] (writer/target-context root read-now to))
        declare-keeping! (fn [to p note extra-ops]
                           (writer/declare-keeping! root session-box reload-fn to p note extra-ops))
        ;; The contribution log, kimun/contributions.edn: proposals and every
        ;; decision, in order (kimun.kernel.action.contributions).
        log-rel contributions-file
        read-events (fn [] (contributions/read-log (read-now log-rel) log-rel))
        log! (fn [events]
               (when (seq events)
                 (let [all (into (read-events) events)]
                   (writer/guarded-save! @session-box nil root log-rel {:content (contributions/render all)}
                                  {:op :contribution-log :actor (:actor (first events))})))
               events)
        log-hook-proposals! (fn [results]
                              ;; what :propose hooks proposed, unless that hook's
                              ;; proposal is already pending (a react that fires
                              ;; again does not repeat it)
                              (let [open (into #{} (map (juxt :id :by)) (contributions/pending (read-events)))
                                    at (git/now-iso)]
                                (log! (vec (distinct
                                            (for [r results
                                                  :when (= :proposed (:status r))
                                                  p (:propositions r)
                                                  :when (not (contains? open [(:id p) (:by p)]))]
                                              (contributions/event :proposed (assoc p :author-kind :hook :at at))))))))
        run-hook (fn [hook-name subject]
                   (let [s @session-box
                         db (current-db)
                         k (if (string? hook-name) hook-name (str hook-name))
                         hook (get-in db [:hooks k])
                         _ (when-not hook
                             (err/raise :action/unknown-hook (str "no hook named `" k "` is declared") {:hook k}))
                         res (hooks/run! db hook {:type :manual :subject subject} (writer/hook-opts s root))]
                     (when-let [ops (seq (hooks/session-ops [res]))]
                       (ensure-writable! "run-hook")
                       (session/transact! s ops))
                     (log-hook-proposals! [res])
                     res))
        react (fn []
                (let [s @session-box
                      db (current-db)
                      cert (support/certainty (second (support-input)))
                      results (hooks/on-support db cert (writer/hook-opts s root))]
                  (when-let [ops (seq (hooks/session-ops results))]
                    (ensure-writable! "react")
                    (session/transact! s ops))
                  (log-hook-proposals! results)
                  {:certainty cert :hooks results}))
        proposal-target (fn [p opts]
                          (or (:to opts)
                              (when (= :hook (:author-kind p))
                                (get-in (first (filter #(= (:by p) (hooks/origin %)) (db/hooks (current-db))))
                                        [:at :file]))
                              (when (:context p) (context-file (:context p)))
                              (err/raise :cli/usage (str "no file to declare proposal " (:id p) " in: give {:to \"kimun/….clj\"}")
                                         {:id (:id p)})))
        accept-proposal (fn [id opts]
                          (ensure-writable! "accept-proposal")
                          (let [p (contributions/proposal (read-events) id)
                                to (proposal-target p opts)
                                by (author-of (:by opts))
                                res (declare-keeping! to p {:by by :reason (str "accepted proposal " id)}
                                                      [(hooks/acceptance id by)])]
                            (log! [(contributions/event :accepted (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :at (git/now-iso)))])
                            (assoc res :accepted id :by by)))
        dismiss-proposal (fn [id reason opts]
                           (ensure-writable! "dismiss-proposal")
                           (let [p (contributions/proposal (read-events) id)
                                 by (author-of (:by opts))
                                 fact (hooks/dismissal id reason by)]
                             (session/transact! @session-box [fact])
                             (log! [(contributions/event :dismissed (assoc (select-keys p [:id :r :a :b :context])
                                                                         :by by :reason reason :at (git/now-iso)))])
                             {:dismissed id :by by :reason reason}))
        replace-proposal (fn [id replacement reason opts]
                           (ensure-writable! "replace-proposal")
                           (when-not (and (string? reason) (not (str/blank? reason)))
                             (err/raise :action/no-reason "replacing a proposal needs a reason" {:id id}))
                           (let [p (contributions/proposal (read-events) id)
                                 to (proposal-target p opts)
                                 by (author-of (:by opts))
                                 q (assoc (contributions/check-proposition (current-db) replacement)
                                          :context (target-context to))
                                 new-id (db/proposition-id host/host q)
                                 res (declare-keeping! to q {:by by :reason reason} [])]
                             (log! [(contributions/event :replaced (assoc (select-keys p [:id :r :a :b :context])
                                                                        :by by :reason reason :replacement new-id
                                                                        :at (git/now-iso)))])
                             (assoc res :replaced id :replacement new-id :by by)))
        contribute! (fn [c opts]
                      (ensure-writable! "contribute!")
                      (let [db (current-db)
                            checked (contributions/check db c)
                            to (or (:to opts) default-contributions-target)
                            p (assoc checked :context (target-context to))
                            id (db/proposition-id host/host p)
                            {:keys [decision reason decided-by]} (hooks/decide db checked (writer/hook-opts @session-box root))
                            ev (assoc p :id id :author-kind :model :at (git/now-iso)
                                      :decided-by decided-by :reason reason)]
                        (case decision
                          :accept (do (declare-keeping! to p {:by (:by p) :reason (:why p) :probability (:probability p)} [])
                                      (log! [(contributions/event :auto-accepted ev)]))
                          :propose (log! [(contributions/event :proposed ev)])
                          :discard (log! [(contributions/event :auto-discarded ev)]))
                        {:id id :decision decision :reason reason :decided-by decided-by}))
        correct! (fn [prop-id reason opts]
                   (ensure-writable! "correct!")
                   (when-not (and (string? reason) (not (str/blank? reason)))
                     (err/raise :action/no-reason "correcting a calculated proposition needs a reason" {:id prop-id}))
                   (let [raw (str prop-id)
                         db (current-db)
                         id (props/whole-id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                                            (map :id (:propositions db)))
                         p (first (filter #(= id (:id %)) (:propositions db)))]
                     (when-not p
                       (err/raise :action/unknown-proposal (str "no proposition " (pr-str id)) {:id id}))
                     (when (not= :calculated (:how p))
                       (err/raise :action/not-calculated
                                  (str "only :calculated propositions can be corrected, got " (pr-str (:how p)))
                                  {:id id :how (:how p)}))
                     (let [to (or (:to opts) default-corrections-target)
                           tctx (target-context to)
                           {:keys [abs rel]} (authoring/safe-project-path root to {:must-exist? false})
                           by (author-of (:by opts))
                           kept (vec (for [q (:propositions db) :when (nil? (:at q))]
                                       (-> q (dissoc :id :also-at) (assoc :op :assert))))
                           has-rel? (some #(and (= (str (or tctx (writer/default-decl-context rel))) (:context %))
                                                (= "correction" (:name %)))
                                          (vals (:relations db)))
                           _ (when (or (not (fs/regular-file? abs)) (not has-rel?))
                               (writer/add-declaration! root @session-box reload-fn rel
                                                 "(relation correction \"Marks a calculated proposition as rejected by a person.\" {:kind :annotation})"
                                                 {:context (or tctx (writer/default-decl-context rel)) :by by}))
                           res (writer/add-declaration! root @session-box reload-fn rel
                                                 (str "(correction prop:" id " " (pr-str reason) ")")
                                                 {:by by :reason reason})]
                       (when (seq kept)
                         (session/transact! @session-box kept))
                       (assoc res :corrected id :by by :reason reason))))
        ask-contributor! (fn [nm request]
                           (ensure-writable! "ask-contributor!")
                           (let [c (core/lookup contributors nm)
                                 answers (port/contribute c (contrib/check-request request))]
                             (when-not (sequential? answers)
                               (err/raise :action/bad-contributor
                                          (str "contributor `" nm "` must answer a sequence of contributions, got " (pr-str answers))
                                          {:name (str nm)}))
                             (mapv #(contribute! % {}) answers)))]
      {'proposals
       (fn [] (contributions/pending (read-events)))

       'accept-proposal
       (fn
         ([id] (accept-proposal id nil))
         ([id opts] (accept-proposal id (or opts {}))))

       'dismiss-proposal
       (fn
         ([id reason] (dismiss-proposal id reason nil))
         ([id reason opts] (dismiss-proposal id reason (or opts {}))))

       'replace-proposal
       (fn
         ([id replacement reason] (replace-proposal id replacement reason {}))
         ([id replacement reason opts] (replace-proposal id replacement reason (or opts {}))))

       'contribute!
       (fn
         ([c] (contribute! c {}))
         ([c opts] (contribute! c (or opts {}))))

       'contribution-log
       (fn
         ([] (read-events))
         ([{:keys [by]}] (if (some? by) (contributions/for-author (read-events) by) (read-events))))

       'ask-contributor! ask-contributor!

       'correct!
       (fn
         ([prop-id reason] (correct! prop-id reason {}))
         ([prop-id reason opts] (correct! prop-id reason (or opts {}))))

       'hooks
       (fn []
         (mapv (fn [{:keys [name doc spec by context at]}]
                 (merge {:name name :doc doc :by by :context context :at at}
                        (select-keys spec [:on :when :effect :scope :class :projection])))
               (db/hooks (current-db))))

       'policy-for
       (fn [target]
         (let [arg (cond
                     (map? target) target
                     (symbol? target) {:a target}
                     :else {:a (str target)})
               resolved (hooks/policy-for (current-db) arg)]
           (cond-> (dissoc resolved :hook)
             (:hook resolved) (assoc :hook (:name (:hook resolved))))))

       'run-hook
       (fn
         ([hook-name] (run-hook hook-name nil))
         ([hook-name subject] (run-hook hook-name subject)))

       'react react

       'scxml-machines
       (fn [] (scxml/machines (current-db)))

       'scxml-current-state
       (fn
         ([node]
          (let [db (current-db)]
            (first (keep (fn [mid]
                           (when-let [s (scxml/current-state db mid node)]
                             {:machine mid :state s}))
                         (scxml/machine-ids db)))))
         ([machine-id node]
          (scxml/current-state (current-db) machine-id node)))

       'scxml-transition
       (fn
         ([machine-id node event]
          (scxml/transition (current-db) machine-id node event {:query-fn (session/query-fn @session-box)}))
         ([machine-id node event opts]
          (scxml/transition (current-db) machine-id node event
                        (merge {:query-fn (session/query-fn @session-box)} opts))))

       'scxml-on-retract
       (fn
         ([machine-id node]
          (scxml/on-retract (current-db) machine-id node {:query-fn (session/query-fn @session-box)}))
         ([machine-id node opts]
          (scxml/on-retract (current-db) machine-id node
                        (merge {:query-fn (session/query-fn @session-box)} opts))))

       'scxml-undo
       (fn
         ([prop] (scxml/undo (current-db) prop nil))
         ([prop opts] (scxml/undo (current-db) prop opts)))

       'scxml-check-change
       (fn [before after]
         (scxml/check-changes before after))}))

(def group
  "The `contributions` functions of the SDK: `{:name :catalog :fns}`."
  {:name "contributions"
   :catalog catalog
   :fns fns})
