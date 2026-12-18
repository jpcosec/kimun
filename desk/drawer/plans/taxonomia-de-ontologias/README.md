# Taxonomía de ontologías como bricks de kimun

Borrador del 2026-12-18, escrito por la sesión de specIR a pedido de JP. Todavía no es una tarea.

## El problema

Para modelar los aspectos de un sistema (arquitectura, procesos, datos, linting…), specIR usó el W3C para todo. JP lo corrigió: *"w3c es para algunas cosas, un ADL como acme es para otra. El secreto es saber decidir qué ontología representa qué cosa: una especie de taxonomía de ontologías"*.

Además pidió montarlo en kimun como **paquetes instalables**: bricks documentados en su propio sitio, autodocumentados y ubicados en el anillo que les corresponde.

## 1. La taxonomía: tres capas

| Capa | Qué representa | Ontologías |
|---|---|---|
| **representación** | cómo se dice y se comprueba cualquier cosa | RDF, RDFS, OWL, SHACL |
| **transversal** | lo que vale para todo aspecto: términos, origen, identidad, obligaciones | SKOS, PROV-O, Dublin Core, ODRL |
| **aspecto** | los conceptos propios de un dominio | uno o más estándares por aspecto (abajo) |

Los estándares de la capa aspecto:

| Aspecto | Estándar del dominio |
|---|---|
| Arquitectura | un ADL (Acme: componente, conector, puerto, rol, conexión) y C4 para los niveles de detalle |
| Procesos | BPMN |
| Dominio y herencia | UML de clases |
| Interfaz | IFML |
| Contratos | OpenAPI y Hydra para HTTP, AsyncAPI para eventos |
| Datos | DCAT |
| Resultados de prueba | EARL |
| Linting | SARIF |
| Estilo | el formato del Design Tokens Community Group |

**La regla.** El estándar del dominio decide qué conceptos existen en un aspecto. Las capas representación y transversal deciden cómo se escriben, cómo se comprueban y cómo se rastrea su origen. Una clase propia solo aparece donde ningún estándar tiene nada, y entonces se enlaza al más cercano con `skos:closeMatch`.

**Capa no es anillo.** Las tres capas viven en el anillo 1 (gramática y ontologías). La capa dice qué representa una ontología; el anillo dice de qué puede depender.

## 2. Cada ontología es un brick

Hoy:
- **Formato común:** todo en kimun ya es `(R A B)`. Los vocabularios (`resources/kimun/vocab/*.clj`) y la ontología de specIR (`kimun-plugin-specir/packages/specir/onto`) son proposiciones, y `relation` y `def-type` son atajos que se expanden a ellas.
- **Paquetes:** cada uno tiene su `pkg.edn` con `:ring`, `:requires` y `:provides`, y `pkg check` impone la monotonía de anillos.

Correspondencia con Polylith (`docs/v2/19-polylith.md`):

| Polylith | Brick de ontología |
|---|---|
| componente | el paquete de una ontología |
| interfaz (`kimun.<n>.interface.*`) | sus términos públicos: clases, relaciones y formas que otros paquetes pueden usar |
| implementación | sus formas y clases auxiliares (p. ej. `PieceNotDeprecated` en specIR) |
| medio común | `(R A B)`: es el lenguaje, no la interfaz, igual que "llamar funciones" no es la interfaz de un componente de Clojure |
| base | el lenguaje del anillo 3 que lee la sintaxis propia del estándar (texto Acme, XML de BPMN, YAML de OpenAPI) y la vuelve `(R A B)`, declarando con `:lost` lo que se pierde |

Nombre propuesto: `onto.<capa>.<nombre>`, por ejemplo `onto.representacion.shacl`, `onto.transversal.prov` u `onto.aspecto.acme`. Hoy son `vocab.<nombre>`, sin capa.

## 3. Lo que le falta a kimun

1. **Interfaz declarada.** `:provides` lista solo formas, y specIR las escribe a mano porque `refresh_manifests.py` solo estampa la huella. Debería listar todos los términos públicos y marcar los internos.
2. **Chequeo de interfaz.** El equivalente del error 101 de `poly check`: `pkg check` rechaza que un paquete use un término que otro no publica, o que use un paquete que no está en sus `:requires`.
3. **La capa en el manifiesto.** Una clave `:layer` (`:representacion`, `:transversal` o `:aspecto`), y para la capa aspecto, el aspecto y la URL del estándar del que viene.
4. **Sitio autodocumentado.** Un `pkg doc` que genere una página por paquete, ordenada por anillo y capa, sin texto escrito aparte. La página saca:
   - para qué sirve y cuándo no usarlo, del docstring del namespace (p. ej. "arquitectura de piezas y conectores; para procesos, `onto.aspecto.bpmn`");
   - las clases y relaciones, de su `rdfs:comment`;
   - las reglas, del `sh:message` de cada forma;
   - su ubicación y origen: anillo, capa, `:requires` y la URL del estándar.
5. **Paquetes de la capa aspecto que no existen todavía:** Acme, SARIF, AsyncAPI, BPMN, IFML y Design Tokens. Se compilan desde su fuente oficial cuando la tienen, como hoy los `vocab/*`. Si no publican un vocabulario RDF, se toman los nombres de sus elementos, como se hizo con SCXML (`docs/v2/17-estandares.md`).

## 4. Lo que cambia en specIR

- `kimun-plugin-specir` deja de definir conceptos de dominio por su cuenta: depende de los paquetes de la capa aspecto y agrega solo los puentes y sus reglas propias.
- Dos correcciones a lo ya hecho:
  - **arquitectura (M4d)** toma los conceptos de Acme: el conector como nodo con su protocolo, los puertos y los roles;
  - **linting (M4i)** se alinea con SARIF: regla, herramienta y resultado.

## 5. Abierto

- **Quién es dueño de cada ontología de aspecto** (JP lo decide después): si todas son patrimonio de kimun, como hoy los `vocab/*`, o si cada una se decide caso por caso, por ejemplo un paquete externo fijado en `kimun.lock.edn`, o uno que mantiene el proyecto que más la usa.
- Si el renombre de `vocab.*` a `onto.<capa>.*` vale la migración, o basta con la clave `:layer` en el manifiesto.
