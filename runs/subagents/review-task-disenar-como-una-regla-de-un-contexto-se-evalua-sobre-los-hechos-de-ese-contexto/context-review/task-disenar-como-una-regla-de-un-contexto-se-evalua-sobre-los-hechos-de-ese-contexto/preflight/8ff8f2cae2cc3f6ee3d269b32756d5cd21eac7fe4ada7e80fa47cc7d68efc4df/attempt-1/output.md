## REFORMULACION

- **Propósito:** Diseñar, sin cambiar código del producto, cómo una regla declarada en un contexto debe evaluarse sobre los hechos de ese contexto. Corrige el hallazgo de que `check --context qa`, `doctor` y `validate-shapes` validan los hechos de todos los contextos juntos.
- **Resultado:** `docs/v2/drafts/diseno-reglas-por-contexto.md` con el hallazgo reproducido (comando y salida), tres opciones medidas en r1/r2/r3 y en el repo, el cambio de código de cada una y la decisión para JP.
- **Repo:** kimun (`/home/jp/proyectos/kimun`). Scripts de prueba en `runs/research/2026-12-28-crab-datomic`.
- **Límites:** Sin tocar código del producto. No decide la jerarquía de contextos (D4) ni temas de sentido y verdad.

## AMBIGUEDADES

1. "medidas sobre el proyecto de ejemplo y sobre este repo": no define qué ruta es el "ejemplo" ni cuál es "este repo". Obligaría a inventar la base de medición.
2. "Reproducir el hallazgo ... en r1, r2 y r3": r1, r2 y r3 no se definen. Obligaría a inventar qué son y cómo los arma `armar.sh`.
3. "(qué dato lo declararía, sin inventar la jerarquía)": pide un dato de declaración de visibilidad pero no dice cuál. Choca con "Fuera: decidir la jerarquía de contextos (D4)". Obligaría a inventar el mecanismo de visibilidad.
4. "preguntas.md", "armar.sh" y "docs/v2 sobre contextos y SHACL" se usan en Implementation Path, pero no aparecen en `references`. Obligaría a asumir que existen y dónde.
5. "la nota de J1": J1 no se define en el input.
6. "valor operacional por hecho y contexto": el término no se define. Obligaría a inventar qué se mide.
7. "qué tests existentes cambian de resultado": no identifica suite ni comando. Obligaría a inventar el conjunto de tests.
8. "Validation: test -f ... / bb lint": solo verifica existencia y lint. No hay criterio para que la medición sea correcta.

## DRY-RUN

- **Lecturas previstas:** runs/agente-nuevo/2026-12-28-linea-base.md, docs/v2/tests/agente-nuevo/{preguntas.md, resultado-base.md}, el plan D4/D9/J1, docs/v2 sobre contextos/SHACL, y en código `components/shacl`, `components/doctor`, el comando `check`, `operational-value` y `adapters/semantic`.
- **Cambios previstos (hipotéticos):** crear el borrador en `docs/v2/drafts/` y los scripts en `runs/research/2026-12-28-crab-datomic`. No se modifica código del producto.
- **Reproducción prevista:** ejecutar `armar.sh` sobre r1, r2 y r3 y registrar salida de `check --context qa`, `doctor` y `validate-shapes`.
- **Opciones a medir:** (a) regla ve solo hechos de su contexto; (b) contexto propio más contextos visibles declarados; (c) estado actual, con contexto de cada hecho visible para que la regla filtre. Para cada una: efecto sobre vocabulario `rdfs`/`sh` (targetClass, subClassOf), funciones afectadas, tests que cambian y valor operacional por hecho y contexto.
- **Dependencias:** `armar.sh`, datos de r1–r3, acceso a `bb` y al repo.
- **Validaciones futuras:** `test -f docs/v2/drafts/diseno-reglas-por-contexto.md` y `bb lint`.

## FUTURO

- Elegir la opción de diseño (a, b o c) y decidir el mecanismo de visibilidad entre contextos. Lo decide JP, no el ejecutor.
- Definir la jerarquía de contextos: pertenece a D4, otra tarea.
- Aprobar cualquier cambio posterior de código en `check`, `doctor` o `validate-shapes`.
- Dar significado a "valor operacional" y a la nota J1 si el ejecutor no puede reconstruirlos desde el plan.
