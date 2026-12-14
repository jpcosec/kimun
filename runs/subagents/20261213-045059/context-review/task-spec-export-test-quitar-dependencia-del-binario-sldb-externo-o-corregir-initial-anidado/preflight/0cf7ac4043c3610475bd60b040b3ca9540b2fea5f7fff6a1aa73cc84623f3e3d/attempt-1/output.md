## REFORMULACION

Encargo: hacer que `kimun.lib.notation.spec-export-test` pase de forma determinista en este entorno sin depender del binario `sldb` externo "dirty" (`/home/jp/anaconda3/bin/sldb 0.1.16-dirty`). Resultado: o bien el export de kimun emite un `initial` válido según contrato (ancestro top-level) y se actualizan las expectativas, o bien la validación externa se condiciona a opt-in explícito por env con el skip documentado en el test. Repo: kimun. Superficie permitida: `src/kimun/lib/notation/spec_export.cljc` (solo si se corrige el export) y `test/kimun/lib/notation/spec_export_test.cljc`. Fuera de alcance: todo `SLDB_1` (solo lectura), cambios al validador, otro código de notación. Cierre: `bb test kimun.lib.notation.spec-export-test` verde aquí, sin dependencia por defecto del binario dirty, con rationale en el result summary.

## AMBIGUEDADES

1. "si el contrato=top-level initial, fix export... si el contrato permite nested... gate" — no define qué fuente zanja el contrato ni qué hacer si docs de kimun y validador difieren; obligaría a inventar jerarquía de autoridad.
2. "like no-sldb path" — presupone una rama existente no descrita en el input; obligaría a inventar su comportamiento exacto (warning, skip, exit).
3. "update exact-map expectation" frente a "updated expectations" — no fija si se ajusta un mapa exacto o aserciones parciales; obligaría a inventar qué asserts cambian.
4. "bb oracle" — no se define qué es ni dónde vive; obligaría a inventar el comando/validador.
5. "either... or" en Goal frente a decisión por evidencia en Implementation Path — no aclara si el cierre acepta cualquiera de las dos ramas; obligaría a inventar el criterio de aceptación.
6. "dirty external binary" — sin definición operativa (versión, procedencia); obligaría a inventar cómo detectarlo.

## DRY-RUN

Lecturas: test afectado, `spec_export.cljc`, regla del validador en `SLDB_1/sldb` (solo lectura), docs de kimun sobre `initial`, `result-summary.md` referenciado. Cambios previstos: condicionales a la evidencia (export o gate env). Dependencias: binario `sldb` en PATH, `bb`. Validaciones futuras: `bb lint`, `bb test` focalizado, `bb oracle`. Sin ejecutar nada.

## FUTURO

Un humano o nodo de decisión resuelve la rama (contrato top-level vs nested) y define `bb oracle`; otro nodo redacta el result summary.
