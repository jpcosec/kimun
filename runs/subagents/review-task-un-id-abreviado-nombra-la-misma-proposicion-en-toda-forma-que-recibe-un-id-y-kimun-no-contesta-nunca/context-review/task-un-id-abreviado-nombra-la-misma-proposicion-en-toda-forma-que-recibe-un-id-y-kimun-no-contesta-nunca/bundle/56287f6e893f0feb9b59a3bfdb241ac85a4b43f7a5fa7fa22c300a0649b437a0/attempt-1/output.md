## REFORMULACION

- **Propósito:** que todo comando o forma que recibe un id de proposición acepte el id abreviado que kimun muestra (6 caracteres o más) y resuelva la misma proposición, incluso una que ya no se dice.
- **Resultado esperado:**
  - Si varios ids coinciden, responder `proposition/ambiguous` con los candidatos.
  - Responder `:never-said` solo si ninguna publicación ni la sesión tiene la proposición.
  - El error de `assert-prop` con cadena indica qué se esperaba y cómo escribirlo.
  - La respuesta de `check` para un contexto sin reglas propias no trae resultados ajenos, o indica de qué contexto son.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** resolución de ids en `certainty`, `backing`, `backing-without`, `operational-value`, `declare about/without` y demás formas del catálogo; mensaje de `assert-prop`; respuesta de `check`; ayuda y tests. Fuera: qué hechos ve una regla de un contexto (decisión D9), texto de `eval`/`doctor` y atributos de sentido o verdad.

## AMBIGUEDADES

1. «"una sola función para todas las formas"» / «"Reusar la resolución de prefijos que ya tiene declare about --proposition"»: el input no dice en qué función ni módulo vive esa resolución. Obligaría a inventar la ubicación y la firma.
2. «"el componente dueño"» / «"El componente command está en el tope de tamaño del lint"»: no se nombra el componente dueño de la resolución. Obligaría a elegirlo.
3. «"6 caracteres o más"» / «"el id de 12 caracteres que las respuestas en texto muestran"»: no se define qué pasa con prefijos de menos de 6 caracteres. Obligaría a inventar el error.
4. «"dice de cuál contexto son"» / «"no trae resultados de reglas que no son de ese contexto"»: el Goal ofrece dos salidas alternativas sin elegir. Obligaría a decidir el formato de `check`.
5. «"las demás formas del catálogo que reciben un id de proposición"»: el catálogo no se enumera; solo se remite a `docs/v2/06-superficies-y-cli.md`, que no está en el input.
6. «"la sesión"»: no se define qué es la sesión ni dónde se consulta.
7. «"lo que no se reproduzca se informa"» / «"el informe"»: no se indica dónde se guarda el informe antes/después.
8. «"runs/agente-nuevo/2026-12-28-quinta-corrida.md"» y «"armar.sh"»: su contenido no viene en el input. Obligaría a suponer el ejemplo exacto.

## DRY-RUN

Hipotético, sin ejecutar nada:

- **Lecturas:** el run de la quinta corrida, `docs/v2/06-superficies-y-cli.md`, `docs/v2/tests/agente-nuevo/armar.sh`, la función de resolución de `declare about --proposition`, y el componente `command`.
- **Reproducción:** armar el ejemplo y registrar tres salidas: `certainty "prop:b2db2b871cde"`, `assert-prop` con cadena, y `check NAME --context C`.
- **Cambios previstos:** tests primero; luego una resolución compartida de prefijos (≥6 caracteres) reutilizada por todas las formas, con los casos ambiguos y `:never-said` solo cuando no haya coincidencias en publicaciones ni sesión; mensaje de error de `assert-prop`; ajuste de `check` por contexto; ayuda actualizada.
- **Dependencias:** la función de `declare about` y el lint de tamaño de `command`.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados, `bb lint`, y comparación antes/después del ejemplo.

## FUTURO

- Elegir la forma de `check` (filtrar o etiquetar por contexto); decisión de diseño de un humano o del nodo de implementación.
- Decidir el tratamiento de prefijos de menos de 6 caracteres.
- Determinar el componente dueño de la resolución y la ubicación del informe antes/después.
- Confirmar que D9 sigue vigente (decisión de JP, fuera de alcance).
