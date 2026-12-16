#!/bin/sh
# Cold-context reviewer over opencode + DeepSeek flash (free), for `deskops review`
# (desk/runtimes/runtime-opencode-deepseek-flash.md). Coordinator rule (2026-12-16): prefer
# opencode's free DeepSeek flash over pi --provider deepseek (billed) and never muse in pi.
# deskops calls: opencode_review.sh --system-prompt TEXT @INPUT. The system prompt is
# prepended to the input; opencode runs --pure (no plugins) in an empty temp dir, so it can
# neither read nor touch the repository.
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
[ -n "$input" ] && [ -f "$input" ] || { echo "opencode_review: no @INPUT file" >&2; exit 2; }
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
prompt="$(printf '%s\n\n(No uses herramientas: responde solo con texto a partir del INPUT.)\n\n---\nINPUT:\n\n' "$sys"; cat "$input")"
cd "$work"
opencode run --pure -m opencode/deepseek-v4.1-flash-free "$prompt"
