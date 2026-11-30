## REFORMULACION
Encargo ejecutable `task.code` en el repo `kimun`: implementar aportes de modelos con una política declarada como hook que decide `:accept`, `:propose` o `:discard`; persistir propuestas y decisiones en `kimun/contributions.edn` para que sobrevivan a `reload!`; añadir operaciones SDK (`contribute!`, `replace-proposal`, `contribution-log`, cambios en `proposals`/`accept-proposal`/`dismiss-proposal`); definir el puerto `Contributor` y un adaptador falso sin red; documentar el mecanismo en §5.9. Límites: no llamar a LLM/Jev reales, sin permisos por proyecto, sin aprendizaje automático de umbrales, sin cara web; todo lo que escribe respeta `--read-only`. El worktree lo crea `deskops dispatch start executor`; no se ejecuta nada en esta revisión.

## AMBIGUEDADES
1. «Todo lo que escribe respeta --read-only.» No define la conducta observable: ¿error `action/*`, no-op, o abandono silencioso? Obliga a inventar el contrato bajo `--read-only`.
2. «Se escribe completo y atómico con kimun.kernel.projection.write/save! […] pasando por los hooks :before-write.» No aclara si un `:before-write` puede vetar o modificar el vector, ni qué ocurre si falla antes de `save!`. Obliga a inventar orden y semántica de fallo.
3. «el segundo aporte se agrega como evento en kimun/contributions.edn y la propuesta conserva su primer autor.» No dice si el evento duplicado conserva `:by`, `:why` y `:probability` del segundo aporte o del primero. Obliga a inventar el criterio de autoría del evento.

## DRY-RUN
Lecturas: TaskDoc, `AGENTS.md`, `kimun.kernel.action.hooks`, `kimun.ops.sdk` y catálogo, `kimun.kernel.projection.write`, `kimun.kernel.graph.db/relations`, `lib.session/load-sources!`, pruebas de `react`/propuestas y §5.9. Cambios previstos: evento `:contribution` y efecto `:decide`; registro EDN atómico y lectura tolerante; migración de propuestas; nuevas ops SDK; puerto y `stub-contributor`; pruebas de reload!, tres decisiones y ausencia de red; nota documental. Dependencias: detección de política ambigua al cargar sesión, hooks `:before-write`, escritor determinista y `--read-only`. Validaciones futuras: `bb test`, `bb oracle`, `bin/kimun include check`, `bin/kimun declare anchors`, suite web y `grep` de clientes HTTP; evidencia en `runs/subagents/2026-11-30-task-aportes-de-modelos/`. Sin ejecutar.

## FUTURO
El ejecutor despachado produce worktree, cambios, pruebas y evidencia; el coordinador escribe `REPORT.md`. Un humano valida la aceptación del resultado y decide el adaptador real/LLM y permisos de envío externo, fuera de alcance.
