# `(:propositions ask)`: las recetas pueden recorrer el proyecto en una pasada

Corte del 2026-12-14, salido de la evidencia de
`runs/subagents/2026-12-14-deskops-views-as-generate-recipes`: la receta del Board de deskops
llamaba `(:about ask)` una vez por tarea (47) sobre 25 143 proposiciones y tardaba ~33 s, por
encima del límite de 10 s por receta; había que subir `KIMUN_DECLARE_TIMEOUT_MS`.

## Qué se hizo

- `kimun.lib.declare.generate/ask-for`: el mapa `ask` gana `:propositions`, una función sin
  argumentos que devuelve las proposiciones del proyecto (el mismo vector que ya consultan
  `:about`/`:terms`, datos planos). Actualizado el docstring del namespace y
  `docs/v2/drafts/diseno-generar.md §2`.
- `test/kimun/lib/declare/generate_test.cljc`: la prueba de `ask` incluye
  `:n (count ((:propositions ask)))` y comprueba que es el total del proyecto y que las filas de
  `:about` salen de esos mismos datos; la prueba de aislamiento fija el mapa completo
  (`:about :about-path :members :terms :propositions :text`).

## Validación

- `directed.txt`: `kimun.lib.declare.generate-test`, 16 pruebas, 151 aserciones, 0 fallos.
- `mutation.txt`: quitando `:propositions` de `ask-for` (mutación temporal, restaurada con
  `diff`), fallan la prueba del mapa y la de la receta (1 failure, 1 error, exit 1).
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.

## Efecto medido

En la copia de deskops, el Board con una sola pasada (`generated-board.md` bytes idénticos,
`b22ad33d…`) corre **sin** `KIMUN_DECLARE_TIMEOUT_MS`: el límite por receta de 10 s ya alcanza.
El comando completo tarda ~21,5 s, pero eso es la lectura del proyecto (25 143 proposiciones),
no la receta. Detalle en
`runs/subagents/2026-12-14-deskops-views-as-generate-recipes/REPORT.md`.

## Límites

- `:propositions` devuelve el vector entero en cada llamada; la receta debe llamarlo una vez e
  indexarlo. No se ofrece consulta por relación ni proyección: si un proyecto crece mucho, ese
  es el siguiente corte.
- No cambia el aislamiento: la receta sigue viendo solo `ask`.
