# `08 §6` describía workflows más viejos que los de hoy

Corte del 2026-12-14. `docs/v2/08-distribucion.md §6` decía que CI corría `bb --jar
target/kimun.jar --version` (sin `--`, que probaba babashka, corregido en este mismo día) y que
release hacía `bb lint && bb test` sin oracle; no mencionaba `bb pod`, `bb semantic-env`, los
tests pytest del adaptador, `bb test-python`, la matriz de pods de 5 plataformas, la
verificación del bundle linux-amd64 ni que `publish` va en `environment: release`.

Reescrito según `.github/workflows/ci.yml` y `release.yml`: pasos de CI, jobs `pod`/`build`/
`publish` de release, gate de tag y smoke del jar/con pod con el grep del envelope.

## Validación

- `check_workflows.py` + `diff.txt`: el texto menciona `bb pod`, `bb semantic-env`,
  `bb test-python`, `bb oracle`, `-- --version | grep` y `environment: release`; `release.yml`
  parsea con jobs `pod/build/publish`, matriz de 5 pods y `bb test-python`; no queda el smoke
  viejo; 0 fallos.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
