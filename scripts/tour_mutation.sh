#!/usr/bin/env bash
# The living tour: declarations, anchors over git, monitoring, and one write, end to end.
#
# It is the README's "Five-minute tour" and "Monitoring with git" made runnable, on a fresh
# temporary project, against whatever `kimun` binary you point it at:
#
#   scripts/tour_mutation.sh                 # this checkout's bin/kimun
#   KIMUN_BIN=/path/to/kimun scripts/tour_mutation.sh
#   KEEP=1 scripts/tour_mutation.sh          # keep the temp project and print its path
#
# Every step prints a banner and its envelope; the first step that fails stops the tour
# (`set -euo pipefail`), so the exit code is the tour's verdict. Nothing here builds kimun:
# the binary is taken as given (`docs/v2/01`, `docs/v2/drafts/plan-producto.md:139`).

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# ---------------------------------------------------------------- the binary under test
BIN="${KIMUN_BIN:-$REPO_ROOT/bin/kimun}"
if [ ! -x "$BIN" ]; then
  echo "tour: no executable kimun at $BIN (set KIMUN_BIN or build/point at the repo's bin/kimun)" >&2
  exit 2
fi
BIN="$(cd "$(dirname "$BIN")" && pwd)/$(basename "$BIN")"

# `bin/kimun` reads Markdown through the tree-sitter pod; a published bundle carries its own.
if [ -z "${KIMUN_POD:-}" ] && [ -x "$REPO_ROOT/pods/treesitter/target/release/pod-kimun-treesitter" ]; then
  export KIMUN_POD="$REPO_ROOT/pods/treesitter/target/release/pod-kimun-treesitter"
fi

step() { printf '\n== %s\n' "$*"; }
run() { printf '$ kimun %s\n' "$*"; "$BIN" "$@"; }

fail() { printf 'tour: %s\n' "$*" >&2; exit 1; }

# assert_json NEEDLE ARGV... - runs the same command as JSON and fails the tour unless the
# envelope contains NEEDLE. The text run above is for the reader; this is the check.
assert_json() {
  local needle="$1"
  shift
  local out
  if ! out="$("$BIN" --format json "$@")"; then
    fail "kimun $* exited non-zero"
  fi
  if ! printf '%s' "$out" | grep -qF -- "$needle"; then
    # fixed-string match: a needle like `"files" : [ ]` is not a regex
    printf '%s\n' "$out" >&2
    fail "kimun $*: expected $needle"
  fi
  printf '   [ok] %s -> %s\n' "$*" "$needle"
}

# ---------------------------------------------------------------- a fresh project
PROJECT="$(mktemp -d "${TMPDIR:-/tmp}/kimun-tour-XXXXXX")"
cleanup() {
  if [ "${KEEP:-0}" = "1" ]; then
    printf '\n== kept project: %s\n' "$PROJECT"
  else
    rm -rf "$PROJECT"
  fi
}
trap cleanup EXIT

cd "$PROJECT"
printf '\n== project %s\n== binary %s\n== KIMUN_POD %s\n' "$PROJECT" "$BIN" "${KIMUN_POD:-(unset)}"
"$BIN" --version >/dev/null || fail "the binary does not answer --version"
mkdir -p kimun docs
git init -q .
git config user.email tour@example.org
git config user.name "kimun tour"

printf '# Spec\n\n## Cache\n\nThe cache is derived and may be deleted.\n' > docs/spec.md

step "declarations: two files, no store"
cat > kimun/base.clj <<'CLJ'
(ns base "Relations every context of this project can use.")
(relation isa "A is an instance of the class B.")
(relation anchors "A is the text that B stands on.")
(relation decides "A is a decision about B.")
CLJ
cat > kimun/decisiones.clj <<'CLJ'
(ns decisiones "Decisions of the project." (:require [base :refer [isa anchors decides]]))
(isa (files "docs/**/*.md") Doc.spec)
(anchors cache-decision (at "docs/spec.md" ["Spec" "Cache"]))
(decides cache-decision Cache)
CLJ
git add -A && git commit -qm init

step "declare read: the project's propositions, each with its file and line"
run declare read --format text

step "declare anchors --since HEAD: the anchor is :anchored, and no file is opened"
run declare anchors --since HEAD --format text
assert_json '"status" : "anchored"' declare anchors --since HEAD
assert_json '"opened" : false' declare anchors --since HEAD

step "edit the anchored text: git says the file changed"
sed -i 's/may be deleted/can be deleted/' docs/spec.md

step "declare anchors --since HEAD again: now :mutated, kimun opened it"
run declare anchors --since HEAD --format text
assert_json '"status" : "mutated"' declare anchors --since HEAD
assert_json '"opened" : true' declare anchors --since HEAD
assert_json '"mutated" : 1' declare anchors --since HEAD

step "stores seen --set HEAD: the pointer to what has been looked up"
git add -A && git commit -qm 'edit the anchored text'
run stores seen --set HEAD --format text

step "stores changed: git diff since the pointer, with the anchors on those paths"
run stores changed --format text
assert_json '"files" : [ ]' stores changed

step "stores sense --once: certainty, consequences and the git changes"
run stores sense --once --format text

step "stores health: one verdict"
run stores health --format text
assert_json '"verdict" : "ok"' stores health

step "declare about Cache: what the declarations say about a term"
run declare about Cache --format text

step "declare about --path: the same question from a file's side"
run declare about --path docs/spec.md --format text

step "declare terms and members: the vocabulary the project uses"
run declare terms --format text
run declare members 'docs/**/*.md' --format text

step "declare add: one more decision, signed, into the declaration file"
run declare add --to kimun/decisiones.clj '(decides cache-decision Spec.format)' --format text
# The text run above already wrote the form, so asking again adds nothing: `added: false` is
# the surface saying the file already declares it (never a second copy).
assert_json '"added" : false' declare add --to kimun/decisiones.clj '(decides cache-decision Spec.format)'

step "declare read again: the new proposition is in the project"
run declare read --format text
assert_json '"propositions" : 4' declare read

step "declare anchors after the write: the new decision is anchored by file and line"
run declare anchors --format text

step "done: every surface of the tour answered"
printf 'TOUR OK\n'
