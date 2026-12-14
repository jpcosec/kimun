REFORMULACION

Propósito: crear una demo viva que valide las superficies actuales de kimun de punta a punta. Resultado: `scripts/tour_mutation.sh` ejecutable sobre un proyecto git temporal nuevo, más un transcript de evidencia en `runs/subagents/2026-12-13-tour/`. Repo: kimun. Límites: solo el script y la evidencia; prohibido tocar `src` o reescribir docs; si una superficie falla, STOP y reporte.

AMBIGUEDADES

1. "a kimun binary (KIMUN_BIN env or repo bin/kimun)" frente a "published alpha.2 bundle binary (/tmp/kimun-a2/... if present else HEAD bin/kimun)". Obliga a inventar precedencia y descubrimiento de ruta.
2. "fields get on a projection-linked doc if cheap". "if cheap" no define umbral; obliga a decidir coste y si se incluye.
3. "Mirror README five-minute tour + monitoring commands exactly". El README no está en el input; obliga a inventar los comandos.
4. "KIMUN_POD passthrough". No define variable ni semántica; obliga a inventar el mecanismo.
5. "init spec+declarations" y "stores seen/changed/sense/health". No da contenido ni argumentos; obliga a inventar el guion.
6. "printing step banners" y "expected anchors changed->mutated flow + sense/health ok lines". No fija formato ni cadenas exactas; obliga a inventarlas.
7. "fresh temp git project" con "committed edit". No define identidad git ni cómo commitear; obliga a inventarlo.

DRY-RUN

Lecturas: TaskDoc, README, commit `f43f4d03`, comprobar si existe `scripts/tour_mutation.sh`, `bin/kimun` y `/tmp/kimun-a2`. Cambios previstos: crear el script con `set -euo pipefail`, `mktemp`, `trap` (salvo `KEEP=1`), banners y pasos; escribir transcript. Dependencias: bash, git, binario alpha.2, shellcheck opcional. Validaciones futuras: `bash -n`, shellcheck si existe, ejecución doble y comprobar exit 0 y líneas anchors/sense/health. Sin ejecutar nada.

FUTURO

Un humano o coordinador confirma la disponibilidad del binario alpha.2 y las superficies del README; otro nodo revisor consume el transcript; un humano decide abrir tarea sobre `src` si alguna superficie falla. No son ambigüedades del encargo.
