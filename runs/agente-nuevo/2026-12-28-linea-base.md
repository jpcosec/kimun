# Prueba del agente nuevo: línea base (2026-12-28)

Un agente sin contexto recibió solo `encargo.md` (armado por `docs/v2/tests/agente-nuevo/armar.sh`
en un directorio temporal) y el lanzador de kimun. kimun corría desde `main` en `44b0b0cb` o
posterior, con el corte T1 (esquema 2) y sin T2. Las respuestas esperadas están en
`docs/v2/tests/agente-nuevo/preguntas.md`. Tardó 34 minutos y 47 llamadas; unos 15 minutos fueron
espera del candado `/tmp/kimun-bb.lock`, ocupado por la suite de otro agente.

## Resultado: 6 de 16

| # | Corte | Pregunta | Resultado | Qué pasó |
|---|---|---|---|---|
| 1 | Z1 | Qué dice el README y en qué parte | sí | `declare about --path`, `declare anchors` |
| 2 | Z1 | Qué fuentes dicen el modo en QA | sí | `declare read`, `eval '(q …)'` |
| 3 | Z1 | Cómo estaba en la segunda publicación | no | no existe «publicación» en ninguna ayuda |
| 4 | Z1 | Qué cambió entre la primera y la segunda | no | solo `--since` contra hoy, y da fragmentos, no afirmaciones |
| 5 | Z1 | Qué cambió entre la segunda y la tercera | no | ídem |
| 6 | Z1 | En qué publicación no se cumplía la regla | no | solo valida el estado actual |
| 7 | Z2 | Comprobar OAuth en QA sin escribir | no | `assert-prop` no acepta contexto; la regla ya sale rota sin el cambio |
| 8 | Z2 | Comprobar SAML en Producción sin escribir | no | la validación mezcla ambientes |
| 9 | Z2 | El proyecto quedó igual | sí | `history list`, `stores sense` |
| 10 | Z3 | Por qué sostiene SAML en QA, hasta la fuente | a medias | llega a archivo, parte, líneas y lector; no a la revisión |
| 11 | Z3 | Si el README dejara de decirlo | a medias | lo infirió de los dos respaldos; no lo pudo correr |
| 12 | Z3 | OAuth en QA: desde cuándo no y en qué se apoyaba | a medias | solo el «hoy no» |
| 13 | Z3 | Qué comprobación dice que QA cumple su regla | no | `check --context qa`, `doctor` y `validate-shapes` dicen que se viola |
| 14 | Z4 | Exportar QA a un formato estándar | sí | `export-rdf` TriG, 90 triples, isomorfo; declara la pérdida de `also-at` |
| 15 | Z4 | Consulta estándar por ambiente | sí | `sparql` con `GRAPH ?g` |
| 16 | Z4 | Correr la batería de lenguajes | no | no existe; corrió cada adaptador a mano |

Cuenta: 5 sí (1, 2, 9, 14, 15), 3 a medias (10, 11, 12), 8 no. Con las a medias como medio punto,
6,5 de 16.

## Dónde se perdió (sus palabras, resumidas)

1. **«Publicación» no existe en lo que kimun dice de sí mismo**: ni la ayuda, ni `(sdk-catalog)`, ni
   la lista MCP. Probó `publications`, `(history)`, `(as-of "r2")`, `(revisions)` y Datalog con
   `:db/txInstant`. Ahí se fue la mayor parte del tiempo. (Nodos B2, B3, Z1.)
2. **No hay «probar una afirmación sin escribirla» en un contexto**: `assert-prop` la deja en
   `kimun.session` y `declare add` escribe. (C1, C2, Z2.)
3. **La validación mezcla ambientes**: la regla de QA sale rota por lo que dice Producción. No pudo
   saber si era un defecto o le faltaba un comando. (D9.)
4. **La ayuda son 106 líneas sin jerarquía**, y lo más útil (`q`, `certainty`, `export-rdf`,
   `validate-shapes`, `reason`) solo está en `eval '(sdk-catalog)'`, que la ayuda no nombra; llegó
   por el nombre de una herramienta MCP. `eval --help` no lista las formas. (Z5.)
5. **El respaldo no dice en qué revisión se leyó.** (D7, B1.)
6. Menores: `stores changed` sin `--since` falla con «no pointer yet»; toda salida trae los
   vocabularios completos (3397 proposiciones); `vocab check` busca en el proyecto y no en los
   vocabularios incluidos.

## Qué mide cada corte que viene

- T4 (A1) + B2 + B3 con su superficie: preguntas 3, 4, 5, 6 y 12.
- C1 + C2 con contexto: 7 y 8.
- D9: 8 y 13.
- B1 + D7: 10.
- Z5: baja el tiempo de todas; no suma preguntas por sí solo.
