## REFORMULACION

- **Propósito:** que el paquete instalado (`~/.local/kimun-2.0.0-alpha.1`) ejecute el adaptador semántico con `KIMUN_SEMANTIC_PYTHON`, y retirar `stores ingest --from-v1` (decisión de JP, 2026-12-24).
- **Resultado:** `release.clj` copia `kimun_semantic` y los requisitos a `<paquete>/adapters/semantic`; los lanzadores exportan `KIMUN_SEMANTIC_ADAPTER`; `adapter-dir` usa esa variable y, si no existe, la ruta del checkout. El error `:semantic/unavailable` indica qué falta. Se borra el lector v1 y sus menciones, y `release-test` prueba el paquete extraído.
- **Repo:** `/home/jp/proyectos/kimun`.
- **Límites:** no empaquetar Python ni sus dependencias; no leer el formato actual del store de sldb.

## AMBIGUEDADES

1. "el paquete instalado ~/.local/kimun-2.0.0-alpha.1" frente a "El paquete extraído corre el adaptador": no dice si hay que reinstalar el paquete de `~/.local` o basta con validar el artefacto. Obligaría a inventar el procedimiento de instalación.
2. "con KIMUN_SEMANTIC_PYTHON puesto al intérprete del repo": no define la ruta concreta ni qué pasa si `adapters/semantic/.venv` no existe en CI.
3. "se salta si no hay intérprete, salvo en CI": no define cómo se detecta CI. Obligaría a elegir una variable de entorno.
4. "(tras partir rdf …)" con `depends_on: task-partir-rdf-por-lo-que-cada-parte-es`: el input no dice si esa tarea está cerrada. Sin ella no se sabe en qué estado queda `process.cljc`.
5. "los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra": solo llega el TaskDoc. `pills`, `atoms` y `files` están vacíos, y los rituales, `references` y la tarea dependiente no se adjuntan. Su contenido no puede darse por leído.

## DRY-RUN

Hipotético, sin ejecutar nada.

- **Lecturas:** `scripts/release.clj`; `process.cljc` (`adapter-dir`); `bases/cli` en `commands/stores.cljc`, `specs.cljc` y `main.cljc`; `python/kimun/ingest.py` y su test; `deps.edn`, `bb.edn`, `projects/*/deps.edn`, `python/README.md`; `docs/v2` 06, 08 y 18.
- **Cambios previstos:** `release.clj` copia `adapters/semantic` y genera lanzadores con `KIMUN_SEMANTIC_ADAPTER`; `adapter-dir` prioriza esa variable; se ajusta el mensaje de `:semantic/unavailable`; se borran `components/sldb-v1`, `ingest`, `--from-v1`, `ingest.py` con su test y sus menciones; se añade el test en `release-test`.
- **Dependencias:** `task-partir-rdf-por-lo-que-cada-parte-es`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.cli.release-test kimun.cli.commands.stores-test kimun.cli.main-test`; `bb test kimun.semantic-engine kimun.rdf`; `bb test-python`.

## FUTURO

- Un humano debe confirmar si la tarea de partir rdf está cerrada.
- Un humano debe fijar el criterio de detección de CI y la forma de reinstalar el paquete de `~/.local`.
- El ejecutor debe producir los tests y el commit que exige `closeout_evidence`.
