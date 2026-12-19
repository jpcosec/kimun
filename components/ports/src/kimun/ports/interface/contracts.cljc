(ns kimun.ports.interface.contracts
  "Public Polylith interface for `kimun.ports.contracts` (Ring 0 service protocols)."
  (:require [kimun.ports.contracts :as impl]))

(def ParserPort "Delegates to `kimun.ports.contracts/ParserPort`." impl/ParserPort)
(defn parser-available? "Delegates to `kimun.ports.contracts/parser-available?`." [& args] (apply impl/parser-available? args))
(defn parser-version "Delegates to `kimun.ports.contracts/parser-version`." [& args] (apply impl/parser-version args))
(defn parse-source "Delegates to `kimun.ports.contracts/parse-source`." [& args] (apply impl/parse-source args))
(defn query-source "Delegates to `kimun.ports.contracts/query-source`." [& args] (apply impl/query-source args))

(def WorkspaceIO "Delegates to `kimun.ports.contracts/WorkspaceIO`." impl/WorkspaceIO)
(defn io-read-file "Delegates to `kimun.ports.contracts/io-read-file`." [& args] (apply impl/io-read-file args))
(defn io-list-files "Delegates to `kimun.ports.contracts/io-list-files`." [& args] (apply impl/io-list-files args))
(defn io-grep "Delegates to `kimun.ports.contracts/io-grep`." [& args] (apply impl/io-grep args))
(defn io-apply-edits! "Delegates to `kimun.ports.contracts/io-apply-edits!`." [& args] (apply impl/io-apply-edits! args))
(defn io-merge3 "Delegates to `kimun.ports.contracts/io-merge3`." [& args] (apply impl/io-merge3 args))
(defn io-record-write! "Delegates to `kimun.ports.contracts/io-record-write!`." [& args] (apply impl/io-record-write! args))
(defn io-revert! "Delegates to `kimun.ports.contracts/io-revert!`." [& args] (apply impl/io-revert! args))

(def LanguageReader "Delegates to `kimun.ports.contracts/LanguageReader`." impl/LanguageReader)
(defn reader-id "Delegates to `kimun.ports.contracts/reader-id`." [& args] (apply impl/reader-id args))
(defn reader-accepts? "Delegates to `kimun.ports.contracts/reader-accepts?`." [& args] (apply impl/reader-accepts? args))
(defn reader-doc "Delegates to `kimun.ports.contracts/reader-doc`." [& args] (apply impl/reader-doc args))
(defn reader-parts "Delegates to `kimun.ports.contracts/reader-parts`." [& args] (apply impl/reader-parts args))

(def CapabilityProvider "Delegates to `kimun.ports.contracts/CapabilityProvider`." impl/CapabilityProvider)
(defn provider-capabilities "Delegates to `kimun.ports.contracts/provider-capabilities`." [& args] (apply impl/provider-capabilities args))
(defn invoke-capability "Delegates to `kimun.ports.contracts/invoke-capability`." [& args] (apply impl/invoke-capability args))
