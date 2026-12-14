## REFORMULACION
Encargo: crear `scripts/tour_mutation.sh`, una demo viva punta a punta que ejercite las superficies actuales de kimun (declare read/add/anchors/terms/about/members; stores seen/changed/sense/health; fields get/set; generate) sobre un proyecto git temporal limpio, usando un binario vía `KIMUN_BIN` o `bin/kimun`. Resultado: script con `set -euo pipefail`, banners por paso, limpieza con trap salvo `KEEP=1`, y transcripción de evidencia en `runs/subagents/2026-12-13-tour/`. Repo: `/home/jp/proyectos/kimun`. Límites: solo el script y su evidencia; prohibido tocar `src` (STOP+reporte si una superficie falla) y reescribir docs/README.

## AMBIGUEDADES
1. «fields get on a projection-linked doc if cheap»: no se define "cheap" ni cómo crear/vincular una proyección; obligaría a inventar criterio y pasos.
2. «published alpha.2 bundle binary (/tmp/kimun-a2/... if present else HEAD bin/kimun)»: ruta exacta y detección no especificadas; obligaría a inventar resolución y precedence.
3. «declare anchors before/after a committed edit (git-driven change detection)»: no se indica el mecanismo (commit, hash, mtime) ni aserciones esperadas; obligaría a inventar.
4. «Mirror README five-minute tour + monitoring commands exactly»: el README y la transcripción antigua no están en el bundle; obligaría a inventar comandos y salidas.
5. «KIMUN_POD passthrough»: semántica no definida; obligaría a inventar cómo se propaga.
6. Referencias (`scripts/tour_mutation.sh`, transcript, commit `f43f4d03…`) no vienen incluidas; solo se dispone del TaskDoc.
7. `summary` y `tags` vacíos: obligaría a inventar metadatos.

## DRY-RUN
Un ejecutor futuro leería README (tour/monitorización), `docs/v2/drafts/plan-producto.md:139`, transcripción antigua y flags reales del CLI; verificaría existencia de `/tmp/kimun-a2`. Escribiría el script con `mktemp -d`, trap, pasos: init+declaraciones, `declare read`, edición+commit y `declare anchors` antes/después, stores seen/changed/sense/health, about, add + read-back, fields get (si procede). Lo ejecutaría con alpha.2 y con HEAD, corregiría solo el script hasta verde, y guardaría transcripción. Validaciones futuras: `bash -n`, `shellcheck` si existe, `bash scripts/tour_mutation.sh` exit 0, flujo anchors changed→mutated y líneas sense/health ok visibles.

## FUTURO
Un humano debe aportar README/transcripción/binario o confirmar rutas; otro nodo (ejecutor) crea y corre el script y registra evidencia; el Board cierra el ritual; si una superficie falla, se deriva STOP+reporte al dueño de `src`.
