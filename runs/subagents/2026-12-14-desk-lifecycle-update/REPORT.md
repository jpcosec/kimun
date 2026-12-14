# El desk vuelve a estar sano: semillas de ciclo de vida del paquete deskops

Corte del 2026-12-14. `deskops doctor` decía «the desk is broken» con dos errores: las
semillas `desk/lifecycle/testing-task_hands_to_closeout.md` y `closeout-task_completes.md`
estaban desactualizadas respecto del paquete de deskops (2026-12-12), que renombró el estado
`ready_for_testing` a `ready_for_closeout`.

## Qué se hizo

`deskops desk update --only lifecycle --apply` (el arreglo que el propio doctor indica). El
paquete trae el grafo de ciclo de vida nuevo completo, así que además de las dos condiciones:

- se actualizan los estados de las dos transiciones (`ready_for_testing` →
  `ready_for_closeout`);
- se retiran 18 semillas que la copia local conservaba de más (16 reglas `rule-activation-*`,
  `rule-closeout-task-*`, `rule-closeout-alert-*`; los dos `*task_activates`, que el paquete
  renombró a `task_hands_to_testing`); el paquete las trae, y `desk/retirements.jsonl` deja el
  registro con motivo y referencia;
- se agregan 15 semillas que faltaban (`*-superseded`, `*-resolved-by`,
  `*-legacy-resolved`, `execution-task_hands_to_testing`, `type-task_hands_to_testing`,
  `rule-closeout-implicit-code`);
- `.sldb/store.yaml` registra el nuevo conjunto (18 líneas movidas).

## Validación

`desk.txt`: `deskops doctor` → «Desk is healthy, with 1 alert(s)» (la alerta es
`.sldb/core/` no ignorado: es el índice derivado, dice «nothing is broken»; no se toca porque
el repo versiona `.sldb/` entero a propósito, `.gitignore` línea 21). `deskops list tasks` sin
tareas accionables. `bin/kimun include check` limpio (0 findings, sin warnings).

`diff-stat.txt`: el cambio completo, para revisarlo o revertirlo en un paso (`git revert`).
