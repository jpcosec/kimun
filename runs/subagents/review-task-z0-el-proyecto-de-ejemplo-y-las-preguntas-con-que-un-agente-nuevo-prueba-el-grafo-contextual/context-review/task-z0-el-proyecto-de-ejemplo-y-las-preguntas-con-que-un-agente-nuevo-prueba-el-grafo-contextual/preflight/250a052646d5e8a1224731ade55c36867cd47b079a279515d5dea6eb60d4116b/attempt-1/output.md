## REFORMULACION

- **Propósito:** comprobar que un agente nuevo, sin contexto previo, usa el grafo contextual de forma satisfactoria (fase Z del plan `grafo-contextual-crab-sobre-datomic`).
- **Resultado:** un proyecto de ejemplo con el caso base (OAuth en QA, que pasa a SAML y luego se corrige el README) en tres revisiones reproducibles; preguntas de los cortes Z1 a Z4 con respuesta esperada; el encargo exacto del agente; y `resultado-base.md` con lo que kimun responde hoy a cada pregunta.
- **Repo:** `kimun`, ruta `docs/v2/tests/agente-nuevo/`.
- **Límites:** no tocar código del producto; no resolver lo que kimun hoy no pueda contestar.

## AMBIGUEDADES

1. Cita: "un proyecto de ejemplo chico con el caso base de la propuesta (README y configuración que dicen OAuth en QA…)". No se define el formato de la configuración ni los nombres de los anchorings; habría que inventarlos.
2. Cita: "una regla de modo único en el contexto QA si kimun la puede expresar". No se define qué es "modo único" ni su sintaxis; habría que inventarla.
3. Cita: "preguntas de cada corte Z1 a Z4". No se dice cuántas preguntas hay por corte ni cuál es el dato concreto que prueba cada una.
4. Cita: "cada pregunta tiene respuesta esperada verificable". No hay criterio de verificación definido.
5. Cita: "docs/v2 sobre cómo se declara un proyecto". No se indica el archivo; habría que elegirlo.
6. Cita: "un script que lo arma en un directorio temporal". No se indica el lenguaje ni si el script se ejecuta con `bb` o con otra herramienta.
7. Cita: "Validation: test -f … / bb lint". Ninguna validación comprueba que las tres revisiones se apliquen ni que las respuestas esperadas coincidan con `resultado-base.md`.

## DRY-RUN

Sin ejecutar nada:

- **Lecturas:** fase Z del README del plan; `kimun-spec-grafo-contextual.md` §6; `docs/v2/drafts/diseno-grafo-publicado-crab.md` §4; el documento de `docs/v2` sobre declaración de proyectos.
- **Cambios previstos:** crear en `docs/v2/tests/agente-nuevo/` el script, las plantillas de las tres revisiones, `preguntas.md`, `encargo.md` y `resultado-base.md`. No se modifica código del producto.
- **Dependencias:** binario de kimun del repo (para `resultado-base.md`); `bb` para el lint.
- **Validaciones futuras:** `test -f` sobre `preguntas.md` y `encargo.md`; `bb lint`; ejecutar el script en un directorio temporal y comprobar que produce las tres revisiones; contrastar cada respuesta esperada con la salida registrada en `resultado-base.md`.

## FUTURO

- Un humano decide la sintaxis de la regla de modo único, o si kimun no puede expresarla y eso queda documentado como hallazgo.
- Un humano fija el número de preguntas por corte y el criterio de verificación de las respuestas.
- Un humano elige el lenguaje del script.
- Un ejecutor futuro redacta los archivos y corre `resultado-base.md` con el kimun del repo.
