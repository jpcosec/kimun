## REFORMULACION
Propósito: ejecutar un refactor que saca del kernel namespaces que no le corresponden, según el criterio de `modulos.md`. Resultado: mover seis namespaces a `kimun.face.envelope`, `kimun.ops.author`, `kimun.lib.views.{views,traversal,model,graph}`, y `node-id` a `kimun.kernel.base.ref`, sin cambiar comportamiento de CLI, MCP, HTTP ni bridge. Repo: worktree `/home/jp/proyectos/kimun-kernel2`, rama `feat/kernel-fuera`, creada desde `main` por el coordinador. Límites: dentro, `git mv` en `src` y tests espejo, actualización de requires/namespaces en `src/`, `test/`, `scripts/`, `bb.edn`, `resources/`, `kimun/*.clj` y `prototypes/kimun-web/bridge`, ajuste de `check_rings` y docs indicados; fuera, `kimun.kernel.graph.types`, Árboles/Anclaje y cambios de comportamiento.

## AMBIGUEDADES
1. «sacar del kernel cinco piezas» frente a seis namespaces enumerados en Goal/Scope. Obliga a decidir si «cinco» es errata o si debe excluirse uno; «despues los seis movimientos» sugiere errata.
2. «solo usan librerias, ops o caras». Obliga a interpretar «caras» (¿capas? ¿caras?).
3. «se reporta y se resuelve pasando el valor como argumento desde ops». Obliga a decidir si el ejecutor corrige el uso o solo lo reporta, y quién define exactamente el argumento.
4. «que ops y face sigan pudiendo lo que pueden». Obliga a inventar el conjunto exacto de permisos si `check_rings.clj` no lo expresa con claridad.
5. «1228 tests salvo ajuste justificado». Obliga a fijar qué cuenta como ajuste justificado.

## DRY-RUN
Lecturas: TaskDoc, `modulos.md`, `check_rings.clj`, docs nombrados y árboles `src/`, `test/`, `scripts/`, `bb.edn`, `resources/`, `kimun/*.clj`, `prototypes/kimun-web/bridge`. Cambios previstos: mover `node-id` y actualizar sus dos llamadores; `git mv` de los seis namespaces y tests espejo; actualizar requires/strings; ajustar `check_rings`; actualizar docs. Dependencias: worktree/rama, `flock`, `memcap`, pod treesitter y entorno Playwright. Validaciones futuras: `bb test`, `bb oracle`, `bin/kimun include check`, `bin/kimun declare anchors`, pytest/vitest/build/Playwright del bridge.

## FUTURO
El coordinador crea el worktree/rama y escribe `REPORT.md`; un humano decide aprobación/cierre; otro nodo puede aportar el entorno de ejecución o resolver bloqueos reportados.
