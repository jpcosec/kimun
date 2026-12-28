## REFORMULACION

- **Propósito:** convertir las precisiones de JP sobre contexto (propiedades compartidas, hechos que indexan contextos, vigencia, choques resueltos por metodología de cada ontología y doctor dividido en instalación y base de conocimiento) en un borrador de diseño.
- **Resultado:** un documento nuevo en `docs/v2/drafts/` con siete secciones (modelo, índices medidos, forma de datos, metodología con tres ejemplos, choques como dato, doctor replanteado, orden de cortes), más scripts y salidas en `runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/` y una nota en `diseno-coherencia-por-contexto.md`.
- **Repo:** kimun.
- **Límites:** sin tocar código de producto; sin capa G ni verdadero/falso; sin sistema universal de reglas ni catálogo de choques.

## AMBIGUEDADES

1. «JP precisó el modelo el 2026-12-29»: la tarea es del 2026-12-28, así que la fuente es posterior. Obligaría a inventar qué versión del modelo es la vigente.
2. «J1 sigue abierta» y «la capa G»: ni J1 ni la capa G se definen en el input. Obligaría a inventar qué queda excluido.
3. «el de la API de pagos, el de «no dejamos cosas hardcodeadas», y una regla deprecada por fecha»: solo se nombran, sin hechos, contextos ni resolución. Obligaría a inventar los casos.
4. «una nota … que remita al nuevo donde lo reemplaza»: no dice si el reemplazo es total o por secciones. Obligaría a inventar el alcance.
5. «elegir y justificar con el costo medido»: no define la métrica de costo. Obligaría a inventar el criterio.
6. «correrlo sobre el ejemplo»: no indica la invocación de doctor ni, en Goal, a qué «ejemplo» se refiere. Obligaría a inventar el comando.
7. «desde CRAB»: no se sabe si CRAB es agente, nodo o persona. Obligaría a inventar la fuente de lectura.

## DRY-RUN

- **Lecturas previstas:** las secciones «Corrección…» y «Segunda precisión…» del README del plan, `diseno-coherencia-por-contexto.md`, `00-nucleo.md`, `14-juego-del-lenguaje.md`, `conversacion-chatgpt.md`, `components/doctor/src/kimun/doctor/doctor.cljc` y `docs/v2/tests/agente-nuevo/`.
- **Cambios previstos:** crear el borrador en `docs/v2/drafts/`, crear scripts y salidas en `runs/research/…`, y añadir la nota de reemplazo en el borrador previo. Ningún cambio en código de producto.
- **Dependencias:** las fuentes anteriores; ejecución de doctor sobre el ejemplo y sobre un directorio sin proyecto (cuando lo haga un ejecutor, no ahora).
- **Validaciones futuras:** `bb lint`; que las siete secciones existan; que los tres ejemplos queden resueltos; que cada `check-*` de doctor quede clasificado.

## FUTURO

- Definir J1 y la capa G (decisión de JP).
- Elegir el esquema de guardado y la métrica de costo, con recomendación (decisión del diseño, con la lista corta para JP de no más de cinco).
- Confirmar si la nota reemplaza el borrador completo o parte de él.
- Aportar o aprobar los casos de API de pagos y de hardcodeado.
- Corregir la fecha 2026-12-29 si es un error.
