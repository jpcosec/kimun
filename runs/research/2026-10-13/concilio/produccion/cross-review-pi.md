# Cross-review Pi — `spec-final-candidato.md` y `roadmap-produccion.md`

Lectura cruzada. No se ejecutaron suites ni comandos pesados; no se editó producto.
`control-calidad.md` leído: no elevo propuestas a contrato ni uso rutas inventadas, y los
estados de código son "leído en código", no "validado por tests". Los dos documentos están
bien etiquetados en general (FIJADO/IMPLEMENTADO/PENDIENTE/OWNER GATE/PROPUESTA); la lista de
abajo es lo que corregiría.

## A. Afirmaciones presentadas como fijadas/implementadas que conviene matizar

1. **`spec-final-candidato.md §5.1` (línea 78): "documentos/árboles derivados usan
   `<store>/cache/`".** Overbroad: solo los documentos con anchor externo y sin `:inline`
   registran el árbol como caché; los documentos sin archivo y los `:inline` **conservan el
   árbol en el CAS** (`surface/docs.cljc` `binding-ops`, `surface/markdown/plan.cljc`
   `ast->plan`; `10 §11` "los documentos sin archivo … conservan su árbol"). Calificar.
2. **`spec-final-candidato.md §2` (línea 38): fila G "FIJADO" con persistencia
   "paquete lógico `kimun.graph.*`".** La decisión 43 fija "paquete aparte", pero el
   namespace/artefacto `kimun.graph.*` es la tarea P1 (no implementada; `claude-product.md §5`
   nota que hoy sigue en el mismo uberjar). Presentarlo como objetivo, no como ubicación real.
3. **`spec-final-candidato.md §9.2` (líneas 152–154): cita `surface/fields` como sitio del
   commit→`spit`.** El orden está en `cli/commands/fields.cljc` `mutation` (y
   `cli/commands/docs.cljc` `create`/`update-typed`); `surface/fields.cljc` es puro (su
   docstring dice "No I/O"). Además "GAP P25" debería leerse `F25`/`C1` para casar con `12 §1`.
4. **Menor — `spec-final-candidato.md §6.1` "Perfil Markdown — FIJADO".** La etiqueta junto a
   "tree-sitter como pod reemplaza la segmentación de bloques por fases" puede leerse como
   default activo; el default es `native` (`surface/markdown/ast.cljc:107-118`;
   `04 §11.2`). El texto sí dice "opt-in"; basta no rotularlo FIJADO.

## B. Dependencias incorrectas o demasiado fuertes

5. **`roadmap-produccion.md` tabla §2 (línea 37): K3 depende de "M1 (perfil) + K2a".**
   `12 §1` lista K3 sin dependencias. El registro de caché por documento ya existe en formato 4
   para documentos con modelo (`surface/docs.cljc` `registry`/`cache-write!`); K3 lo extiende a
   documentos sin modelo y necesita el perfil (M1) y el digest de caché (K6), no K2a. Además,
   el propio roadmap §5 (línea 131) dice que el prerequisito técnico de K3 depende del parser,
   no de K2a: **inconsistencia interna**. Marcar K2a como coordinación o quitarla.
6. **`roadmap-produccion.md` tabla §2 (línea 38): S2 depende de "D0 + S1 + K6".**
   En `12 §1` S2 depende de **K1** (que a su vez cuelga de D0); sustituir K1 por D0 pierde el
   eslabón. K6 es propuesta (razonable). Dejar `K1 + S1 (+K6 propuesto)`.
7. **`roadmap-produccion.md` §3 Gate B (línea 68): "corregir … la tabla histórica Q13 de `14`"
   junto al error real de `06`.** `14 §17` presenta esa tabla como histórica y la línea de
   respuestas fija "sin idioma ni plantilla; multilingüe (38)"; `v2-review/discusion.md §4.2` ya
   concluyó que **no es contradicción**. Separarla del error de `06` (que sí lo es) para no
   reintroducir un falso hallazgo en DOC1.

## C. Gaps de diseño omitidos por ambos documentos

8. **Ancla de archivo `orphan` (G-EXTERNAL, F2).** `02 §6.2`/`kernel/anchor.cljc` `resolves?`
   exige posición para todo `:sign` no `:span`, y la surface **no coloca `:sign/:external`**
   (`surface/docs.cljc` `external-node`/`binding-ops`/`registry`): cada `reference root→external`
   queda `orphan` y entra a reconciliación. No aparece ni en el spec ni en el roadmap; decide
   entre colocar el nodo, especializar la regla o enmendar `02`, e interactúa con K1/K2a/K2b.
9. **Puertos/adaptadores que K2a/K2b rompen y no están en el inventario.** `LazyMaps`
   (`kernel/ports.cljc`, `host/lazy.cljc` `lazy-map*`, `revision/lazy-store`/`head-views`) y
   `ObjectCache`/`heads-memo` con `commit-tx!`/`tail-lines` (`host/fs_store.cljc`) dependen de la
   forma de `:trees`/`:edges`/`:heads-root`; un Merkle por ruta o el retiro de mmaps los cambia.
   Añadirlos a los artefactos de K2a/K2b (hoy el roadmap solo dice "verify/reachability").
10. **Frontera de integridad de la caché derivada.** `stores verify` **no** recomputa el
    `merkle-root` de árboles `:cached?`; la integridad se comprueba en `surface/docs.cljc`
    `doc-tree` (resolver). `spec §5.1` dice "verificación completa replaya" sin aclarar si la
    raíz derivada se recomputa en `verify` o la garantía es más débil. Añadir al contrato de
    verificación (§5.1/§6.2) y a K2b.
11. **Cierre por hash y claves de `mmap`/`:incidence` bajo K1.** `store.cljc` `reachable`/`verify`
    recorren referencias por id (acíclico porque los ids son hashes) y `:edges`/`:incidence`/
    `:trees` se indexan por id. Con IDs por lugar (K1) hay que rediseñar el cierre y las claves;
    `spec §3.3` pide los entregables de D0 pero no nombra explícitamente esta consecuencia.
12. **Menor — reloj/ULID de ids nominales de árbol.** `02 §3.1` + task
    `task-ulid-monotonicity-and-clock-adapter`; con IDs por lugar el id nominal puede cambiar.
    No aparece en los entregables de D0/K1.

## D. Nota
- Coincido con `spec §12` y `roadmap §6` en no declarar D0/D-G resueltas ni "listo para
  producción"; ambos mantienen las ramas y los gates. No detecté afirmaciones de que se hayan
  corrido suites.
