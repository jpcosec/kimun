**REFORMULACION**
- **Propósito:** que `publish!` escriba cada publicación en una sola transacción, con `:db/cas` sobre la cabeza esperada y lote único, que las bajas usen `:db/retractEntity`, y que ningún lector vea una publicación a medias.
- **Resultado:** cambios en `components/database` y `components/graph-store`, sus tests y los consumidores directos si cambia el contrato. Eliminar `max-tx-items`, `phase`, el marcador `publishing/complete?` y `gone`. Medir antes y después con la baja de `resources/kimun/vocab/sh.clj`.
- **Repo:** kimun.
- **Límites:** fuera T3/B1, T4/A1, T8 y la limpieza de nodos sin nombrar. Se usa `:db/cas`, no función de transacción.

**AMBIGUEDADES**
1. «solo la primera carga, que no cabe en una transacción, va por fases»: no define el criterio de «no cabe» ni el tamaño de fase. Al eliminar `max-tx-items`, habría que inventar el umbral.
2. «sin dejar el locking como única defensa»: no dice si el candado de la JVM se conserva como defensa complementaria o se elimina.
3. «se rechaza la baja o se quita, lo que el núcleo ya garantice»: la política ante una referencia colgante queda abierta.
4. «el mismo lote dos veces devuelve la publicación ya aceptada»: no indica de dónde sale el identificador de `:pub/batch`.
5. «schema-version sube si el esquema cambia»: no dice cómo tratar bases existentes con el esquema anterior.
6. «los consumidores directos de publish!»: no los enumera.
7. «con un script en el directorio de la corrida»: no precisa qué directorio.

**DRY-RUN** (hipotético, sin ejecutar nada)
- **Lecturas:** `docs/v2/drafts/diseno-grafo-publicado-crab.md` (§3, §4 A3–A4, §6, §8.4); `runs/research/2026-12-28-crab-datomic/medir.clj` y `txfn/`; el código actual de `components/database` y `graph-store`.
- **Cambios previstos:** primero los tests (conflicto con `:database/conflict` sin datoms, lote repetido idempotente, baja sin entidades a medias, carga por fases vista desde `as-of`, carga interrumpida). Después la entidad cabeza (`:head/key`, `:head/t`, `:head/batch`), `:pub/batch` único, `cas` sobre la cabeza, `retractEntity` en `prop-ops` y la eliminación de los símbolos listados.
- **Dependencias:** consumidores de `publish!`; `schema-version` si cambia el esquema.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.database kimun.graph-store kimun.session.publication kimun.workspace.database-fidelity kimun.errors`; `bb lint`; conteo de transacciones y entidades a medias en la baja de `sh.clj` antes y después; búsqueda de `max-tx-items`, `phase` y `publishing` en `src`.

**FUTURO**
- Si JP prefiere función de transacción en lugar de `:db/cas`, es un cambio aparte.
- Decisión de JP sobre la migración de bases existentes, si `schema-version` sube.
- Ejecución de la medición y el cierre de la tarea por un ejecutor posterior.
