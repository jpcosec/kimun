# Los huérfanos de `declare generate` ya existían; la documentación decía que no

Corte del 2026-12-14. `docs/v2/drafts/diseno-generar.md §4` decía «Qué hacer con un archivo
generado cuya declaración desapareció (hoy: nada; nada se borra solo)» y §5 cerraba con «un
archivo generado cuya declaración desapareció no se detecta ni se borra». No es cierto:
`declare generate` los detecta (estado `:orphan`, lista `:orphans`, `--check` falla con
`declare/generated-differs` exit 3) y nunca los borra solo. El inventario de la CLI
(`docs/v2/06-superficies-y-cli.md`, fila `declare generate`) tampoco lo decía.

## Qué se corrigió

- `docs/v2/06-superficies-y-cli.md`, fila `declare generate`: los estados incluyen `:orphan`, la
  data incluye `:orphans [rutas]`, y el párrafo de `--check` nombra `:orphan` y explica la
  detección (manifiesto `.kimun/generated-manifest.edn` y, sin store, las declaraciones de
  `git HEAD`).
- `docs/v2/drafts/diseno-generar.md` §4: el punto pasa a resuelto y dice cómo. §5: el párrafo
  final deja de afirmar que no se detecta y remite a la prueba y a la decisión 55 (nada se
  borra solo).

No se cambió código: el comportamiento ya estaba y su prueba es
`test/kimun/face/cli/generate_orphans_test.cljc`.

## Validación

- `directed.txt`: `kimun.face.cli.generate-orphans-test`, 2 pruebas, 14 aserciones, 0 fallos;
  cubre detección por `git HEAD`, por manifiesto sin git, `:orphans` en la data del fallo de
  `--check` y que el archivo se conserva.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
