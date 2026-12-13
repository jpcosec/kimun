## REFORMULACION

Propósito: crear en kimun un ingest de solo lectura para stores SLDB v1 (`.sldb`), sin modificar el repo sldb ni SLDB_1. Resultado: `src/kimun/ops/ingest.cljc`, comando CLI registrado en `specs.cljc`, emisión de documentos/proposiciones como datos tipo statements/declarations de kimun y reporte explícito `:lost`; además fixture v1, test y prueba sobre copia temporal de `SLDB_1/deskops/.sldb`. Repo: kimun. Límites: no escribir v1/SLDB_1; fuera wrapper Python, plugin wiring y rama untrack-remove; SLDB_1 solo referencia; salida por stdout/temp.

## AMBIGUEDADES

1. “emit its documents/propositions as kimun statements/declarations data”: no define esquema, campos ni granularidad exacta; obligaría a inventar el contrato de salida.
2. “envelope contract like sibling commands”: no identifica comando hermano ni contrato JSON; obligaría a inventar envelope y errores.
3. “a `:lost` list with reason”: no fija taxonomía ni forma de cada pérdida; obligaría a inventar motivos y estructura.
4. “new or existing CLI command namespace” y “`--format json`”: no decide ruta, nombre ni registro; obligaría a inventar ubicación y flags.
5. “index.sqlite role (derived? when present)”: no aclara si debe leerse, validarse o ignorarse; obligaría a inventar su tratamiento.
6. “docs/v2/10-escala.md:196 area note if fitting”: criterio subjetivo; obligaría a decidir cuándo “encaja”.
7. “counts match deskops own listing”: no especifica comando, campos ni tolerancia; obligaría a inventar la comparación.

## DRY-RUN

Lecturas previstas: TaskDoc, lectores v1 de SLDB_1 como referencia, `kimun.lib.declare`, comandos CLI hermanos y `specs.cljc`, tests/fixtures y documentación citada. Cambios previstos: nuevo `ingest.cljc`, comando CLI y registro, test y fixture v1 mínimo, nota documental opcional. Dependencias: maquinaria de modelos/declaraciones de kimun, contrato CLI existente, fixture construido a mano y copia temporal de SLDB_1. Validaciones futuras: `bb lint`, `bb test kimun.ops.ingest-test`, `bb oracle`, `bin/kimun include check`, ejecución sobre fixture y copia temporal, verificación de pérdidas explícitas y conteos contra deskops. Nada de esto se ejecuta aquí.

## FUTURO

El nodo debe entregar API/CLI de ingest, fixture y reporte de pérdidas. Una tarea posterior integrará el wrapper Python; otra decidirá plugin wiring. Un humano revisará la comparación de conteos y autorizará el cierre.
