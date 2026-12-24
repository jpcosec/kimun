(ns kimun.test-sdk.interface
  "What a test of a component gives `kimun.command.interface/run` in place of a base:
   every group of SDK functions."
  (:require [kimun.amendment.interface.sdk :as amendment-sdk]
            [kimun.base.interface.sdk :as base-sdk]
            [kimun.contributor.interface.sdk :as contributor-sdk]
            [kimun.declaration-files.interface.sdk :as declaration-files-sdk]
            [kimun.doc-generator.interface.sdk :as doc-generator-sdk]
            [kimun.document-editor.interface.sdk :as document-editor-sdk]
            [kimun.graph-analysis.interface.sdk :as graph-analysis-sdk]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.notation.interface.sdk :as notation-sdk]
            [kimun.package-scaffold.interface.sdk :as package-scaffold-sdk]
            [kimun.pkg.interface.sdk :as pkg-sdk]
            [kimun.project-files.interface.sdk :as project-files-sdk]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.reference.interface.sdk :as reference-sdk]
            [kimun.sdk.interface :as sdk]
            [kimun.search.interface.sdk :as search-sdk]
            [kimun.semantic-engine.interface.sdk :as semantic-engine-sdk]
            [kimun.session.interface.repl :as repl]
            [kimun.session.interface.sdk :as session-sdk]
            [kimun.shacl.interface.sdk :as shacl-sdk]
            [kimun.source-reading.interface.sdk :as source-reading-sdk]
            [kimun.sparql.interface.sdk :as sparql-sdk]
            [kimun.typing.interface.sdk :as typing-sdk]
            [kimun.views.interface.sdk :as views-sdk]
            [kimun.vocabulary.interface.sdk :as vocabulary-sdk]))

(def groups
  "The groups of functions a test offers."
  [base-sdk/group
   project-files-sdk/group
   journal-sdk/group
   search-sdk/group
   source-reading-sdk/group
   project-writer-sdk/group
   document-editor-sdk/group
   declaration-files-sdk/group
   amendment-sdk/group
   doc-generator-sdk/group
   contributor-sdk/group
   views-sdk/group
   session-sdk/group
   reference-sdk/group
   pkg-sdk/group
   package-scaffold-sdk/group
   graph-analysis-sdk/group
   notation-sdk/group
   typing-sdk/group
   shacl-sdk/group
   sparql-sdk/group
   semantic-engine-sdk/group
   vocabulary-sdk/group])

(def fns
  "The SDK of the sessions of a test: context -> symbol -> function (`:sdk` of
   `kimun.project-session.interface/open-project-session`)."
  (sdk/compose groups repl/help-entries))

(def base
  "The `base` argument of `kimun.command.interface/run` for a test."
  {:sdk 'kimun.test-sdk.interface/fns})
