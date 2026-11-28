## REFORMULACION

**Propósito:** sustituir la navegación fija de kimun-web por un shell de vistas referenciables, componibles y navegables por URL.

**Resultado:** router por hash con historial; registro de vistas; paneles actuales, laterales y modal; paleta Cmd+K; componente `RefLink`; `resolveRef` con caché; adaptación de las vistas IDE, Autoría, Catálogo y Grafo; tests y una e2e nueva.

**Repo:** `prototypes/kimun-web` (`App.jsx`, nuevo `src/shell/`, `RefLink.jsx`, `kimunClient.js`, `src/views/*`, tests y `e2e/navigation.spec.js`).

**Límites:** no crear vistas nuevas de grafo, notación o documentos. Depende de `task-referencias-comunes-entre-vistas`. Es un nodo ejecutable `task.code`, no un agregado.

## AMBIGUEDADES

1. “la direccion es #/<vista>/<ref-codificada>” frente a “#/ide/doc%3AREADME.md|graph/RingZeroNamespace”: no se define la gramática para varios paneles, separador, escapes ni panel activo/modal. Obligaría a inventar el formato de URL.
2. “hasta 3 paneles redimensionables y cerrables”: no se indica qué ocurre al intentar un cuarto panel, tamaños mínimos ni relación entre paneles y modal. Obligaría a inventar la política de layout.
3. “accepts(kind)->bool”: no se enumeran `kind` ni qué vistas aceptan una referencia obligatoria. Obligaría a inventar el contrato del registro.
4. “resolveRef (con cache)”: faltan endpoint, forma de respuesta, claves de caché e invalidación; tampoco se define cómo se asignan “fuente/propio/generado” y “vigente/cambiado/roto”. Obligaría a inventar el contrato.
5. “busca archivos, terminos y nodos” y luego solo “/api/files y /api/graph”: no queda claro de dónde salen los términos ni el ranking. Obligaría a inventar la fuente y semántica de búsqueda.
6. “las tres e2e existentes”: no se nombran ni se describen sus expectativas. Obligaría a inventar cuáles son y qué selectores pueden cambiar.

## DRY-RUN

**Lecturas futuras:** `App.jsx`, `src/views/*`, `kimunClient.js`, tests y e2e existentes, `package.json`, contrato de referencias y documento de diseño citado.

**Cambios previstos:** crear `src/shell/` (router, registro, paneles, paleta), `RefLink`, `resolveRef`; adaptar vistas a `{ref, open}`; reemplazar navegación lateral; añadir tests y `navigation.spec.js`; ajustar selectores e2e.

**Dependencias:** contrato de referencias, `Badge` Astryx, APIs de archivos/grafo y binario indicado por `KIMUN_POD`.

**Validaciones futuras:** `npm test`, `npm run build` y e2e con `KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter`; comprobar apertura por paleta, split, atrás del navegador, restauración desde URL y e2e previas verdes. No se ejecuta nada.

## FUTURO

Un nodo ejecutor implementará el encargo; CI validará tests, build y e2e; un humano revisará la UX y compatibilidad; la tarea dependiente aportará el contrato de referencias.
