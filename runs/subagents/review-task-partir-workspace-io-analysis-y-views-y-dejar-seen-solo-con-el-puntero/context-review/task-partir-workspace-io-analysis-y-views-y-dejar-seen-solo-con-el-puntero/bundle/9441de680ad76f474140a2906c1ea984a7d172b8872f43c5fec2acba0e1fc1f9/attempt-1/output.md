## REFORMULACION

- **Propósito:** partir `workspace-io`, `analysis`, `views` y `seen` en componentes de una sola responsabilidad, siguiendo los puntos 2, 3, 6 y 10 de la auditoría.
- **Resultado:** desaparecen `components/workspace-io`, `components/analysis`, `components/plugin` y `components/trees`. Ningún componente resultante tiene más de dos interfaces. `seen` queda solo con el puntero.
- **Repo:** kimun, Polylith, rama `refactor/partir-workspace-io`, sobre la limpieza previa (`depends_on`).
- **Límites:** no tocar `action`, `base`, `markdown`, `notation`, `support`, `contract` ni `project-session`. No cambiar comportamiento.

## AMBIGUEDADES

1. "puntos 2, 3, 6 y 10 de la auditoría": la auditoría (`docs/v2/drafts/auditoria-bricks-2026-12-24.md`) no llegó en el input. Obligaría a inventar qué dice cada punto.
2. "Ese orden evita el ciclo entre graph-analysis y views": el ciclo no está descrito. Obligaría a suponer sus dependencias.
3. "plugin pasa a llamarse session-command y trees, language-contract": no se sabe si `plugin` se renombra a `session-command` o se reparte entre `session-command`, `trees` y `language-contract`.
4. "search al brick search": no está claro si `search` es un brick nuevo o uno existente.
5. "provider con él": no se indica a qué componente va `provider`.
6. "ningún componente que salga de ellos": no se define qué componentes "salen" ni cómo se cuentan las "interfaces".
7. "bb test": el closeout pide `tests`, pero no se nombra ningún archivo de tests concreto ni el resultado esperado de `bb lint` o `scripts/test_jvm.sh`.
8. Pills, átomos y rituales del Board: no llegaron, así que no pude comprobar si hay criterios adicionales.

## DRY-RUN

Hipotético, sin ejecutar:

- **Lecturas:** el TaskDoc, la auditoría (pendiente), los namespaces de `workspace-io`, `analysis`, `views`, `seen` y `plugin`, y la configuración de Polylith (`workspace.edn`/`deps.edn`).
- **Cambios previstos:** mover namespaces según la tabla del TaskDoc (activity→journal, author→git, files/grep→project-files, edit→text-edit, provider, model/traversal/graph→graph-model, analysis/io→graph-analysis, search, ast-compact, eval-ro/eval-rw→project-session, write-project-file!→project-files) y renombrar o repartir `plugin`. Actualizar requires y bases/proyectos.
- **Dependencias:** `task-borrar-los-bricks-...` debe estar cerrada; la auditoría debe estar disponible.
- **Validaciones futuras:** `clojure -M:poly check`, `bb lint`, `scripts/test_jvm.sh`, `bb test`, y evidencia de tests y commit.

## FUTURO

- Un ejecutor produce la rama, los movimientos y el commit, y debe responder las ambigüedades 1–7 antes de empezar.
- Un humano decide el nombre final de `plugin` y el destino de `provider` y `search`, si el ejecutor no puede deducirlos de la auditoría.
- El coordinador del Board decide el cierre del ritual `ritual-execution`.
