# Sexta corrida del agente nuevo — 2026-12-29

Corrida sobre la rama del corte 4 sin integrar (`deskops/deskops-e-2c01b65aa5c6`, commit
`3a0a8619`), que lleva encima los cortes 1 a 3 ya en main: `doctor`/`check` separados, indexar un
hecho, la vigencia, y juzgar cada regla en su contexto con el choque como dato. Antes del ajuste
de paquetes instalados y guardas, que no toca el ejemplo. El agente se cortó una vez por límite
de uso y retomó; los tiempos no son comparables.

**Puntaje: 13 de 16** (antes 12). Sí: 1–5, 9–16. A medias: 6, 7, 8.

| Pregunta | Quinta | Sexta | Cómo |
|---|---|---|---|
| 1–5, 9–12, 14–16 | sí | sí | sin cambios; todas desde la tabla «by what you want to do» de `--help` |
| 13 | no | **sí** | `check api-de-pagos --context qa` sale 0: «qa is coherent about api-de-pagos: 1 rule judged, no clash»; dice qué contó y que no contó el OAuth de Producción |
| 6 | a medias | a medias | hoy QA cumple; el veredicto en las publicaciones 1 y 2 no existe (`not yet` en la ayuda). `--as-of` no sirve: juzga lo que se dice hoy |
| 7 | no | a medias | no hay vía directa. `eval --memory` + `assert-prop` + `validate-shapes` contesta `:conforms true`, que es un falso «aceptado»: la afirmación cae en `kimun.session` y la regla de qa no la cuenta. Con un rodeo propio (declarar `kimun.session` más general que qa) da el choque correcto |
| 8 | no | a medias | mismo rodeo; contesta bien que en Producción no rige ninguna regla |

## Lo que falta, en sus palabras

1. Probar un cambio sin hacerlo «es el hueco real». Pide `check --with '(forma)' --context qa` o un
   `assert-prop` con `:context`. El `:conforms true` del intento natural engaña si no se mira
   `:not-counted kimun.session`.
2. Juzgar una regla en una publicación pasada no existe: `check --publication 2 --context qa`.
3. `check` no dice qué estado inspeccionó (publicación o commit; `revision: null` en JSON).
4. Un hecho que ya no se dice no se encuentra desde hoy: hay que saber en qué publicación estaba.
5. Las IRIs para SPARQL y los nombres `vocab.*` para eval hay que deducirlos del export.
6. `eval --format text` sigue siendo EDN en una línea; los listados mezclan cientos de
   afirmaciones `vocab.*` con las del proyecto y descuadran los contadores.
7. El export RDF pierde la segunda posición de declaración y la publicación desde la que se dice;
   su selector dice `line=6,7` donde el resto dice «line 7».

## Lo que sigue de aquí

Las tres a medias piden dos cortes del plan: validar sobre el valor hipotético (C1) dentro de un
contexto, y juzgar sobre una publicación pasada (B3). El punto 3 es chico y va con cualquiera de
los dos.
