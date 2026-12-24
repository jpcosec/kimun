---
estado: borrador
posee: diseño de kimun como servicio y de la CLI como cliente liviano
fuentes: [bases/cli, bases/http, bases/mcp, docs/v2/18-superficie-para-consumidores.md]
al: 2026-12-24
---

# Kimun como servicio y CLI liviana

JP (2026-12-23) aceptó que kimun corra en la JVM como servicio, y volver a `bb` solo cuando esté
probado y estable. Mientras JP no diga otra cosa, los cortes siguen la recomendación de las tres
decisiones del final: un servicio por proyecto, JVM exigida al instalar mientras sea experimental, y
error (no ejecución local) cuando no hay servicio. Las tres se pueden revertir hasta el corte 5.

Las líneas citadas son del commit `be174687`; `cli/` es `bases/cli/src/kimun/cli/`, y `http/` y `mcp/`, igual. **[C]** = leído en el código; **[S]** = supuesto, sin ejecutar.
## 0. Lo que cambia el diseño (antes del detalle)
- [C] El cliente re-ejecuta en local ante cualquier fallo, también escrituras (`cli/client.cljc:277-282`, `cli/main.cljc:262-266`); `send-request` no tiene timeout (`client.cljc:121-134`). [S] Si el daemon escribe y se cae antes de responder, el comando corre dos veces. Con un dueño único de la base, ese fallback desaparece.
- [C] El daemon solo calienta `eval`, `declare read/add/remove` y plugins (`resident.cljc:182-207`). El resto pasa por `main/run` y abre sesión nueva cada vez (`components/seen/src/kimun/seen/core.cljc:19-38`). El servicio no acelera graph/models/search por sí solo.
- [C] `code eval` lanza un proceso que llama a `main/run` (`cli/code_mode_worker.cljc:99-103`). Con dueño único ese worker tiene que preguntarle al servicio; si el servicio serializa y `code eval` retiene el turno, **se bloquea consigo mismo**.

## 1. `commands/*.cljc`: lógica frente a argumentos/respuesta (líneas aproximadas)
| archivo (total) | lógica de kimun → destino | ~lógica | resto (args, envelope) |
|---|---|---|---|
| graph (377) | recorridos, raíces, ranking de `find` (:83-291) → `sdk` (sdk/graph.cljc) | 120 | 255 |
| models (351) | editar `:fields` como texto, escribir/revertir, clasificar check (:68-116,:171-336) → `document-fields` | 180 | 170 |
| code (180) | proceso worker, timeouts, kill (:31-150) → `code-mode` | 110 | 70 |
| stores (234) | veredicto health, sense, bucle heartbeat → `seen` / `detector` | 90 | 145 |
| evaluate (169) | resolver símbolos, related/common, check, advance → `sdk` | 95 | 75 |
| direct (164) | `resolve-model`, `extract-strict`, leer payload → `document-fields` | 75 | 90 |
| include (157) | instalar/quitar hook, script (:44-139) → `include` | 80 | 75 |
| fields (130) | buscar proyección y leer/escribir campo → `document-fields` | 45 | 85 |
| sparql (69), edit (79), search (75) | abrir sesión; `edit` arma código SDK como texto (edit.cljc:70) → `sdk` | 30 | 195 |
| declare (96) | ya delega en `declaration-files`; queda la regla `--check` | 8 | 90 |
| vocab, pkg, pod, pdf, history, grep, doctor (~500) | ya delegan; solo reglas de salida | <20 | ~480 |

## 2. El servicio
**Un componente `command`** (`argv env cwd → {:envelope :fmt}`): `args`, `specs`, `errors`, la tabla de grupos (`main.cljc:21-66`, `226-240`) y `commands/*`. Lo usan tres bases sin que una requiera a otra.
La guía de Polylith dice que una base solo delega, sin lógica; no dice nada de base→base. Admite varias bases en un project como caso raro.
- **Bases:** `cli` (cliente: `main`, `client`), `service` nueva (socket, ciclo de vida, caché: lo que hoy es `resident.cljc`), y `http` y `mcp` como adaptadores que el servicio enciende.
- **Projects:** `service` nuevo (service+http+mcp y componentes; jar JVM); `cli` queda solo con la base; `kimun` sigue con todo para los tests. `projects/http` y `projects/mcp` sobran: sus bases no tienen `-main` [C: se entran por `cli/main.cljc:54,58`].
- **Arranque:** el cliente lo lanza si no contesta, como hoy (`client.cljc:229-247`), con `java` en vez del runtime propio (`launch.cljc` reutiliza el actual). Se conservan el cierre de FDs (`client.cljc:146-170`), el `FileLock` (`resident.cljc:224-228`), socket/meta fuera del árbol (`client.cljc:60-70`) y ping/status/stop.
- **Cierre:** `resident stop` (el nombre es contrato), inactividad (hoy 5 min, `client.cljc:18-20`; [S] habrá que subirlo por el arranque de la JVM) y shutdown hook.
- **Uno por proyecto** (recomendado): la llave ya es el hash de la raíz, y cada proyecto tendría su base Datomic. Es decisión de JP (D1).
- **Caída:** si no se pudo conectar, se lanza y reintenta. Si la petición ya salió y se corta, error tipado; no se reenvía. El candado lo libera el SO y el socket viejo se borra al arrancar (`resident.cljc:237`).
- **Versiones:** `ping` hoy solo trae `:groups` (`resident.cljc:281-285`). Añadir versión de protocolo e identidad del build (digest; `git-sha` es «dev» en un checkout). Si difiere: stop, esperar la petición en curso, lanzar la nueva. Reemplaza las heurísticas `stale-*` y `resident-misses-group?` (`client.cljc:172-227`).
- **Concurrencia:** hoy el accept es serial (`resident.cljc:269-322`). Con http y mcp dentro: un hilo por conexión y **un solo turno de ejecución** al principio (la caché hace leer-y-escribir sin protección). http hoy solo serializa escrituras (`http/core.cljc:173`). Lecturas concurrentes después, medidas. Fuera del turno: streams y la espera de `code eval`.
- **mcp:** el stdio es del cliente; el cliente retransmite líneas por el socket y las extensiones (`mcp/extension.cljc`) viven en el servicio, por conexión.
- **serve:** el cliente pide encender el listener HTTP y queda conectado; al cortar, se apaga. El servicio no muere por inactividad con un listener o stream abierto.
- **heartbeat, repl, `--stdin`:** hoy no se reenvían (`client.cljc:72-88`). Necesitan respuesta en flujo en el protocolo; `write-response!` (`client.cljc:90-101`) manda un solo bloque.
- **Entorno del llamador:** viaja en la petición, pero hay componentes que leen `System/getenv` (`sdk/core.cljc:452`, `session/session.cljc:1255`) o `user.dir` (`semantic-engine/process.cljc:53`, `pdf/extract.cljc:42`): verían los del servicio [C]. Hay que pasarles `ctx`.
- **JVM:** los pods van por la librería `babashka.pods`; sin `babashka.config` el pod de desarrollo se busca bajo `user.dir` (`tree-sitter/core.cljc:89-94`). Existe `scripts/test_jvm.sh`; [S] no sé si hoy está verde.

## 3. Cliente bb y `run-command`
- **Queda:** hallar la raíz (`client.cljc:22-51`), rutas, lanzar, ping/versión, enviar, imprimir `:output`, salir con `:exit`; retransmitir stdin/flujo. No parsea opciones: manda `argv` tal cual. `help` y `version` también van al servicio (`version` debe decir qué build responde).
- **Librerías:** `babashka.fs`, `cheshire`, `java.nio`; todas vienen dentro de bb. Sin componentes, sci, yaml ni http-kit. Fuera `babashka.cli`.
- **`run-command`** (`http/views.cljc:21-35`): sigue armando `argv`, pero llama a `command/run` directo. Se borra la inyección `:run` (`main.cljc:53-58`, `mcp/mcp.cljc:395`). Así las rutas y herramientas no cambian y no hay una segunda forma de la respuesta. Llamar componentes desde cada ruta no lo recomiendo: duplica la forma del envelope.
- De paso: 21 tests de componentes requieren `kimun.cli.main` [C]; pasan a la interface de `command`.

## 4. Cortes (cada uno: suite verde y borra algo)
0. Previo, sin código: `scripts/test_jvm.sh` verde y medir arranque en frío y memoria por JVM.
1. Componente `command`. Borra `args/specs/errors/commands` de la base cli y la inyección `:run`.
2. Base y project `service`, todavía corriendo en bb. Borra `resident.cljc` de cli.
3. El cliente lanza JVM (jar del servicio) y compara versiones. Borra `stale-*`, `resident-misses-group?` y la rama bb de `launch`.
4. Hilos y turno único; flujo en el protocolo; serve, mcp, heartbeat, repl y el worker de code entran por el socket. Borra `projects/http` y `projects/mcp`.
5. Fuera el fallback local y `KIMUN_NO_RESIDENT`; cliente sin componentes; el release empaqueta el jar. Borra el uberjar bb (`bb jar`).
6. Bajar lógica de `commands` a componentes, una fila de la tabla por commit (graph, models, include, code…), borrando el original. No bloquea 2-5.
7. Que graph/models/search usen la sesión caliente (borra las aperturas por comando); después, Datomic Local.

### Precisiones de los cortes 2 a 6
- **Con qué se lanza:** en un checkout, `java` con el classpath que da `clojure -Spath` del project `service`, guardado por el digest de sus `deps.edn`; instalado, `java -jar` del release.
- **Identidad del build:** en un checkout, el digest de los fuentes del project `service`; instalado, el del jar. `ping` la devuelve junto a la versión del protocolo, un entero.
- **Petición cortada:** si ya salió completa y no llega respuesta, el error es `:resident/interrupted`, dice que el comando pudo haberse ejecutado y no se reintenta. No hay registro de peticiones.
- **Turno:** un candado de ejecución por servicio. Dos peticiones simultáneas se aceptan ambas; la segunda espera. Solo quedan fuera la espera de `code eval` y los flujos (serve, mcp, heartbeat y repl), que toman el turno por cada mensaje.
- **http y mcp** siguen siendo bases y las incluye el project `service`; solo desaparecen sus projects.
- **Ejecución local:** sigue disponible hasta el corte 5, donde se borra.
- **Destinos de la tabla de la sección 1:** donde dice `sdk` se lee el componente que hoy tiene esa función (`contributor`, `reference`, `graph-analysis`, `source-reading`); `sdk` solo compone.

## Riesgos
- Arranque en frío de la JVM en el primer comando, hooks (`include check --staged`) y CI [S: varios segundos].
- Muchos worktrees = muchas JVM de cientos de MB [S]; chocan con el tope `memcap 3`.
- Cambiar código con el servicio vivo: sin digest del build se sirve código viejo (ya pasó: `06:335-346`).
- Los tests que hoy usan `KIMUN_NO_RESIDENT` y el envoltorio Python (subprocess a `kimun`) dependerán de arrancar un servicio: aislar `KIMUN_RESIDENT_DIR` por corrida y cerrarlo al final.
- `08-distribucion.md:43` promete «JVM no necesaria»: hay que cambiarlo en el corte 5.

## Decisiones de JP
- **D1.** ¿Un servicio por proyecto (recomiendo: aislado, simple, más memoria) o uno solo para todos (menos memoria; un fallo o una versión afecta a todos, y hay que multiplexar entorno y raíz)?
- **D2.** Para quien instala kimun: ¿se exige una JVM instalada o el bundle la trae? (recomiendo exigirla mientras sea experimental).
- **D3.** ¿Se acepta que, sin servicio, el comando falle en vez de correr en local? (recomiendo sí desde el corte 5; es lo que pide el dueño único).
