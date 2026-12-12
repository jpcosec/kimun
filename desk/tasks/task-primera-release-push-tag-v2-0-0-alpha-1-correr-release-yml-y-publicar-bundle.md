---
sldb:
  by: agent
  at: '2026-12-12T21:39:26Z'
  authority: generated
  via: create_document
id: task-primera-release-push-tag-v2-0-0-alpha-1-correr-release-yml-y-publicar-bundle
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.external
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Primera release: push, tag v2.0.0-alpha.1, correr release.yml y publicar bundle

## Rationale

_Explain why this task exists or the business driver behind it._

Owner authorized 2026-12-12 ('dale' to first release). Drawer task task-first-release-ci-run-pod-published-version-tagged was deferred and rejected at preflight for missing commands/files/validation; this task authors it in full. Verified facts: resources/VERSION = 2.0.0-alpha.1 equals release.edn :version; .github/workflows/release.yml triggers on tags v* (verify step asserts tag == v) and workflow_dispatch; pod matrix builds 5 platforms; build job runs bb lint/test/oracle + semantic adapter pytest, bundles all platforms with pods, verifies linux-amd64 bundle; publish job needs tag ref, contents:write, and environment 'release' with required reviewer jpcosec (prevent_self_review=false). main is ahead of origin/main by 8 commits (no release ever published, no v* release tag exists).

## Goal

_Describe the concrete result this task must produce._

Publish kimun 2.0.0-alpha.1: push main, create and push tag v2.0.0-alpha.1, let release.yml build all platform bundles, approve the release environment deployment (owner-authorized, self-review allowed), and verify the GitHub Release carries tar.gz/zip bundles + SHA256SUMS for all 5 platforms.

## Scope

_State what is in scope and what is out of scope._

IN: git push of main and tag v2.0.0-alpha.1 only; GitHub Actions run of .github/workflows/release.yml; environment approval for publish job; verification via gh. OUT: code changes (stop and report if CI fails on code; do not fix forward silently), other tags, prerelease flags, publishing to any other channel.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Preflight: git status (only untracked docs/research/ and runs/research/2026-10-13/ expected; never add them); confirm HEAD includes 5bc7e782; confirm no tag v2.0.0-alpha.1 exists local/remote. 2) git push origin main. 3) git tag v2.0.0-alpha.1 HEAD; git push origin v2.0.0-alpha.1. 4) gh run list --workflow release.yml to get run id; gh run watch <id> --exit-status (long; pod matrix + full test suite in CI). 5) If publish job waits on environment approval: approve via gh api POST repos/jpcosec/kimun/actions/runs/<id>/pending_deployments with the environment id + reviewer (self-review allowed); re-watch to completion. 6) Verify: gh release view v2.0.0-alpha.1 --json assets,tagName,isPrerelease; download SHA256SUMS if needed. RAM guard: local machine runs no bb except none; CI is remote.

## Validation

_List the checks required before this task can close._

- gh release view v2.0.0-alpha.1 --json tagName,assets,url
- gh run view <run-id> --json conclusion

## Done When

_Name the observable condition that makes the task complete._

gh release view v2.0.0-alpha.1 shows assets for all 5 platforms (tar.gz, zip on windows) plus SHA256SUMS, and the release run conclusion is success.
