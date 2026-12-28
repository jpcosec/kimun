# Prueba del agente nuevo: cuarta corrida (2026-12-28)

Otro agente sin contexto, mismo `encargo.md`, con kimun en `main` después de `kimun languages` y de
los arreglos de la tercera corrida (`255c9645`). Respuestas esperadas:
`docs/v2/tests/agente-nuevo/preguntas.md`.

## Resultado: 11 de 16

| # | Tercera | Cuarta | Qué cambió |
|---|---|---|---|
| 1–5 | sí | sí | la 1 sale de un comando, con texto y líneas (`declare about --path`) |
| 6 | a medias | a medias | juzgada a mano; kimun no valida en una publicación pasada |
| 7, 8 | no | no | probar sin escribir dentro de un contexto no existe |
| 9 | sí | sí | |
| 10 | sí (3 comandos y deducción) | sí (1 comando) | `declare about --proposition`: archivo, parte, líneas, texto y publicación de cada respaldo |
| 11 | a medias | a medias | sigue siendo inferencia: no hay contrafactual |
| 12 | sí | sí | `certainty` contesta `:not-said` con desde cuándo, hasta cuándo y con qué fuentes |
| 13 | no | no | `check --context qa` sale con 3 y dice «judged with the facts of every context together» |
| 14, 15 | sí | sí | |
| 16 | no | **sí** | `kimun languages`, 0 comandos extra: 2 passed, 3 failed, 1 inapplicable, 24 untested |

Comandos antes de saber cómo contestar: 1 para lectura y tiempo, 0 extra para «por qué se sostiene»
y para otros lenguajes.

Lo que falta son capacidades: D9 (13, y vuelve útiles 7 y 8), probar sin escribir en un contexto
(7, 8), validar en una publicación (6) y un contrafactual de respaldo (11).

## Falso, engañoso o difícil de leer (sus palabras, resumidas)

1. `check --context qa` da violación hoy aunque QA tenga un solo modo; la ayuda lo dice, el nombre
   `--context` sugiere lo contrario (D9).
2. `--format text` no es «the one to read» salvo en `languages`, `check` y `doctor`: son mapas EDN
   en una línea de miles de caracteres.
3. `:declared-at` de la proposición OAuth de qa en la publicación 2 sigue listando el lector de
   `config/qa.yaml` aunque el diff dice `:sources-lost`; no hay `:declared-at-lost`.
4. Dos convenciones de líneas: el export RDF dice `line=6,7` para lo que `declare about` llama
   `:lines [7 7]`.
5. `summary` de `eval` (`{:relations 332, :propositions 3397 …}`) en cada respuesta es ruido.
6. Sacar el TriG a un archivo cuesta: viene como string escapado en JSON y `eval` rechaza `-o`.
7. `languages` recorta la columna «what happened» con «…» y cita rutas internas y nodos del plan
   que quien llega sin contexto no puede consultar.
8. Una proposición que ya no se dice da `backing: []`: el historial da archivos, no parte ni líneas.
9. `eval '(validate-shapes)'` sale 0 con `:conforms false` (documentado).
