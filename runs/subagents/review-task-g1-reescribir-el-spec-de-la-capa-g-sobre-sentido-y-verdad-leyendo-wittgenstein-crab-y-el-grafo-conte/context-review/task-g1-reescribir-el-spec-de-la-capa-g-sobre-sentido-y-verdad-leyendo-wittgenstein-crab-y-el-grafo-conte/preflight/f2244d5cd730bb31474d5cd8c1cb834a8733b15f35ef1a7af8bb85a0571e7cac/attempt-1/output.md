**REFORMULACION**
- **Propósito:** reescribir el spec de la capa G sobre sentido y verdad, porque el spec 15 se escribió sin leer las fuentes y sobre el eje «afirmación», que JP corrigió. Sin este spec, el plan del grafo contextual no puede guardar sentido, verdad, justificaciones ni verificaciones.
- **Resultado:** `docs/v2/drafts/spec-capa-g.md`, con las fuentes citadas por ruta y la lista de decisiones para JP.
- **Repo:** kimun. Lectura de `/home/jp/proyectos/wittgenstein` en modo solo lectura.
- **Límites:** solo documento. No tocar código. No decidir por JP lo que el spec deje abierto.

**AMBIGUEDADES**
1. «Revisar runs/research/2026-10-08/spec15/ como borrador previo»: no se indica si debe reutilizarse, corregirse o descartarse, aunque la Rationale dice que se escribió sin leer las fuentes.
2. «el paper del dueño»: no se identifica el archivo. Obligaría a inventar qué fichero de wittgenstein es el paper.
3. «el Tractatus»: no tiene ruta ni se indica dónde está. Obligaría a buscarlo o inventarlo.
4. «lo que la conversación del 2026-12-28 dice de CRAB» frente a «desde CRAB en adelante»: no se define el punto de corte del archivo `conversacion-chatgpt.md`.
5. «qué reemplaza a :proposed y a las decisiones 24, 31 y 35»: el contenido de esas decisiones no aparece en el input. Obligaría a inventar su alcance.
6. «kimun-spec-grafo-contextual.md (sección 2, estado y verdad)»: se cita sin ruta, aunque en `references` figura en la raíz. Hay que confirmar la ubicación.
7. «sentido (sinnvoll, sinnlos, unsinnig)»: no se explica cómo se corresponden con los valores del spec. Obligaría a inventar el mapeo.
8. «valor operacional SHACL»: se da por decidido, pero el input no dice cuál es esa decisión.
9. «Cerrar con la lista de decisiones que necesita JP»: no se fija un criterio de qué cuenta como decisión necesaria.
10. «bb lint» sobre un cambio solo documental: no se indica qué comprueba sobre Markdown.

**DRY-RUN**
- **Lecturas:** los archivos de `references` y de Implementation Path, en el repo kimun. En wittgenstein, solo lectura de la representación semántica, sentido, verdad, estados, doble militancia de R, CRAB y `matrix-shrdlu-spec/specs`.
- **Cambios previstos:** crear un único archivo nuevo, `docs/v2/drafts/spec-capa-g.md`, con las secciones de sentido, verdad, retirado/desconocido/falso, composición, justificación, verificación, contradicción y almacenamiento en la base. Cerrar con las decisiones de JP y sus opciones.
- **Dependencias:** existencia de `/home/jp/proyectos/wittgenstein` y de las rutas citadas. `depends_on` está vacío.
- **Validaciones futuras:** `test -f docs/v2/drafts/spec-capa-g.md` y `bb lint`. Además, aprobación de JP, que es el criterio de Done When.

**FUTURO**
- Elegir entre las opciones de cada decisión abierta (sentido, verdad, SHACL, reemplazo de :proposed y de 24/31/35). Esto lo decide JP.
- Aprobar el spec.
- Que el plan del grafo contextual consuma el spec una vez aprobado. Lo produce otro nodo.
