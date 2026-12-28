# Prueba del agente nuevo: segunda corrida (2026-12-28)

Otro agente sin contexto, mismo `encargo.md`, con kimun en `ea13014a` (T1, T2 y las publicaciones
visibles). Respuestas esperadas: `docs/v2/tests/agente-nuevo/preguntas.md`. Unas 55 invocaciones de
kimun.

## Resultado: 10 de 16 (línea base: 5)

| # | Corte | Línea base | Ahora | Qué pasó |
|---|---|---|---|---|
| 1 | Z1 | sí | sí | |
| 2 | Z1 | sí | sí | ahora con `publications show 3` |
| 3 | Z1 | no | sí | `publications show 2 --context qa` |
| 4 | Z1 | no | sí | `publications diff 1 2`: causa, altas, bajas y fuente perdida |
| 5 | Z1 | no | sí | `publications diff 2 3` |
| 6 | Z1 | no | a medias | contó los modos por publicación; kimun no da veredicto de regla en una publicación |
| 7 | Z2 | no | no | `assert-prop` cae en `kimun.session`; no hay modo de prueba en `declare add` |
| 8 | Z2 | no | no | ídem; infirió que Producción no tiene regla |
| 9 | Z2 | sí | sí | `stores changed --since HEAD`, `publications` sigue en 3 |
| 10 | Z3 | a medias | sí | respaldo con parte, lector y publicación en que se leyó; la revisión la armó cruzando con los dos diff |
| 11 | Z3 | a medias | a medias | inferencia; el antecedente simétrico sí lo muestra kimun (OAuth perdió una fuente y siguió) |
| 12 | Z3 | a medias | sí | dejó de sostenerse en la 3; se apoyaba en README y config en la 1, solo README en la 2 |
| 13 | Z3 | no | no | las cuatro comprobaciones dicen que QA viola (mezcla ambientes); solo una consulta SPARQL suya da «cumple» |
| 14 | Z4 | sí | sí | |
| 15 | Z4 | sí | sí | |
| 16 | Z4 | no | no | la batería no existe |

Encontró las publicaciones al segundo comando (`--help`, luego `publications`); 1 a 5 salieron con 5
comandos. En la línea base ahí se fue la mayor parte del tiempo.

## Lo que sigue bloqueando

1. **Probar un cambio sin escribirlo, en un contexto** (7, 8): 12 comandos sin encontrarlo. Esperaba
   un `--dry-run` o `--check` en `declare add` que conteste «rechazado por qa/ModoUnico». (C1, C2.)
2. **La validación mezcla ambientes** (13, y hace inútil 7 y 8): D9, con su diseño en
   `docs/v2/drafts/diseno-reglas-por-contexto.md`; espera la decisión de JP.
3. **Validar la regla de un contexto en una publicación** (6): esperaba `publications check N`.
4. **El respaldo no trae la publicación en una sola respuesta** (10): hay que cruzar con los diff.
5. **La batería de lenguajes** (16): L2.
6. **La ayuda**: una pantalla de 110 líneas; `K <grupo> --help` repite la misma línea; lo demás está
   en `(sdk-catalog)`, 89 formas en una línea. Pide ayuda por tarea. (Z5.)

Defectos sueltos que vio: `vocab check` falla con salida 0; `check --context C` toma las formas de C
y los hechos de todos; un grupo desconocido contesta JSON aunque se pida texto; en la publicación 2
OAuth-QA conserva `:declared-at "kimun/qa.clj:25"` aunque ya perdió esa fuente; `stores changed` sin
`--since` falla con «no pointer yet».
