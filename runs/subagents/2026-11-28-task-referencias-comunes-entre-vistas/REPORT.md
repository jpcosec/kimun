# task-referencias-comunes-entre-vistas: informe del ejecutor

Worktree `/home/jp/proyectos/kimun-vistas`, rama `feat/vistas-y-grafo`. No hice commit. Diseño: `docs/v2/drafts/diseno-vistas-y-grafo.md §3.1`.

## Archivos tocados

- `src/kimun/kernel/ref.cljc` (nuevo, anillo 0, sin I/O): `prefixes`, `parse`, `render`, `label`. Ocho clases: `:term :anchor :doc :files :generated :proposition :relation :view`. Un string sin prefijo es término; `term:X` da lo mismo que `X`; un término se escribe sin prefijo (salvo que su nombre desnudo se lea como otra clase, p. ej. el término `at:x` se escribe `term:at:x`, para que la ida y vuelta sea estable). Un anclaje se escribe `at:<ruta>` con localizador vacío y `at:<ruta>#<pr-str del vector>` en los demás casos; al parsear, el localizador empieza en el primer `#[` y se lee como EDN (tiene que ser un vector). Las entradas mal formadas fallan con `:ref/invalid`.
- `src/kimun/plugins/graph_db.cljc`: hay un `node->ref` nuevo y `node-id` delega en `ref/render`. Los literales siguen como `lit:<edn>` dentro de graph-db (no son una clase de referencia). Los IDs no cambian.
- `src/kimun/plugins/sexpr_sdk.cljc`: `resolve-reference` (pública, recibe la db y un ctx con la I/O), las fns del SDK `ref` y `resolve-ref`, y dos entradas en `sdk-catalog-entries` (categoría `refs`).
- `src/kimun/engine/session.cljc`: agregué `"ref"` a la lista de espacios de error de dominio de `unwrap-error`. Sin eso, `ref/unknown` llegaba como `session/eval`.
- `src/kimun/surface/errors.cljc`: `:ref/unknown` sale con exit 1, y el resto de `ref/*` con 3.
- `prototypes/kimun-web/bridge/server.py`: `GET /api/resolve?ref=` por el cliente REPL. Responde 200 con `{ok, data:{value}}`, 404 para `ref/unknown`, 400 para `ref/invalid` o si falta `ref`.
- `prototypes/kimun-web/src/services/kimunClient.js`: `resolveRef(ref, signal)`.
- Pruebas: `test/kimun/kernel/ref_test.cljc` (nuevo), `test/kimun/plugins/sexpr_sdk_test.cljc` (un deftest nuevo), `prototypes/kimun-web/bridge/tests/test_bridge.py` (un test nuevo), `prototypes/kimun-web/src/services/__tests__/kimunClient.test.js` (dos tests nuevos).
- No hizo falta tocar `scripts/check_rings.clj` (los anillos van por prefijo) ni `kimun/architecture.clj` (la lista sale de un `reading` sobre `src/kimun/**`).

## Forma de `resolve-ref`

`{:ref <string canónico> :kind :label :origin :exists :types :views}`, más `:status` solo para anclajes.

- `:origin`: `:own` para term, prop, rel y view; `:source` para anchor, doc y files; `:generated` para generated.
- `:views`: siempre `"graph"`; se agrega `"document"` para doc, anchor y generated, e `"ide"` para doc y anchor.
- `:types`: los tipos de los type-bindings cuyo `graph-db/node-id` coincide con la referencia (para `doc:X` se busca el nodo `at:X`).
- `:status`: sale de `declared-anchors/states`, la misma función que usa `(anchors …)`, aplicada a una proposición sintética con ese anclaje. Así se resuelve también un anclaje que nadie declaró. El mapeo es `:resolved`/`:anchored` → `:resolved`; `:mutated`/`:ambiguous`/`:unknown` → `:changed`; `:unresolved`/`:missing`/`:file-missing`/`:unsupported` → `:missing`.
- Existencia:
  - term: aparece en una proposición (sin contar los ancestros implícitos), es un tipo definido o es el tipo de un binding.
  - at: y doc: el archivo existe (la ruta pasa por `authoring/safe-project-path`).
  - files: el patrón encuentra al menos un archivo.
  - generated: la ruta está entre las recetas `(generated …)`.
  - prop: el id está en `:prop-index`.
  - rel: es una relación declarada.
  - view: siempre resuelve, con `:exists false`, `:types []` y `:views ["graph"]`.
  - Si no existe: `ref/unknown` con `{:ref :kind}`.

## Validación (salidas en este directorio)

- `lint.txt`: `bb lint`, «rings and docstrings ok: 132 files», exit 0.
- `directed.txt`:
  - `kimun.kernel.ref-test`: 5 tests, 39 aserciones, 0 fallas.
  - `kimun.plugins.graph-db-test`: 3 tests, 16 aserciones, 0 fallas, sin cambios en esos tests.
  - `kimun.plugins.sexpr-sdk-test`: 5 tests, 73 aserciones, 0 fallas.
  - pytest del bridge: 11 pasan.
- `npm-test.txt`: vitest, 8 archivos y 41 tests pasan.
- `e2e.txt`: `npm run test:e2e` sin flock externo, 4 pasan.
- `mixed-22-ns.txt`: los tres namespaces junto con otros 19 (kernel, engine, graph, cli): 138 tests, 1420 aserciones, 0 fallas. Es la regla de fijar el namespace de sci.
- `include-check.txt`: `bin/kimun include check`, exit 0.
- `mutation.txt`:
  1. Retiré todo el cambio de `src/`, `server.py` y `kimunClient.js`: ref-test no carga, el deftest nuevo de sexpr-sdk falla, el test resolve del bridge falla (404 en vez de 200) y los dos tests de vitest fallan.
  2. Retiré solo los cambios de `session.cljc` y `errors.cljc`: el SDK devuelve `session/eval` con exit 3 en vez de `ref/unknown` con exit 1, y el bridge responde 422 en vez de 404.
  - Después de cada mutación restauré y comprobé con `diff -r src` contra la copia que `src/` quedó idéntico.

## Qué prueba cada test

- `parse-and-render-every-kind`: tabla con las ocho clases (anclaje con y sin localizador, localizador Clojure y Markdown), en ambos sentidos.
- `term-prefix-is-optional-and-dropped`: `term:X` da lo mismo que `X`, y el caso del término cuyo nombre parece otra clase.
- `invalid-references-raise`: vacío, prefijo sin cuerpo, localizador EDN roto, nil y clase desconocida dan `:ref/invalid`.
- `labels`: rótulos de anclaje y de proposición (10 caracteres).
- `parse-render-round-trip`: propiedad de 300 casos, `parse ∘ render = id` y `render ∘ parse ∘ render = render`.
- `resolve-ref-over-the-repo-and-a-sample-project`:
  - Sobre este repo: término `RingZeroNamespace`; anclaje `at:src/kimun/kernel/db.cljc#[{:ns "kimun.kernel.db"}]` con `:status :resolved` y `:types ["RingZeroNamespace"]`; `doc:README.md`; `rel:requires-ns`.
  - Sobre un proyecto de muestra: generated, prop, anclaje roto (`:missing`), una vista no declarada que no falla, una referencia dada como mapa, `ref/unknown` con exit 1 para seis clases, y `(ref)` en los dos sentidos.
- Bridge `test_resolve_endpoint_answers_refs_and_404_for_unknown`: anclaje con tipo y estado, `term:` canonicalizado a nombre desnudo, 404 para `ref/unknown` y 400 sin `ref`.
- vitest: la URL codificada y el valor devuelto; `ref/unknown` llega como error con status 404.

## Desvíos, ambigüedades y límites

1. **Las relaciones están calificadas en la db** (`kimun.architecture/requires-ns`), pero el diseño usa `rel:requires-ns` como ejemplo. Elegí que `rel:X` exista si X es el nombre completo de una relación declarada o el nombre que queda después de su namespace. `:ref` conserva lo que se pidió; no se expande al nombre calificado. `isa` (la que asienta `bind-type`) no está declarada, así que `rel:isa` da `ref/unknown`. Lo decide el coordinador.
2. **`:changed` casi no aparece sin `:since`**. Sin comparar contra un commit, `declared-anchors/states` solo reporta `:resolved`, `:unresolved`, `:file-missing`, `:ambiguous` y `:unsupported`. Entonces `:changed` sale solo de `:ambiguous` (y de `:mutated` o `:unknown` si algún día se pasa `:since`). Puse `:unsupported` en `:missing`. Lo de «cambiado respecto del último visto» queda abierto.
3. **generated:** el criterio de la tarea es que la ruta «aparezca en (preview)». Uso las rutas de las recetas, que es el conjunto que `preview` renderiza, sin renderizar.
4. **files:** la tarea no le fija origen; le puse `:source`.
5. **`:exists`**: lo agregué en todas las clases (true salvo en view) para que el esquema sea uniforme con el mapa de vista que pidió el coordinador.
6. **Toqué dos archivos que no estaban en el Scope** (`engine/session.cljc` y `surface/errors.cljc`), porque sin ellos `ref/unknown` no llega tipado al SDK ni al bridge (lo prueba la mutación 2).
7. Un término cuyo nombre desnudo empiece con un prefijo conocido (`at:`, `doc:`, …) recibe ID `term:<nombre>` en graph-db. Antes salía sin prefijo. Es el único caso en que cambian los IDs; ninguna declaración del repo lo tiene.
8. Una ruta de anclaje que contenga `#[` no se puede escribir de forma inequívoca.
