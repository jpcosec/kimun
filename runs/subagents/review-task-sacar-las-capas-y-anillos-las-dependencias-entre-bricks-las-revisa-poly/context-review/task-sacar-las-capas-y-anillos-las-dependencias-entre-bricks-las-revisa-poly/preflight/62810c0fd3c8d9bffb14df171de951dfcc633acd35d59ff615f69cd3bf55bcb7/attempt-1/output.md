## REFORMULACION

- **Propósito:** eliminar las capas (kernel < lib < ops < face) y los anillos entre bricks de kimun, delegando esa revisión en `poly check`, como parte de la migración a la JVM con Polylith.
- **Resultado:** sin `brick.edn` ni `kimun.pkg.brick`; `check_rings.clj` sustituido por `check_code.clj` con solo lo que poly no cubre; rutas del jar leídas de `projects/kimun/deps.edn`; docs vigentes y `Rings.lean` (parte del kernel) actualizados; el jar responde a `--version`.
- **Repo:** `/home/jp/proyectos/kimun`, rama `feat/sin-capas` sobre la de poly test.
- **Límites:** fuera los `pkg.edn` de consumidores de kimun, partir bricks y los borradores.

## AMBIGUEDADES

1. "Rama feat/sin-capas, sobre la de poly test": no dice el nombre de la rama base. Obliga a inventarlo.
2. "Se borran todos los brick.edn (también pods y adapters)": el Scope solo menciona "brick.edn de components y bases". Obliga a decidir si pods y adapters entran.
3. "scripts/check_rings.clj pasa a scripts/check_code.clj ... queda solo lo que poly no cubre": la lista de lo que poly no cubre no está cerrada, y "dueño del sync" no se define. Obliga a decidir qué reglas sobreviven.
4. "quienes los leen (components/pkg, bases/cli pkg, tests)": "tests" no se enumera. Obliga a buscar los lectores de `brick.edn`.
5. "Los borradores no se tocan" frente a "Docs vigentes": no hay criterio para distinguir vigente de borrador. Obliga a clasificar a mano.
6. "queda la de paquetes" (Rings.lean): no se indica qué sección es "la parte del kernel".
7. "principios (solo la columna de cómo se cumple)": no identifica la columna ni su formato.
8. "suite completa en la JVM": no hay comando ni runner. Obliga a elegirlo.
9. "el jar construido responde --version": el flag no aparece en otro punto del input. Obliga a suponer que existe.
10. "kimun/architecture.clj ... agrupan por brick": no dice qué agrupación reemplaza a las "tablas a mano".

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** la tarea y la de poly test; los `brick.edn` y `kimun.pkg.brick`; `scripts/check_rings.clj`, `poly_move.clj`, `project_paths.clj`; `bb.edn`; `projects/kimun/deps.edn`; `kimun/architecture.clj`; `formal/lean/Kimun/Rings.lean`; docs 03, 19, READMEs, `AGENTS.md`.
- **Cambios previstos:** los pasos 1 a 6 de Implementation Path, en ese orden.
- **Dependencias:** rama base de poly test; `depends_on` de la tarea de poly test; evidencias de cierre `tests` y `commit`.
- **Validaciones futuras:** `poly check`, `bb lint`, `bb test`, suite completa en la JVM, `bb jar` y comprobación de `--version`.

## FUTURO

- Un ejecutor elige el comando de la suite JVM y la rama base, una vez confirmados.
- Un humano decide si pods y adapters entran en el alcance.
- Un humano fija el criterio de "vigente" frente a borrador.
- Un humano decide cuándo volver a Babashka, fuera de esta tarea.
