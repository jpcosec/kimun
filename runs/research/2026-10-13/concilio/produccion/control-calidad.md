# Control de calidad de los insumos del concilio

Los documentos de worker son lecturas auxiliares, no autoridad. Durante la fact-check se detectaron referencias inventadas o fuera de este repo en `gaps-roadmap-review.md`; por eso sus recomendaciones no se copiaron a los documentos principales.

## Hallazgos rechazados o corregidos

- En `gaps-roadmap-review.md` aparecen rutas como `docs/v2/02-modelo-de-datos.md`, `docs/v2/08-herramientas.md`, `docs/v2/06-superficie-markdown.md`, `src/kimun/core/node.cljc`, `src/kimun/core/include.cljc`, `src/kimun/core/store_cache.cljc` y `src/kimun/surface/fields.cljc`. Los nombres/rutas reales son, por ejemplo, `docs/v2/02-sustrato-computacional.md`, `docs/v2/08-distribucion.md`, `docs/v2/06-superficies-y-cli.md`, `src/kimun/kernel/node.cljc`, `src/kimun/surface/include.cljc`, `src/kimun/host/store_cache.cljc` y `src/kimun/cli/commands/fields.cljc`.
- Ese borrador presentó `format 5`, esquema `source-path -> source-sha -> parse-digest`, tempfile+fsync+rename, Pod para G, dos niveles de release y requisito de instalación offline como soluciones ya concretas. Son propuestas posibles, no decisiones documentadas ni decisiones del dueño. Los informes principales las conservan como preguntas/propuestas sin elevarlas a contrato.
- La matriz de gaps atribuye dependencias exactas a K3/S1 y K8/K2a más fuertes que las relaciones actuales de `docs/v2/12 §1`. En el roadmap principal esas relaciones se indican como coordinación o condiciones de diseño, salvo las dependencias expresas del backlog.
- La revisión técnica de Pi ofrece ubicaciones útiles, pero su lista “completo frente a `02`” se interpreta como implementado frente al contrato vigente, no validado por pruebas actuales. Ningún test se ejecutó en esta revisión.

## Base de los documentos principales

`spec-final-candidato.md` y `roadmap-produccion.md` se redactaron desde la tabla de autoridad de `docs/v2/README.md`, `00`, `02–14`, `drafts/preguntas-abiertas.md`, `drafts/capa-g-dudas.md`, `12 §1`, `AGENTS.md`, la revisión previa y las rutas de código citadas en `pi-core.md`. Se distinguen: contrato vigente, objetivo acordado pero incompleto, estado de código anotado, decisión del dueño, y propuesta operacional. No se incorporó ninguna solución técnica del worker como decisión aprobada.

## Límites

- Revisión documental y de ubicaciones de código; no auditoría exhaustiva de cada namespace.
- No se reproducen fallos, no se corren tests/suites, no se inspecciona CI remoto.
- La cifra de suite de `docs/v2/05-estado.md` es histórica y no se respalda aquí con salida de validación nueva.
- “Producción” se define como propuesta operacional, pues `docs/v2/` no contiene un SLA, deployment target, threat model ni escala objetivo.
