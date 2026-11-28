# Vistas separadas sobre el grafo: referencias comunes, vistas como query + notación, migración de specIR y graph_ui

> Borrador del coordinador (2026-11-27, noche). Primero van las palabras del dueño, textuales y entre «»; después, bajo «Lectura» y «Diseño», el diseño del coordinador. Ese diseño no es decisión del dueño. El dueño pidió escribir el trabajo como tareas del desk e implementarlo sin esperar revisión: «escribe todo lo que hay que hacer como tareas en desk y tirate a implementar».

## 1. Palabras del dueño (2026-11-27)

Después de comparar `prototypes/kimun-web` con SLDB Surface (`~/proyectos/SLDB_1/sldb/surface`):

> «Creo que ninguno de los dos esta cumpliendo en realidad lo que debería. pero de la mezcla de los dos si o si va a salir algo mejor»

Ante la propuesta de juntar todo en una UI de tres columnas:

> «No, una sola UI en tres columnas nunca es una solucion.
>
> Mi idea va mas por separar y mejorar la parte central que es la de grafos.
>
> Kimun debe ser capaz de varias cosas
> 1- extraer conocimiento desde documentos externos mediante anchoring. El anchoring es a traves de tree-sitter (y probablemente algo mas)
> 2- condensar conocimiento en grafos ordenados, donde los nodos (Y las relaciones!) estan tipados (y se pueden declarar libremente, no es necesario ponerse la soga al cuello aca).
> 3- proyectar "vistas de esos nodos" o "queries sobre esos nodos" en diagramas que tengan algun significado semantico (maquinas de estado, puml, bpmn3, mindmap, jerarquias, etc) (aca specIR tiene bastantes avances) -> aca es muy importante que eso debe permitir edicion tambien, pero eso lo podemos dejar para cuando nos traigamos la ui de graph_ui
> 4- funcionar como un editor estructural
> 5- generar documentos desde el grafo (y tener un subset de documentos que deben ser "reversibles")
> 6- funcionar como editor de markdown/codigo, propagando el cambio (y quizas haciendo cosas como creando un nodo de correccion o comentario o etc).
> 7- y muy importante, navegar por documentos.
> --- el resto de cosas como hooks, y wea
>
> Cada uno de esos pueden ser componentes, vistas, modales, etc. Y tiene que haber navegabilidad y "un lenguaje semantico comun" entre vistas. PERO no puede meterse todo en una sola pantalla. Quizas si cosas separadas como mostrar el diagrama de vecindad o query para poder navegar por el store mientras tienes el buscador de documentos abierto. O mostrar el diagrama de los nodos que salen del marcado (que tiene que estar highlighted) de un documento. O mostrar la estructura que generó otro documento. Pero esa composicion de ventanas tiene que ser mas bien flexible. No todo de una»

Sobre specIR y graph_ui:

> «No, no es que specIR/graphUI vaya despues. es urgente, pero es algo que ya esta avanzado y hay que migrar mas que nada»

> «Mira, antes de que te tires, piensa un poco en como va a usar esto un humano.»

> «que importa. escribe todo lo que hay que hacer como tareas en desk y tirate a implementar. No voy a ver esta wea hasta que hayas hecho todo.»

## 2. Lectura: cómo lo usa una persona

Esta sección es del coordinador. Una persona llega a kimun con una de estas necesidades:

1. **Orientarse en un proyecto ajeno.** Parte de un nombre o un documento, nunca del grafo entero.
2. **Leer y entender.** Lee un documento con lo marcado resaltado y pregunta qué es, dónde más aparece y de qué depende.
3. **Saber qué cambió.** Un archivo cambió en git: qué anclajes se rompieron y qué depende de ellos (`00-nucleo.md` 2.4).
4. **Registrar lo que entendió.** Selecciona, nombra la relación como quiera y queda declarado.
5. **Explicar o decidir.** Arma un diagrama desde una pregunta, y lo que corrige vuelve al grafo.
6. **Producir un documento.** Lo genera desde el grafo y, si es reversible, lo corrige ahí.

Consecuencias de diseño:

- Siempre se parte de algo concreto (un documento, un nombre o una query). El grafo se muestra como vecindad o resultado alrededor de un foco, nunca entero.
- Todo es un vínculo y se abre en su vista natural o al lado. La composición de ventanas es libre porque las vistas solo comparten referencias.
- Cada vista se describe con una referencia más un tipo de vista. Tiene dirección propia (URL), historial y se puede copiar. Los agentes y el CLI usan la misma referencia.
- El origen (fuente, propio o generado) y la frescura (vigente, cambiado o roto) se ven siempre.
- La puerta de entrada es un buscador o paleta de comandos, no un menú de pantallas.

## 3. Diseño

### 3.1 El lenguaje semántico común: referencias

Una referencia es un string canónico que nombra algo del mundo de kimun. Extiende los IDs de nodo que ya produce `kimun.plugins.graph-db/node-id`:

| Prefijo | Nombra | Ejemplo |
|---|---|---|
| (ninguno) o `term:` | un término | `RingZeroNamespace`, `term:UI.view` |
| `at:` | un anclaje: ruta y localizador | `at:src/kimun/kernel/db.cljc#[{:ns "kimun.kernel.db"}]` |
| `doc:` | un archivo o documento entero | `doc:README.md` |
| `files:` | un patrón de archivos | `files:src/**/*.cljc` |
| `generated:` | un archivo generado | `generated:docs/guia.md` |
| `prop:` | una proposición | `prop:<id>` |
| `rel:` | un tipo de relación | `rel:requires-ns` |
| `view:` | una vista declarada | `view:arquitectura` |

Vive en el anillo 0 (`kimun.kernel.ref`): `parse`, `render`, la clase y el rótulo, sin I/O. El SDK resuelve una referencia contra la sesión con `(resolve-ref s)`, que devuelve clase, rótulo, origen, estado y vistas donde se puede abrir. El bridge lo expone. La web usa la referencia en la URL.

### 3.2 Grafo ordenado y tipado

Los nodos y las relaciones se tipan libremente, y la jerarquía sale de los puntos de los nombres (`UI.view.dashboard` ⊂ `UI.view`). Esto ya es así para los tipos en `kimun.kernel.types` y se aplica también a los nombres de relación. Un grafo ordenado es una vista que agrupa nodos por jerarquía (compuestos) en vez de dibujarlos planos.

### 3.3 Vistas = query + notación

Una vista es un dato con dos partes: qué nodos entran y cómo se dibujan.

- **Qué entra:**
  - `{:focus ref :depth n :direction :out|:in|:both :relations [..] :types [..]}` para una vecindad;
  - `{:query '[:find ...]}` para Datalog;
  - `{:hierarchy "UI"}` para una jerarquía.
- **Cómo se dibuja:** una notación con el contrato de `~/proyectos/SLDB_1/spec2viz/docs/notation-contract.md`:
  - un glifo por nodo, el primero cuyo `where` se cumple;
  - un link por relación, con `draw: line|nest`;
  - marcas y layout.

  El resolver de kimun devuelve el mismo JSON de `§11`, así los módulos de dibujo de graph_ui se migran sin reescribirse.

Las ocho notaciones incluidas de spec2viz se portan como EDN (estados, clases, secuencia, componentes, actividad, despliegue, matriz y la de vista-matriz). Se agregan dos: `mindmap` y `hierarchy`. Una vista se puede declarar en `kimun/*.clj` con `(def-view nombre "doc" {...})`.

### 3.4 Exportar a specIR

specIR y sldb ya renderizan a texto (PlantUML, Mermaid, BPMN, D2). kimun no reimplementa esos renderers: `kimun view export` escribe el spec YAML que specIR consume, y se valida con `sldb notations validate`. Es el adaptador periférico que permitió el dueño el 2026-11-16 («cosas "perifericas" para las que sea mas facil hacer adaptadores a python o sdk»).

### 3.5 Web: vistas separadas y navegables

`prototypes/kimun-web` deja de ser cuatro pantallas fijas:

- La dirección es `#/<vista>/<ref>`, con historial.
- Cualquier vista se abre en el panel actual, al lado o en un modal. Los paneles se cierran y se redimensionan.
- Una paleta (Cmd+K) busca documentos, términos y nodos.
- Todo nodo, anclaje o documento se muestra como vínculo (`RefLink`) con su origen y estado.

Vistas:

| Vista | Qué hace |
|---|---|
| Grafo por foco | Vecindad o query, agrupada por jerarquía |
| Notación | El dibujo migrado de graph_ui, sobre la misma vista con otra notación |
| Documentos | Navegador y lectura con lo marcado resaltado, más los accesos «nodos del marcado» y «qué lo generó» |
| IDE, REPL y Autoría | Las existentes, ahora como vistas abribles |

### 3.6 Escritura segura

Hoy un guardado de Autoría pisa el archivo sin comparar. Desde ahora toda escritura lleva el hash del contenido que se leyó, y si el archivo cambió responde un conflicto 409 sin escribir. Es la regla `expected` de SLDB Surface y graph_ui. Crear una relación desde el grafo usa `declare-add!` con esa misma regla.

## 4. Tareas

Todas tocan el mismo repo, así que van en serie en un solo worktree, de la más corta a la más larga cuando no dependen entre sí. Cada tarea se integra a `main` con squash y se cierra en el desk al integrarse.

1. `task-control-de-conflictos-al-guardar`
2. `task-referencias-comunes-entre-vistas`
3. `task-vistas-como-query-con-jerarquia`
4. `task-notaciones-de-specir-en-kimun` (depende de 3)
5. `task-exportar-vista-a-spec-de-specir` (depende de 4)
6. `task-web-navegacion-por-referencias` (depende de 2)
7. `task-web-vista-de-grafo-por-foco` (depende de 3 y 6)
8. `task-web-notaciones-migradas-de-graph-ui` (depende de 4 y 7)
9. `task-web-navegador-de-documentos` (depende de 6 y 7)
10. `task-web-crear-relacion-desde-el-grafo` (depende de 1 y 7)
11. `task-legibilidad-del-grafo-por-foco` (agregada el 2026-11-28 al ver el grafo real: con foco `kimun.kernel.db` y profundidad 2 salían 534 aristas para 102 nodos)

Estado al 2026-11-28: las once integradas en `main` y cerradas en el desk; la evidencia está en `runs/subagents/2026-11-28-task-*/`.

Al drawer, porque tienen diseño abierto:

- documentos reversibles (capacidad 5);
- propagación de ediciones con nodos de corrección o comentario (capacidad 6);
- editor estructural más allá de los bloques (capacidad 4);
- edición de diagramas con notación (más allá de crear relaciones).
