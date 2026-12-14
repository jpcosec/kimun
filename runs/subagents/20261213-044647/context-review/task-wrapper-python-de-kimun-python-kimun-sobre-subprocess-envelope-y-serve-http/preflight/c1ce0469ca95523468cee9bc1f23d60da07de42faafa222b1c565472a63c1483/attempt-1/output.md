## REFORMULACION

Encargo: crear el paquete Python importable `python/kimun` que envuelva el CLI de kimun mediante subprocess con `--format json` (envelope) y exponga las rutas HTTP de `serve` usando solo stdlib (`urllib`). Debe cubrir todos los nombres de la sección 6 de `docs/v2/18` en los módulos `cli`, `ingest`, `models`, `declare`, `packages`, `include`, `serve`, con `KimunError` mapeado desde tipo/mensaje/data del envelope y códigos de salida. Resultado: `python/pyproject.toml`, los ocho módulos y una suite pytest con binario falso (siempre) y smoke real condicionado a `KIMUN_BIN`. Repo: kimun, rutas `python/`. Límites: no tocar consumidores en SLDB_1, no reproducir rutas `sldb.*`, sin dependencias runtime fuera de stdlib, sin cambios Clojure salvo bloqueo por falta de `--format json` (entonces STOP y reportar).

## AMBIGUEDADES

1. «parse JSON stdout (last JSON object)»: no define delimitador ni qué hacer con logs previos; obligaría a inventar la estrategia de extracción.
2. «with --format json in the position sibling commands accept (verify against real binary --help per group)»: la posición no está fijada y verificarla exige el binario; obligaría a inventar orden de argumentos.
3. «POST render/eval/save/db-query as applicable — verify each route+method in code»: «as applicable» no delimita el conjunto; obligaría a inventar qué rutas incluir.
4. «version read from ../resources/VERSION if packaging allows else static 2.0.0a1 matching»: «if packaging allows» carece de criterio; obligaría a inventar la condición y la resolución de ruta.
5. «unless a missing --format json path blocks (then STOP and report)»: no define cuándo «blocks»; obligaría a inventar el umbral de parada.
6. «real smoke only when KIMUN_BIN env set (declare read on tmp project)»: no describe el proyecto temporal; obligaría a inventar su fixture.

## DRY-RUN

Lecturas: `docs/v2/18` §5-6, `docs/v2/06`, `src/kimun/face/errors.cljc`, `ops/envelope.cljc`, `face/http/routes.cljc:268-289`, `resources/VERSION`, `python/pyproject.toml` y tests. Cambios previstos: crear `pyproject.toml`, ocho módulos y cuatro tests con fixture de binario falso. Dependencias: docs citados, binario real solo para smoke, `VERSION`. Validaciones futuras: `python3 -m pytest python/tests -q` sin y con `KIMUN_BIN`, `bb lint`, importabilidad de todos los nombres de §6, ausencia de imports `sldb`. Nada ejecutado.

## FUTURO

Otro nodo/humano provee docs y binario real, decide el STOP ante `--format json` ausente, aprueba la versión estática y confirma que no se alteran consumidores SLDB_1; CI aporta `KIMUN_BIN`.
