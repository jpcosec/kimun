## REFORMULACION

Encargo: verificar y blindar que el sistema (anillos, kernel BD/REPL, plugins gobernados y tipado universal) se empaqueta y ejecuta como bundle autónomo con Babashka. Resultado esperado: `bb jar` y `bb release --local-bb` producen artefactos que, fuera del repo y con entorno aislado, ejecutan REPL en S-expressions, `plugins list`, `types check` y un plugin gobernado; todo con suites e invariantes en verde. Repo: `/mnt/ssd/proyectos/kimun`. Superficie: `bb.edn`, `scripts/release.clj`, `test/kimun/cli/release_test.cljc`, `test/kimun/cli/bundle_repl_test.cljc`. Límites: no se especifica alcance negativo; depende de `task-cli-declarativo-por-plugins-repl-y-superficies-sobre-bd`.

## AMBIGUEDADES

1. «bb release --local-bb --platforms linux-amd64»: no define flags exactos, ruta de salida ni contrato del bundle; obligaría a inventar CLI y layout.
2. «un plugin gobernado desde kimun/plugins/»: no identifica plugin ni comportamiento esperado; obligaría a inventar fixture y aserciones.
3. «con PATH minimo»: no enumera variables ni binarios permitidos; obligaría a inventar el entorno aislado.
4. «Suite completa bb test con KIMUN_POD»: no indica valor, provisión ni comando del pod; obligaría a inventar configuración.
5. «bb lint, bb oracle, include check»: no define comandos ni criterios de éxito; obligaría a inventar invocaciones.
6. «pruebas de integracion sobre REPL en S-expressions»: no fija salidas esperadas ni formato; obligaría a inventar assertions.
7. «target/kimun.jar»: no declara si esa ruta es contrato verificable; obligaría a asumirla.
8. «sesion-2026-11-27.md punto 4»: documento no incluido; obligaría a inventar su contenido.

## DRY-RUN

Lecturas: los cuatro archivos listados, `bb.edn`, y la referencia `docs/v2/drafts/arquitectura-anillos-plugins.md`. Cambios previstos: añadir prueba de integración en `release_test.cljc` o `bundle_repl_test.cljc` que invoque `bin/kimun '(summary)'`, `bin/kimun plugins list`, `bin/kimun types check` y un plugin gobernado con PATH mínimo; ajustar `bb.edn`/`release.clj` si falta inclusión de namespaces. Dependencias: tarea predecesora, Babashka local, pod Tree-sitter y binario `bin/kimun`. Validaciones futuras: `bb jar`, `bb release --local-bb --platforms linux-amd64`, `bb test` con `KIMUN_POD`, `bb lint`, `bb oracle`, include check y `prototypes/kimun-web`. Sin ejecutar nada.

## FUTURO

Corresponde a otro nodo o humano: confirmar comandos y flags reales de release/lint/oracle/include check, elegir el plugin gobernado de prueba, definir el PATH mínimo y el valor/provisión de `KIMUN_POD`, y decidir si `target/kimun.jar` es contrato estable.
