# Operación de agentes en kimun

Cómo trabaja un agente en este repositorio: herramientas, máquina y cierre. No fija arquitectura
ni estado; para eso, la tabla de autoridad de `docs/v2/README.md`.

## Máquina compartida

- Un solo `bb` a la vez en toda la máquina: cada llamada a `bb` o `bin/kimun` va como
  `flock /tmp/kimun-bb.lock env KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb …`
  (`KIMUN_POD` apunta un worktree al pod, que solo se compila en el checkout principal).
- Todo `bb` o script que pueda crecer pasa por `~/bin/memcap [GB] cmd…` (3 GB por defecto). Dos OOM
  el 2026-10-08 tiraron el escritorio; los corpus grandes se procesan de a un ítem.
- Nunca `git stash` con worktrees abiertos: el stash es común a todos. Para comparar contra el
  código anterior, guardar un parche propio.
- Los temporales se crean con `mktemp -d` y se borran por nombre exacto, nunca con comodines.

## Ejecutores

- El trabajo pesado va a workers pi de herdr (`/home/jp/setup/herdr/coordination.sh`); los briefs
  viven en `~/.cache/coord-briefs/` y lo que valga la pena se copia a `runs/`.
- Un ejecutor corre tests acotados (`bb test <filtro>`); la suite completa la corre quien coordina.
- Un evaluador Babashka propio fija su namespace: `sci/eval-form` evalúa en el namespace actual
  del proceso y un test puede pasar solo y fallar en la suite
  (`runs/subagents/2026-11-16-evaluar/REPORT.md`). Correr los namespaces nuevos junto a otros veinte.
- Un ejecutor entrega su reporte una vez, al final, y se detiene.
- Antes de explicar por qué algo es lento, se perfila por fase; antes de escribir un camino nuevo,
  se busca el mecanismo que ya existe (sincronización incremental: `kimun.ops.plugins/apply-incremental-files!`).

## El desk

`desk/` es un desk de `deskops`, versionado; el producto no depende de él. Las tareas se crean,
editan, avanzan y cierran solo con `deskops` (`deskops doctor` sano). Una tarea se despacha con
una revisión de contexto frío aceptada (`deskops review preflight|dispose|status`). Lo que no está
listo vive en el drawer (`deskops add task --from-drawer`). El desk anterior está sin editar en
`docs/archive/desk-kimun-2026-11-16/`.

## Validación y cierre

Invariantes: `bb lint` (`scripts/check_rings.clj`), `bb test`, `bb oracle`, `bin/kimun include check`,
`bb lean` y `bb budget`. Un avance se declara solo con evidencia en `runs/subagents/<fecha>-<tema>/`
(salida de la validación y `REPORT.md`) y un commit: una tarea, un commit, con el mensaje de qué
cambió y por qué, y el trailer `Co-Authored-By` del repositorio. `main` es la línea de trabajo; una
rama se cierra apenas se integra o se abandona.
