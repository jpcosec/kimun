REFORMULACION
Propósito: entregar el paquete Python importable `python/kimun` que envuelve el CLI de kimun (subprocess + envelope JSON) y las rutas de `serve` (urllib, solo stdlib), cubriendo todos los nombres de docs/v2/18 §6. Resultado: módulos `cli, ingest, models, declare, packages, include, serve`, con `KimunError` como única traducción de error/exit, más suite pytest con binario falso y smoke real condicionado a `KIMUN_BIN`. Repo: kimun, superficie `python/…`. Límites: no modificar repos consumidores en SLDB_1, no reproducir rutas `sldb.api`, no tocar Clojure salvo que falte una ruta `--format json` (entonces STOP y reportar); runtime solo stdlib.

AMBIGUEDADES
1. «Read docs/v2/18 sections 5-6 + envelope/exit contract in docs/v2/06 and src/kimun/face/errors.cljc + ops/envelope.cljc shapes»: esos archivos no están en el bundle; reproducirlos obligaría a inventar la superficie exacta y los códigos de exit.
2. «POST render/eval/save/db-query as applicable — verify each route+method in code» choca con `serve.py`, que usa `GET /render`; fijar el método obligaría a inventar.
3. «find binary (arg/env KIMUN_BIN/PATH 'kimun')» omite el fallback `bin/kimun` que sí implementa `cli.py`; fijar la precedencia exacta exigiría inventar.
4. «version read from ../resources/VERSION if packaging allows else static 2.0.0a1»: `resources/VERSION` no aparece en el input; saber si existe/parsea obligaría a inventar.
5. «tests/{test_cli,test_ingest,test_declare,test_serve}.py» no lista `test_real_binary.py` ni `test_surface.py`, presentes en el bundle; su inclusión en el alcance queda indeterminada.
6. «bb lint» no define alcance ni si cubre `python/`; asumirlo obligaría a inventar.

DRY-RUN
Lecturas: TaskDoc, `python/pyproject.toml`, `README.md`, módulos y tests listados. Cambios previstos: crear/ajustar los ocho módulos y los tests; fijar versión y deps en pyproject. Dependencias: `pytest`, intérprete ≥3.9, binario kimun real solo si `KIMUN_BIN` está definido. Validaciones futuras: `python3 -m pytest python/tests -q` (verde sin `KIMUN_BIN`), repetir con `KIMUN_BIN=…`, `bb lint`, comprobar importabilidad §6 y ausencia de imports `sldb`. Nada se ejecuta aquí.

FUTURO
Otro nodo debe aportar docs/v2/18, docs/v2/06 y `errors.cljc`/`routes.cljc`, o confirmar la superficie; un humano decide el fallback de binario, el método de `/render` y si `bb lint` es criterio bloqueante; el ejecutor solo reporta STOP si falta una ruta `--format json`.
