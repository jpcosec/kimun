## REFORMULACION
Nodo ejecutable (`task.code`), no agregado. **Propósito:** implementar aportes de modelos con política declarada, persistencia de propuestas/decisiones y puerto sin red. **Resultado:** `contribute!` acepta/propone/descarta mediante hook `:decide`; `kimun/contributions.edn` sobrevive a `reload!`; existen `replace-proposal` y `contribution-log`; `Contributor` tiene stub falso. **Repo:** `/home/jp/proyectos/kimun`; worktree y rama los crea `deskops dispatch start executor` desde `main`. **Límites:** sin LLM real, HTTP, credenciales ni cliente de red; fuera permisos por proyecto, aprendizaje automático de umbrales y cara web; comandos `bb`/`bin/kimun` según el documento; evidencia en `runs/subagents/2026-11-30-task-aportes-de-modelos/`; `REPORT.md` lo escribe el coordinador.

## AMBIGUEDADES
1. «Pendiente = un :proposed sin un evento posterior :accepted, :dismissed o :replaced del mismo :id.» No incluye `:auto-accepted` ni `:auto-discarded`; obliga a decidir si esos eventos cierran la propuesta pendiente.
2. «Cero hooks :decide -> la decisión es :propose» junto a «La decisión lleva :decided-by "hook <nombre> (declared by <autor>)"». No define `:decided-by` cuando no hay hook; obliga a inventarlo.
3. «Si se propone dos veces el mismo (r a b) [...] la propuesta conserva su primer autor.» No dice qué `:probability`/`:why` mostrar si el segundo aporte difiere; obliga a elegir.
4. «la nueva queda con :by, :why y :probability de quien reemplaza», con firma humana `(replace-proposal id {:r :a :b} reason {:by a :to file})`: el humano no aporta `:probability` y `reason` no es `:why`; obliga a definir mapeo u omisión.

## DRY-RUN
**Lecturas:** TaskDoc, `AGENTS.md`, `docs/v2/drafts/decisiones-pendientes.md`, hooks de acción, SDK, propuestas actuales, `projection/write`, pruebas. **Cambios previstos:** evento `:contribution`/efecto `:decide`; registro y migración de propuestas; `contribute!`, `replace-proposal`, `contribution-log`; puerto/stub; nota en §5.9. **Dependencias:** worktree creado por dispatch, `flock`, `memcap`, pod treesitter, suite sci. **Validaciones futuras:** `bb test`, `bb oracle`, include check, declare anchors, pruebas web/Playwright y grep sin clientes HTTP. Sin ejecutar.

## FUTURO
`deskops dispatch start executor` crea worktree y rama; el coordinador escribe `REPORT.md`; un humano resuelve las ambigüedades citadas; el adaptador real/LLM queda para una tarea posterior.
