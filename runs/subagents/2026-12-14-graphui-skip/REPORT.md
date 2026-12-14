# `test_graphui_plugin.py` fallaba con el binario real cuando falta el repo hermano

Corte del 2026-12-14, sobre `103b3710`. El docstring de
`python/tests/test_graphui_plugin.py` dice que se salta si falta cualquiera de las dos cosas:
binario real (`KIMUN_BIN`) o el repo hermano `kimun-plugin-graphui`. Solo estaba implementado
lo primero (el marcador `real`): con `KIMUN_BIN=bin/kimun` en este servidor, donde
`/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui` no existe, el módulo construía un lock
hacia rutas inexistentes y 3 pruebas fallaban con `declare/unknown-context` (no
`pkg/check` encontraba los paquetes bloqueados).

Se agregó un `pytest.mark.skipif(not PLUGIN_REPO.is_dir(), …)` al `pytestmark` del módulo.

## Validación

- `after.txt`: `KIMUN_BIN=$PWD/bin/kimun python -m pytest python/tests -q` → **73 passed,
  3 skipped** (los 3 de graphui, con motivo); antes: 3 failed, 73 passed.
- Sin `KIMUN_BIN` siguen saltando los `real` como antes (65 passed, 11 skipped).
