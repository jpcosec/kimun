# El grupo `vocab` existía y no estaba en `--help` ni en `06`

Corte del 2026-12-14. `kimun vocab check|compile` está implementado en
`face/cli/commands/vocab.cljc` y en el dispatch de `main.cljc`, y lo diseña
`docs/v2/drafts/diseno-modelo-semantico-del-grafo.md`, pero `bin/kimun --help` —que el README
presenta como la lista de todos los grupos— no lo listaba, y la sección kernel/plugins de `06`
tampoco lo documentaba.

Se agregó la línea al `--help` (check/compile y sus opciones) y las filas en `06 ¶3` (kernel y
plugins), más `vocab` en la nota de vigencia y en el checker de superficie.

## Validación

- `vocab-check.txt`: `bin/kimun vocab check` — 20 vocabularios compilados (los declarados a
  mano, `scxml`, no entran), 0 desajustes, 0 fuentes viejas, todos `:ok` e isomorfos sin
  `:lost`; prefijos `dc dcat dcterms foaf geo oa odrl org owl prov qudt rdf rdfs schema sh
  sioc skos time vann vcard` (exit 0).
- `directed.txt`: `kimun.face.cli.main-test`, 7 pruebas, 42 aserciones, 0 fallos.
- `check_kernel_docs.py`: 16/16 comandos en la sección; `check_surface.py`: 18 grupos vigentes
  (incluye `vocab`), 11 retirados ausentes.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
