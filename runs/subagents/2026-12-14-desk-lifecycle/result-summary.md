# Desk: 18 alertas → 2, migrando los seeds de lifecycle al paquete actual

No commit. Sin archivos propios: el cambio lo produjo `deskops desk update --apply` sobre
`desk/lifecycle/`.

## Antes

`deskops doctor --root .` → `Desk is healthy, with 18 alert(s)`: 8 de `model contract changed`
(`BoardDoc`, `TaskAggregateDoc`, `TaskDebugDoc`, `TaskDecisionDoc`, `TaskDoc`, `TaskDocsDoc`, …) y
10 de documentos reindexados. Ningún error.

## El comando (una vez)

```
deskops desk update --apply --root .
Lifecycle graph: retired desk/lifecycle/rule-activation-*.md            (7)
Lifecycle graph: retired desk/lifecycle/rule-closeout-{alert,task}-*.md (9)
Lifecycle graph: tracked desk/lifecycle/rule-closeout-implicit-code.md
```

Son los **seeds gestionados** del grafo de ciclo de vida: el paquete actual de deskops ya no
trae 16 de esas reglas y sí trae `rule-closeout-implicit-code.md`. No es datos del proyecto: se
regeneran desde el paquete (el mismo movimiento que el commit `db5bef4f`, «migrate lifecycle
seeds to current deskops package»). `desk/lifecycle/` queda con 23 archivos.

## Después

```
Desk is healthy, with 2 alert(s)
- TaskCodeDoc:task-remates-…: 1 block(s) its model does not read would be lost on a rewrite
- TaskCodeDoc:task-residente-…: 1 block(s) its model does not read would be lost on a rewrite
deskops list tasks   -> exit 0
deskops graph missing -> No missing graph references found.
```

Las dos que quedan son las de siempre (la lista anidada del benchmark y el `sldb:` del
frontmatter), documentadas en `2026-12-13-desk-sections`: son forma inherente de esos
documentos, no defectos.

## Alcance del cambio en el árbol

`16 D` + `29 M`: los 16 borrados son los seeds retirados; los 29 modificados son el trabajo
propio de la sesión (docs, workflows, `python/`, `src/*`) más `Board.md`/`.sldb/store.yaml` por
el propio `update`.

## Criterio

Alertas estrictamente menos (18 → 2), cero errores, `list` y `graph missing` verdes: se queda.

Log: `validation.log`.
