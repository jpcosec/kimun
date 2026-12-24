## REFORMULACION

- **Propósito:** que el paquete instalado encuentre el adaptador semántico a partir de `KIMUN_SEMANTIC_PYTHON`, y retirar por completo `stores ingest --from-v1`.
- **Resultado:** el paquete extraído ejecuta `kimun sparql` con el adaptador empaquetado (con test); no quedan menciones de `ingest` ni de `--from-v1` en código o docs vigentes; las líneas de Validation están en verde.
- **Repo:** `kimun` (`/home/jp/proyectos/kimun`), tarea `task.code`, estado `draft`, depende de `task-partir-rdf-por-lo-que-cada-parte-es`.
- **Límites:** no empaquetar Python ni sus dependencias; no leer el formato actual del store de sldb; no dejar alias para `--from-v1`.

## AMBIGUEDADES

1. "el mensaje de :semantic/unavailable dice cuál de los dos falta": no se define el texto del mensaje ni cómo distinguir "falta el paquete" de "falta el intérprete". Obligaría a inventar la redacción y la lógica de diagnóstico.
2. "adapter-dir usa esa variable si está, y si no, la ruta del checkout": no fija la precedencia entre `KIMUN_SEMANTIC_ADAPTER` y el checkout, ni el comportamiento si faltan ambos.
3. "copia los .py versionados de kimun_semantic y requirements.txt y .lock": no enumera los archivos ni dice si entran los tests.
4. "tras partir rdf: components/semantic-engine/src/kimun/semantic_engine/process.cljc": la ruta depende del resultado de la tarea previa. Si no está partida, no se sabe dónde editar.
5. "se salta si no hay intérprete, salvo en CI": no dice cómo detectar CI (variable, marca).
6. "sin acceso al checkout": no define cómo impedirlo en el test (mover el checkout, otro cwd, variable de entorno).
7. "docs vigentes": no distingue vigente de histórico, así que no se sabe qué menciones deben cambiarse.

## DRY-RUN

- **Lecturas:** `scripts/release.clj`; `process.cljc` (ruta según punto 4); `bin/kimun`; `docs/v2/08-distribucion.md`; `bases/cli` (`commands/stores.cljc`, `specs.cljc`, `main.cljc`); `python/kimun/ingest.py` y su test; `deps.edn`, `bb.edn`, `projects/*/deps.edn`; `python/README.md`; `docs/v2` 06 y 18; `release-test`.
- **Cambios previstos:** `release.clj` copia el adaptador y sus requisitos a `<paquete>/adapters/semantic`; los lanzadores exportan `KIMUN_SEMANTIC_ADAPTER`; `adapter-dir` aplica la precedencia del punto 2; el error de `:semantic/unavailable` distingue la causa. Se borran `components/sldb-v1`, el subcomando `ingest`, `--from-v1`, `ingest.py` con su test y sus menciones.
- **Dependencias:** la tarea de partir rdf debe estar cerrada antes de tocar `process.cljc`.
- **Validaciones futuras:** `bb lint`; `bb test kimun.cli.release-test kimun.cli.commands.stores-test kimun.cli.main-test`; `bb test kimun.semantic-engine kimun.rdf`; `bb test-python`; y el test del paquete extraído con `KIMUN_SEMANTIC_PYTHON`.

## FUTURO

- Decidir si las docs históricas o ADR conservan la mención a `--from-v1` (punto 7).
- Decidir cómo se detecta CI para el salto del test (punto 5).
- Decidir si los stores ya existentes con shards v1 se borran o se documentan como obsoletos.
- Decidir si la tarea se parte en dos (adaptador empaquetado y retirada de ingest), porque son objetivos independientes.
