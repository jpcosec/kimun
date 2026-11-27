## REFORMULACION
Encargo ejecutable en el repo `kimun`: imponer anillos estrictos de dependencias (0..4) y eliminar cualquier dependencia de `surface.*`/`graph.*` hacia `cli.*`. El resultado esperado es: constructores de envelope en `kimun.kernel.envelope` (anillo 0), `kimun.surface.errors` y `kimun.surface.store_io` en anillo 3; `cli.out/errors/store` delegan en esos namespaces; `http` y `mcp` reciben un runner por contexto; `scripts/check_rings.clj` detecta cruces hacia afuera y `requiring-resolve`; pruebas y estándares actualizados. Límites: los archivos listados en `Scope`, sin ampliar a otros módulos salvo ajustes imprescindibles de pruebas/documentación.

## AMBIGUEDADES
1. “Mover constructores de envelope al anillo 0 y errores/store-io al anillo 3” y “kernel < host < surface.markdown/engine < surface.graph/plugins < cli”: no queda claro si `surface.errors`/`store_io` pertenecen exactamente al grupo `surface.graph/plugins` ni cómo se subdividen; obligaría a inventar su encuadre fino.
2. “inyectar el runner por contexto en http y mcp”: no se define el contrato (`:run`), forma de paso, valor por defecto ni manejo de ausencia; obligaría a inventar API y semántica.
3. “Actualizar rings y check-file en scripts/check_rings.clj para anillos 0..4”: falta el mapeo explícito de namespaces como `surface.http`, `surface.mcp` y `surface.index/cache` a grupos; obligaría a inventar membresías.
4. “Tests dirigidos de envelope, lint, mcp, http y cache verdes con KIMUN_POD”: no se indican selectores exactos ni cómo provisionar `KIMUN_POD`; obligaría a inventar comandos y fixtures.

## DRY-RUN
Lecturas: TaskDoc, `docs/v2/drafts/arquitectura-anillos-plugins.md`, `docs/v2/03-estandares-de-codigo.md`, archivos `src/...` listados, `scripts/check_rings.clj` y tests citados. Cambios previstos: crear los tres namespaces, delegar en CLI, retirar `require`/`requiring-resolve` hacia `kimun.cli.*`, inyectar `:run`, reconfigurar anillos/check-file y añadir pruebas. Dependencias: APIs actuales de envelope/errores/store, contrato del runner y entorno `KIMUN_POD`. Validaciones futuras: `bb lint` con rings/docstrings y tests dirigidos de envelope, lint, mcp, http y cache. Sin ejecutar nada.

## FUTURO
Un nodo ejecutor aplicará los cambios; otro nodo de validación correrá lint/pruebas y un humano aprobará el cierre.
