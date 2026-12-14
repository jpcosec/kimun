## REFORMULACION

Encargo: hacer que un proyecto anfitrión fije paquetes plugin externos en `kimun.lock.edn` mediante rutas **relativas** que escapan de la raíz (`../`), que `pkg check` las resuelva y que una sesión viva cargue un paquete **Ring 3 readers** desde esa ruta bloqueada, de modo que `declare`/`read` funcione sobre artefactos desk. Resultado esperado: tests con fixtures in-repo (sin depender de repos hermanos) que prueben resolución relativa y carga del reader, manteniendo intacto el comportamiento de rutas absolutas. Repo: `kimun` (no `sldb`). Límites IN: `src/kimun/lib/pkg/resolver.cljc` solo si falla el escape relativo, fixtures mínimos `fakeonto` (Ring1) y `fakereaders` (Ring3), test en `test/kimun/lib/pkg/` o nivel sesión, nota de docs si cambia la semántica. OUT: montar desk real, wrapper Python, cambios en `kimun-plugins`, alterar comportamiento absoluto.

## AMBIGUEDADES

1. "only if relative-escape paths fail" — no define qué cuenta como fallo (excepción, `nil`, ruta sin normalizar); obligaría a inventar el criterio de disparo del fix.
2. "pinning both by ../../-style relative path computed from fixture location" — no fija dónde se crea el host temporal ni la profundidad exacta; obligaría a inventar la geometría de directorios.
3. "assert pkg check ok + session declare read extracts the artifact" — sin API ni forma de aserción concretas; obligaría a inventar nombres de funciones y estructura del resultado.
4. "in the same shape as kimun-plugin-deskops/packages/deskops/onto/pkg.edn" — ese archivo no está en el bundle; obligaría a inventar campos del `pkg.edn` fixture.
5. "bb test kimun.lib.pkg.resolver-test" — la validación apunta a un namespace que el Scope permite situar a nivel sesión; obligaría a decidir si el test va ahí o en otro namespace.
6. "origin :locked" — no se especifica dónde se expone ese valor; obligaría a inventar su ubicación en la salida.

## DRY-RUN

Lecturas: `resolver.cljc:95-140` (`discover-locked`, `fs/path`), test existente `locked_plugins_test.cljc`, `result-summary.md`, commit `ae7f8510`. Cambios previstos: fixtures `test/fixtures/plugins/{fakeonto,fakereaders}`; test de host temporal + `kimun.lock.edn`; posible fix mínimo en resolver. Dependencias: `fs/path`, `normalize`, `regular-file?`, manifest-rel. Validaciones futuras: `bb lint`, `bb test kimun.lib.pkg.resolver-test`, `bb oracle`, `bin/kimun include check`. Sin ejecutar nada.

## FUTURO

Decisión humana: aprobar la semántica de rutas relativas fuera de raíz y si el fix toca `resolver.cljc`. Otro nodo producirá el montaje del desk real (siguiente tarea) y la nota definitiva en docs.
