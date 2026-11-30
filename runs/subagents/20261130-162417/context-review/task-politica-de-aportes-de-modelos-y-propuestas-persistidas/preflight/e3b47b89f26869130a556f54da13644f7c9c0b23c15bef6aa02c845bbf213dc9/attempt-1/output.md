REFORMULACION
Encargo ejecutable (`task.code`) en el repo `kimun`: construir el mecanismo para que aportes de modelos —mapas `{:r :a :b :by :why :probability}`— entren por una operación SDK, una política declarada como hook decida `:accept`, `:propose` o `:discard`, y propuestas y decisiones se persistan versionadas en `kimun/contributions.edn`, sobreviviendo a `reload!`. Incluye operaciones `contribute!`, `replace-proposal`, `contribution-log`, migración de propuestas de hooks, un puerto `Contributor` con adaptador falso y documentación. Límites: sin llamadas reales a modelos, sin red/credenciales, sin permisos de envío externo, sin aprendizaje automático de umbrales ni cara web.

AMBIGUEDADES
1. «Las propuestas de hoy (hooks :propose) ganan :probability opcional» frente a «cada uno {… :probability …}, sin claves nil». Si un hook no aporta probabilidad, el ejecutor debe inventar un valor, omitir la clave o romper el esquema.
2. «Un :when que no responde -> :propose.» No se define qué es `:when` ni cómo se relaciona con `:on`, `:effect` y `:run`; obligaría a inventar su semántica y forma de fallo.
3. «deja el evento :replaced con :replacement» junto con «(replace-proposal id {:r :a :b} reason)». No se especifica si `:replacement` es el mapa, un id o una referencia, ni cómo se registran `:by`, `:why` y `:probability` de la corrección; obligaría a inventar el esquema.

DRY-RUN
No es un agregado. Un ejecutor futuro leería TaskDoc, `AGENTS.md`, la decisión citada, hooks de acción, `projection.write/save!`, SDK y pruebas. Cambiaría hooks para `:contribution`/`:decide`; crearía registro y migración; añadiría `contribute!`, `replace-proposal`, `contribution-log`; crearía puerto y stub; actualizaría §5.9 y pruebas. Dependería del worktree creado por `deskops dispatch start executor`, `flock`, `memcap`, `bb`, el pod tree-sitter y ausencia de red. Validaría con `bb test`, `bb oracle`, include check, anchors, pruebas web/Playwright y el grep de clientes HTTP; guardaría evidencia en `runs/subagents/2026-11-30-task-aportes-de-modelos/`.

FUTURO
El despacho crea worktree y rama; el coordinador escribe `REPORT.md`; un humano revisa evidencia y acepta el cierre. Un adaptador real para System One/LLM y el aprendizaje de umbrales quedan para otra tarea.
