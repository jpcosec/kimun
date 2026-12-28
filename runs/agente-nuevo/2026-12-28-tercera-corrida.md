# Prueba del agente nuevo: tercera corrida (2026-12-28)

Otro agente sin contexto, mismo `encargo.md`, con kimun en `main` `f875c071` (T1, T2, publicaciones
visibles y la ayuda por tarea). Respuestas esperadas: `docs/v2/tests/agente-nuevo/preguntas.md`.

## Resultado: 10 de 16, igual que la segunda; cambia el camino

| # | Segunda | Tercera | Qué cambió |
|---|---|---|---|
| 1–5 | sí | sí | 1 comando (`--help`) antes de contestar; antes 2 y cinco comandos |
| 6 | a medias | a medias | la ayuda le dijo que no hay veredicto por publicación y cómo juzgarlo a mano |
| 7, 8 | no | no | la ayuda lo anuncia en tres lugares; concluyó «no pude» con 6 comandos (antes 12) |
| 9 | sí | sí | directo |
| 10, 12 | sí | sí | 0 comandos extra |
| 11 | a medias | a medias | `propagation-plan` no es un contrafactual |
| 13 | no | no | `help check` le explicó por qué: los hechos de todos los contextos juntos |
| 14, 15 | sí | sí | |
| 16 | no | no | la ayuda dice que no existe (L2 en curso) |

La ayuda por tarea no sumó preguntas: bajó los pasos y cambió «no encontré» por «kimun dice que
todavía no se puede». Las seis que faltan son capacidades, no descubribilidad: D9 (13, y vuelve
útiles 7 y 8), C1 con contexto (7, 8), validar en una publicación (6), un contrafactual de respaldo
(11) y la batería (16).

## Falso o engañoso en lo que kimun dice de sí mismo (sus palabras, resumidas)

1. `-o FILE` figura como opción «anywhere», pero con `eval` no escribe el archivo ni avisa; sale 0.
2. La portada dice «whether a rule holds: `kimun check NAME --context C`»; la salvedad de que mezcla
   contextos está en `help check`, no ahí.
3. `validate-shapes`, `check` y `operational-value` salen con 0 aunque reporten violación; solo
   `doctor` sale con 3. `operational-value … {:context "qa"}` devuelve `:context "qa"` y sugiere un
   juicio dentro de QA que no es tal.
4. `(propagation-plan PATH)` suena a «qué pasaría si edito» y solo mira ediciones ya hechas.
5. `kimun sparql` informa `:lost 33` sin decir qué se perdió.
6. `(certainty "prop:ID")` de una proposición que ya no existe da `nil`: no distingue «nunca
   existió» de «dejó de sostenerse».
7. `about --proposition` y `certainty` no dicen desde qué publicación vale cada respaldo; hay que
   deducirlo de los diff. `declare about --path` no muestra el texto citado ni las líneas.
