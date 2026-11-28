## REFORMULACION

Encargo: implementar en `prototypes/kimun-web` la navegación por referencias descrita en `task-web-navegacion-por-referencias` (repo `/home/jp/proyectos/kimun`). Resultado: URL hash `#/` con paneles serializados, panel activo en `?a=`, router con atrás/adelante y `popstate`, layout de hasta 3 paneles redimensionables/cerrables más modal, paleta Cmd/Ctrl+K, componente `RefLink` y vistas IDE/Autoría/Catálogo/Grafo registradas y adaptadas a `{ref, open}`. Límites: solo `src/App.jsx`, nuevo `src/shell/`, `src/components/RefLink.jsx`, `src/services/kimunClient.js`, `src/views/*.jsx`, tests vitest y `e2e/navigation.spec.js`; quedan fuera las vistas nuevas de grafo, notación y documentos. Depende de `task-referencias-comunes-entre-vistas` (declarada ya integrada).

## AMBIGUEDADES

1. «Un cuarto panel reemplaza al ultimo»: no aclara si sustituye el último panel de la fila o el activo; obliga a inventar la política de reemplazo.
2. «el panel activo va en '?a=<indice>' dentro del hash»: el formato exacto (posición del `?`, separador con `|`, ejemplo sin query) no está definido; obliga a inventar el parser/serializador.
3. «{id, title, accepts(kind)->bool, Component}»: no se indica qué vista acepta qué clases de ref; obliga a inventar el mapeo.
4. «un Map de cache por ref que se vacia despues de cualquier guardado»: no define cómo detecta el guardado; obliga a inventar un evento o API.
5. «una paleta Cmd+K busca archivos, terminos y nodos»: no precisa si «nodos» son todos los del grafo o solo términos; obliga a inventar el filtro.
6. «RefLink ... rotulo, origen ... y estado»: no especifica de qué campos de `GET /api/resolve` salen; obliga a inventar el contrato.
7. «adaptar src/views/*.jsx para recibir {ref, open}»: sin indicar qué ref recibe Catálogo o Grafo; obliga a inventar valores por defecto.

## DRY-RUN

Lecturas: App.jsx, views existentes, kimunClient.js, e2e actuales y contrato de resolve. Cambios previstos: registro de vistas, router hash, shell de paneles, paleta, RefLink, adaptación de vistas, tests y e2e nueva. Dependencias: endpoint `/api/resolve` y `/api/graph` disponibles; e2e requieren `KIMUN_POD`. Validaciones futuras: `npm test`, `npm run build` y `npm run test:e2e` con las tres suites existentes verdes. Nada se ejecuta aquí.

## FUTURO

Otro nodo ejecutará la implementación y las validaciones; un humano resolverá las ambigüedades 1–7 y aceptará el resultado (e2e de paleta, split y atrás, más suites verdes y build limpio).
