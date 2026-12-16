#!/bin/sh
# Cold-context reviewer over the muse harness, for `deskops review` (desk/runtimes/runtime-muse.md).
# deskops calls: muse_review.sh --system-prompt TEXT @INPUT. muse exec has no system-prompt flag,
# so the system prompt is prepended to the input in a temp prompt file. No shell, no writes.
set -eu
sys=""
input=""
while [ $# -gt 0 ]; do
  case "$1" in
    --system-prompt) sys="$2"; shift 2 ;;
    @*) input="${1#@}"; shift ;;
    *) shift ;;
  esac
done
[ -n "$input" ] && [ -f "$input" ] || { echo "muse_review: no @INPUT file" >&2; exit 2; }
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
{ printf '%s\n\n---\nINPUT:\n\n' "$sys"; cat "$input"; } > "$tmp"
muse exec --provider meta --disable-shell --disable-write --prompt-file "$tmp"
