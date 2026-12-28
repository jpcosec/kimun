#!/usr/bin/env bash
# ¿Nombra el código del producto un conflicto lógico (dos cosas dichas que chocan en un contexto)?
# Lista, por componente, las líneas de src/ que dicen «conflict» o «contradic», y qué tipo de error nombran.
#   buscar-conflicto.sh   (desde cualquier directorio; lee components/ y bases/ de este checkout)
set -u
repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"
cd "$repo"
echo "# commit: $(git rev-parse --short HEAD)"
echo "## líneas por componente (src/, sin tests)"
grep -rniE "conflict|contradic" components/*/src bases/*/src --include=*.cljc --include=*.clj --include=*.cljs | cut -d/ -f1-2 | sort | uniq -c
echo "## tipos de error o claves que contienen la palabra"
grep -rnoiE ":[a-z./-]*(conflict|contradic)[a-z?!-]*" components/*/src bases/*/src --include=*.cljc --include=*.clj | sed 's/^[^:]*:[0-9]*://' | sort | uniq -c
echo "## «contradic» en src/"
grep -rniE "contradic" components/*/src bases/*/src --include=*.cljc --include=*.clj | wc -l
echo "## «:ambiguous» junto a «:candidates» (la forma de 14 §6) en src/"
grep -rnE ":candidates" components/*/src bases/*/src --include=*.cljc --include=*.clj | cut -d: -f1 | sort | uniq -c
echo "## dónde se levanta cada tipo que no es de escritura de archivos (una línea por tipo)"
for t in declare/relation-conflict declare/generated-conflict database/conflict plan/conflict include/conflict property-kind-conflict; do
  grep -rnE ":$t" components/*/src bases/*/src --include=*.cljc --include=*.clj | head -1 | cut -c1-230
done
