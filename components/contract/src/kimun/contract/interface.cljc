(ns kimun.contract.interface
  "The contracts an implementation satisfies: parser, workspace files, language reader and
   capability provider."
  (:require [kimun.contract.core :as impl]))

(def ParserPort "Delegates to `kimun.contract.core/ParserPort`." impl/ParserPort)
(defn parser-available? "Delegates to `kimun.contract.core/parser-available?`." [& args] (apply impl/parser-available? args))
(defn parser-version "Delegates to `kimun.contract.core/parser-version`." [& args] (apply impl/parser-version args))
(defn parse-source "Delegates to `kimun.contract.core/parse-source`." [& args] (apply impl/parse-source args))
(def WorkspaceIO "Delegates to `kimun.contract.core/WorkspaceIO`." impl/WorkspaceIO)
(defn io-read-file "Delegates to `kimun.contract.core/io-read-file`." [& args] (apply impl/io-read-file args))
(defn io-grep "Delegates to `kimun.contract.core/io-grep`." [& args] (apply impl/io-grep args))
(defn io-merge3 "Delegates to `kimun.contract.core/io-merge3`." [& args] (apply impl/io-merge3 args))
(def LanguageReader "Delegates to `kimun.contract.core/LanguageReader`." impl/LanguageReader)
(defn reader-id "Delegates to `kimun.contract.core/reader-id`." [& args] (apply impl/reader-id args))
(defn reader-accepts? "Delegates to `kimun.contract.core/reader-accepts?`." [& args] (apply impl/reader-accepts? args))
(defn reader-doc "Delegates to `kimun.contract.core/reader-doc`." [& args] (apply impl/reader-doc args))
(def CapabilityProvider "Delegates to `kimun.contract.core/CapabilityProvider`." impl/CapabilityProvider)
(defn provider-capabilities "Delegates to `kimun.contract.core/provider-capabilities`." [& args] (apply impl/provider-capabilities args))
(defn invoke-capability "Delegates to `kimun.contract.core/invoke-capability`." [& args] (apply impl/invoke-capability args))
