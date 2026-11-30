REFORMULACION
Propósito: retirar kimun.legacy cuando la proyección clase+forma ya lo reemplace. Resultado: borrar src/test kimun.legacy; quitar o recablear comandos CLI y rutas HTTP listados; ajustar consumidores, check_rings, kimun.include.edn y docs; dejar suite, oráculo, include check y web en verde. Repo: worktree /home/jp/proyectos/kimun-legacy, rama refactor/retire-legacy desde main con la tarea de proyección integrada. Límites: no tocar deskops, formato .kimun/seen.edn, reemplazos de lo que rehace git, ni añadir comandos fuera de recableados; nunca git stash; evidencia en runs/...; REPORT.md lo escribe el coordinador.

AMBIGUEDADES
1. «(las de /stores salvo /stores/sense y /stores/health, /docs*, /document*, /extract/segments, /fields, /sections, /find, /edges*, /graph/*, /corpus/rank, /similar, /models*)» frente a «/stores/sense, /stores/health, /fields, /extract y /render usan los recableados»: obliga a inventar si /fields y /extract se eliminan o se conservan recableados.
2. «lo que cambia se lista en el REPORT» frente a «REPORT.md lo escribe el coordinador»: obliga a inventar dónde y con qué formato registra el ejecutor los cambios.
3. «junto con unos veinte namespaces más»: obliga a inventar qué namespaces adicionales ejecutar.
4. «store.cljc y linked.cljc si quedan sin uso»: obliga a inventar el criterio de “sin uso” y quién lo comprueba.
5. «MODEL = un .edn como hoy o el nombre de una def-projection»: obliga a inventar cómo distinguir ruta de nombre.
6. «el grupo graph de la CLI ... porque las operaciones graph-* del SDK ... ya lo cubren»: obliga a inventar el mapeo comando→operación y si queda algún wrapper.

DRY-RUN
Lecturas: task, AGENTS.md, docs §5, drawer/review, include.edn, check_rings, rutas CLI/HTTP. Cambios previstos: recablear (C), include sin store; quitar (B)/(D); borrar legacy; ajustar (E); (F)/(G)/(H). Dependencias: proyección integrada, pod treesitter, python semántico, flock/memcap, Playwright. Validaciones futuras: bb test, bb oracle, include check, declare anchors antes/después, suites web, grep, bb lint; evidencia en runs/....

FUTURO
Un humano confirma que la proyección está integrada y resuelve ambigüedades; el coordinador escribe REPORT.md, actualiza decisiones-pendientes y borra el drawer al cerrar; se aprueba la evidencia.
