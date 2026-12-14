# El smoke del jar en CI probaba babashka, no kimun

Corte del 2026-12-14. `.github/workflows/ci.yml` hacía
`bb --jar "$GITHUB_WORKSPACE/target/kimun.jar" --version`. Sin `--`, `bb` se queda con
`--version` y responde `babashka v1.13.x` (lo dice el README): el paso pasaba aunque el jar de
kimun no arrancara. Reproducido en local con el jar recién construido (`bb jar`): sin `--` sale
`babashka v1.13.219`; con `--` sale el envelope de kimun (`{:ok true :command "version"
:data {:version "2.0.0-alpha.1" ...}}`).

Se cambió el paso a `bb --jar ... -- --version | grep -q '"command" *: *"version"'`, que exige
el envelope de kimun y falla si no es el suyo. El smoke del bundle linux-amd64 de
`release.yml` (`bin/kimun --version`, exit 0) recibió el mismo `grep`, para que no pase por
imprimir otra versión.

## Validación

- `smoke.txt`: sin `--` imprime babashka; con `--` + grep exit 0 y el envelope de kimun con
  versión `2.0.0-alpha.1` y git `b063ab3e`.
- `check_ci_smokes.py` + `smokes.txt`: los dos smokes (`ci.yml` jar y `release.yml` bundle)
  llevan el grep; ambos YAML parsean. `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
- El CI de GitHub no se ha ejecutado aquí (sin red).
