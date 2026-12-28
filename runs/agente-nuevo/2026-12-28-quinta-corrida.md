# Prueba del agente nuevo: quinta corrida (2026-12-28)

Otro agente sin contexto, mismo `encargo.md`, con kimun en `main` después de `declare without` y de
las salidas en texto (`610cfa2d`). Respuestas esperadas: `docs/v2/tests/agente-nuevo/preguntas.md`.

## Resultado: 12 de 16

| # | Cuarta | Quinta | Qué cambió |
|---|---|---|---|
| 1–5 | sí | sí | las salidas en texto se leen: pegó tablas de kimun tal cual |
| 6 | a medias | a medias | juzgada a mano; kimun no valida en una publicación pasada |
| 7, 8 | no | no | probar sin escribir dentro de un contexto no existe |
| 9, 10 | sí | sí | |
| 11 | a medias | **sí** | `declare without --path README.md --proposition ID`, 0 comandos extra |
| 12 | sí | sí | ahora con la parte, la línea y el texto de lo que la respaldaba |
| 13 | no | no | las tres comprobaciones dicen que QA viola su regla |
| 14, 15 | sí | sí | la 14 con `graph export --rdf trig --context qa > archivo`, sin script |
| 16 | sí | sí | el agente la llamó «a medias» porque 24 de 30 filas no tienen caso; la respuesta esperada (una fila por lenguaje y nivel, y qué falta) la dio entera |

Es el techo sin la decisión D9: 6, 7, 8 y 13 dependen de qué hechos ve una regla de un contexto.
En sus palabras: «Con esos dos [validar en una publicación con los hechos de un contexto; probar una
afirmación en un contexto sin escribirla], las 16 salían directo del `--help`».

## Falso, engañoso o difícil de leer (sus palabras, resumidas)

1. `check`, `doctor` y `validate-shapes` dan una violación de `qa/ModoUnico` que es un falso
   positivo; `kimun doctor` sale con error en un proyecto que está bien (D9).
2. `(certainty "prop:b2db2b871cde")` con el id corto contesta `:never-said`, que es falso; con el id
   completo, `:not-said`. La ayuda dice «ID: whole or shortened», y solo vale para
   `declare about --proposition`.
3. `check api-de-pagos --context produccion` sale 0 con `:value :unknown, :shapes []` y dentro de
   `:results` trae la violación de `qa/ModoUnico`.
4. `assert-prop` con cadenas falla con `graph/bad-object-kind` sin sugerir símbolos.
5. `eval`, `check` y `doctor` en `--format text` siguen siendo un volcado EDN en una línea.
6. La convención de líneas del export (`line=6,7`) solo se explica en `:lines-counted`, no en el
   archivo que entrega `graph export`.
7. `declare about --path` mezcla las afirmaciones `dice` con los hechos en una misma tabla.
