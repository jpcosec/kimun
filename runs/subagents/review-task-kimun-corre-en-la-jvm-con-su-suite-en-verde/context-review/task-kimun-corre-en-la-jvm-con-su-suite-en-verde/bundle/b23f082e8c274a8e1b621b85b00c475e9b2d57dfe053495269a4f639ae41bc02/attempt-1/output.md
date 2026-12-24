## REFORMULACION
- **Propósito:** que kimun corra su suite completa en la JVM, con Polylith según su guía, sin perder compatibilidad con Babashka.
- **Resultado:** la suite pasa sin fallas ni errores en la JVM y sigue pasando en bb, con el mismo código.
- **Repo:** kimun, rama `feat/jvm`, a partir de la copia en el commit a73859e0.
- **Límites:** fuera rendimiento, Datomic, distribución y el servicio ("El servicio no entra"). Los cambios previstos tocan `literal.cljc`, `code.cljc`, un namespace nuevo `kimun.cli.launch`, `kimun.errors/wrap`, `release_test.cljc`, `scripts/test_jvm.sh`, `deps.edn` raíz y `versions.edn`.

## AMBIGUEDADES
1. **Bundle incompleto:** la instrucción pide rituales del Board, pills, átomos y archivos nombrados, pero el input trae `pills: []`, `atoms: []`, `files: []`, `references: []` y ningún otro documento. Obligaría a inventar ese contexto.
2. **Librerías:** "Las librerías que bb trae incluidas se declaran en versions.edn y en el deps.edn raíz". No dice cuáles ni con qué versión.
3. **Alcance de client.cljc:** "lo usan commands/code.cljc … y client.cljc (resident)", pero en "Dentro" solo aparece `commands/code.cljc`. No se sabe si client.cljc se modifica.
4. **Error de --read-only:** "se informa con el tipo de la causa (:eval/read-only), igual que en Babashka". No describe el comportamiento de bb ni la forma exacta del mensaje.
5. **Versión en release_test:** "compara la versión del paquete sin suponer que el proceso del test es bb". No indica de dónde se obtiene la versión.
6. **Corredor paralelo:** "reparte los namespaces en procesos paralelos (clojure -M:dev:test)". No define el criterio de reparto, el número de procesos ni los alias.
7. **Base de la rama:** "Rama feat/jvm" sin indicar si existe ni desde qué commit parte.

## DRY-RUN
Hipotético, sin ejecutar nada:
- **Lecturas:** TaskDoc; `literal.cljc` (interface); `code.cljc`; `client.cljc`; `kimun.errors`; `release_test.cljc`; `deps.edn` raíz; `versions.edn`; `scripts/test_jvm.sh` si existe.
- **Cambios previstos:** (1) hacer pública `iri-str?`; (2) crear `kimun.cli.launch` y usarlo en `code.cljc` (y en `client.cljc` si entra); (3) ajustar `kimun.errors/wrap`; (4) ajustar `release_test`; (5) crear `scripts/test_jvm.sh` y declarar las librerías.
- **Dependencias:** (1) es independiente. (2) debe quedar antes de cambiar `code.cljc`. (5) depende de las ambigüedades 2 y 6.
- **Línea base:** fallan hoy `code2-test`, `grep-test`, `code-mode-mcp-test`, `release-test` y `repl-plugins-test`.
- **Validaciones futuras:** `bb lint`; `bb test`; suite completa en la JVM con cero fallas y cero errores; repetir la suite en bb.

## FUTURO
- Un humano decide si el servicio entra, dado que el Rationale dice "si hace falta" y el Scope dice "no entra".
- Un humano o un nodo posterior decide cuándo volver a bb como ejecutable principal.
- Un nodo de cierre produce el commit y la evidencia de tests (`closeout_evidence`).
- Un humano avanza `status` (hoy `draft`) y `current_node` (hoy `ritual-execution`).
