**REFORMULACION**

Nodo ejecutable (`task.refactor`), no agregado ni paquete. Propósito: retirar el store viejo una vez integrada la proyección clase+forma. Resultado: eliminar `src/kimun/legacy/` y `test/kimun/legacy/`; recablear CLI y HTTP sobre sesión, Sostén y proyección; quitar comandos/rutas listados; ajustar `check_rings`, `kimun.include.edn`, pruebas y docs; dejar evidencia. Repo: `/home/jp/proyectos/kimun`; worktree `/home/jp/proyectos/kimun-legacy`, rama `refactor/retire-legacy`, desde `main` con la tarea de proyección ya integrada. Límites: fuera deskops, formato de `.kimun/seen.edn`, reemplazo propio de lo que rehace git y comandos nuevos.

**AMBIGUEDADES**

1. «lo que hoy da kimun.legacy.surface.changes/since se calcula con las marcas y anclas del kernel»: no fija qué marcas/anclas, cómo se combinan ni el contrato exacto; obliga a inventar algoritmo y salida.
2. «health = ok si ningún nodo está :loose ni :moved, degraded con la lista si los hay, needs-human si alguna ancla no se resuelve»: no define estructura de «la lista», claves JSON ni prioridad entre estados; obliga a inventar contrato.
3. «sense = una observación {:certainty (certainty) :consequences (consequences) :changed <stores changed>}»: no indica cómo obtener certeza/consecuencias; obliga a inventar cálculo.
4. «Las salidas JSON de los recableados conservan sus claves de primer nivel cuando el dato existe»: no dice qué hacer si falta (omitir, `null`, error); obliga a inventar.
5. «si una prueba de canon u oráculo usaba datos del store viejo, se conserva el dato como fixture»: no identifica pruebas/datos ni forma del fixture; obliga a inventar criterio.
6. «Comandos: todo bb y bin/kimun como `flock ... bb …`»: el «…» no fija invocaciones exactas; obliga a inventar.

**DRY-RUN**

Lecturas: TaskDoc, AGENTS.md, docs citados, drawer y revisión rechazada. Verificar proyección integrada, herramientas y worktree. Cambios previstos: crear worktree; capturar evidencia previa; recablear CLI (1), include (2), quitar comandos/rutas (3), borrar legacy y ajustar pruebas (4), `check_rings`/include/docs (5); registrar `output-changes.txt`. Dependencias: tarea de proyección, `bb`, `memcap`, `flock`, pod treesitter, Python semántico, suite web. Validaciones futuras: `bb test`, `bb oracle`, `include check`, `declare anchors` idéntico, suite web, ausencia de legacy/grep, `bb lint`.

**FUTURO**

La tarea de proyección entrega `main` integrado. El coordinador escribe `REPORT.md`, actualiza `decisiones-pendientes.md` y borra el drawer al cerrar; el humano valida el cierre y cualquier cambio fuera de alcance.
