# Prueba de que `--help` lista todos los grupos y opciones

Corte del 2026-12-14. Los cortes anteriores encontraron `vocab` ausente de `--help` y luego
`--by/--entry`, `--proposition`, las opciones de `pkg new`, `--author/--url/--rdf-format` y las
formas largas `--output/--file`. Para que no vuelva a pasar, `main-test` gana
`usage-lists-every-group-and-option`: recorre `main/groups` (claves del dispatch) y
`main/group-specs` (cada opción que acepta un grupo) y exige que estén en `main/usage`.

## Validación

- `directed.txt`: `kimun.face.cli.main-test`, 8 pruebas, 112 aserciones, 0 fallos.
- `mutation.txt`: quitando la línea de `vocab` de `usage` (mutación temporal, restaurada con
  `diff`), la prueba nueva falla (varias aserciones: grupo `vocab` y sus opciones); exit 1.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Límite

Comprueba los grupos del dispatch y las opciones de `group-specs`; no las opciones globales
(`--store --format --actor --debug --wait`, que están en `args/spec`), aunque hoy también están
en `usage`.
