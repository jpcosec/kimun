## REFORMULACION

**Propósito:** que un proyecto host fije plugins externos por ruta relativa (`../`) en `kimun.lock.edn` y kimun los resuelva y cargue con separación de anillos, sin depender del repo sldb.

**Resultado:** `pkg check` resuelve paquetes externos relativos con origen `:locked` (Ring1 onto y Ring3 readers); una sesión carga el reader externo y `declare/read` funciona sobre artefactos desk; todo cubierto por tests con fixtures in-repo; el comportamiento con rutas absolutas no cambia.

**Repo:** kimun (`/home/jp/proyectos/kimun`). Superficie: `src/kimun/lib/pkg/resolver.cljc` solo si falla el escape relativo, `test/fixtures/plugins/`, test en `test/kimun/lib/pkg/`, y nota en `docs/v2/13-include.md` o docs de pkg.

**Límites:** fuera montar el desk real SLDB_1/deskops, wrapper Python, cambios en repos kimun-plugins y cualquier cambio de comportamiento absoluto.

## AMBIGUEDADES

1. "all pinned by tests with in-repo fixtures (no dependency on sibling repos at test time)" frente a "pinning both by ../../-style relative path computed from fixture location": obliga a inventar layout exacto de fixtures y campos del lock.
2. "a session loads a Ring 3 readers package from a locked external path": obliga a inventar API/config de carga en sesión.
3. "declare/read over desk artifacts works": obliga a inventar contrato del artefacto markdown y del extractor `(reading ...)`.
4. "only if relative-escape paths fail" y "resolver.cljc:95-140": obliga a inventar el criterio de fallo y asumir líneas vigentes.
5. "bb oracle" y "bin/kimun include check": obliga a inventar comandos y argumentos.
6. "docs/v2/13-include.md or pkg docs note if lock path semantics change": obliga a decidir si cambia la semántica y qué doc tocar.

## DRY-RUN

**Lecturas:** `resolver.cljc` (`discover-locked`), `test/kimun/lib/pkg/locked_plugins_test.cljc`, `kimun/app.clj`, `result-summary.md`, docs de include/pkg.
**Cambios previstos:** fixtures `fakeonto` y `fakereaders`; test que crea host temporal, escribe lock relativo, ejecuta `pkg check` y sesión; posible fix mínimo en resolver; nota de docs.
**Dependencias:** `fs/path`, `bb`, `pkg check`, carga de sesión existente.
**Validaciones futuras:** `bb lint`, `bb test kimun.lib.pkg.resolver-test`, `bb oracle`, `bin/kimun include check`.

## FUTURO

Un humano decide si el probe justifica tocar el resolver, acepta la forma de los fixtures y el directorio temporal. Otro nodo montará el desk real. La actualización de docs queda a criterio humano si cambia la semántica del lock.
