## REFORMULACION

- **Propósito:** que kimun corra su suite completa en la JVM con Polylith, sin dejar de funcionar en Babashka.
- **Resultado:** suite JVM sin fallas ni errores, y `bb lint` y `bb test` en verde, con el mismo código.
- **Repo:** `/home/jp/proyectos/kimun`, rama `feat/jvm`.
- **Límites:** fuera el rendimiento, Datomic, la distribución y el servicio. Cambios previstos: `iri-str?` pública, namespace `kimun.cli.launch`, `kimun.errors/wrap` para `:sci/error`, `release_test` sin suponer bb, `scripts/test_jvm.sh` en paralelo y librerías declaradas en `versions.edn` y `deps.edn` raíz.

## AMBIGUEDADES

1. "Fallan hoy: code2-test, grep-test, code-mode-mcp-test, release-test y repl-plugins-test." Solo `release-test` tiene corrección descrita. Arreglar los otros cuatro obligaría a inventar la causa y la solución.
2. "Las dos corridas completas terminan con cero fallas y cero errores." En Validation hay tres comprobaciones (`bb lint`, `bb test`, suite JVM). No se sabe si `bb lint` cuenta para el criterio de listo.
3. "las librerías que bb trae incluidas se declaran en versions.edn y en el deps.edn raíz." No enumera cuáles son, así que habría que adivinar la lista.
4. "java -cp … clojure.main -m NS" y "reparte los namespaces en procesos paralelos". No se indica cómo se arma el classpath ni cuántos procesos o qué criterio de reparto usa el corredor.
5. "client.cljc (resident)". No se da la ruta del archivo ni qué significa "resident".
6. "Una corrida en copia (commit a73859e0)". No se indica si ese commit es la base de `feat/jvm`.

## DRY-RUN (hipotético, sin ejecutar)

- **Lecturas:** `literal.cljc` y su interface, `commands/code.cljc`, `client.cljc`, `kimun.errors`, `release_test.cljc`, `versions.edn`, `deps.edn` raíz.
- **Cambios previstos:** (1) exponer `iri-str?`; (2) crear `kimun.cli.launch` y usarlo en `code.cljc` y `client.cljc`; (3) en `wrap`, informar el tipo de la causa; (4) comparar versión sin asumir bb; (5) `test_jvm.sh` con `clojure -M:dev:test` por lotes; (6) declarar librerías.
- **Dependencias:** (5) necesita (2) a (4) y (6) para que la suite pase; (2) va antes que los tests de `code`.
- **Validaciones futuras:** `bb lint`, `bb test`, suite JVM con cero fallas y errores, y comparación con las 15 fallas de `a73859e0`.

## FUTURO

- JP decide si el servicio entra "si hace falta".
- JP decide cuándo se vuelve a Babashka como ejecutor principal.
- JP decide si los cuatro fallos fuera de alcance entran en esta tarea.
- Un ejecutor decide el commit de cierre y la forma de evidencia `tests`.
