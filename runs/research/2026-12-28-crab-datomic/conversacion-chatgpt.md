# Explicación de MilaDB

## JP

Me podriai decir que es mila db?

---

## ChatGPT

**MilaDB** es un cliente móvil para administrar bases de datos MySQL y MariaDB. Básicamente, un equivalente a DBeaver para el celular.

Permite:

- Ejecutar consultas SQL con autocompletado.
- Explorar y modificar tablas y registros.
- Importar y exportar SQL, CSV y JSON.
- Conectarse mediante túneles SSH y SSL/TLS.

Está desarrollado con React Native y Expo, y disponible para Android e iOS. <Cite ref="turn465165919search0"/>

**No es un motor de bases de datos en sí mismo.**

¿Te referías a este o quizás a **Milvus DB**, la base de datos vectorial open source?

---

## JP

Que es milvus db?

---

## ChatGPT

**Milvus** es una base de datos vectorial open source, diseñada para almacenar embeddings y realizar búsquedas por similitud a gran escala.

A diferencia de PostgreSQL, que tradicionalmente busca coincidencias exactas, Milvus está especializado en encontrar los vectores más cercanos a otro vector.

## ¿Cómo funciona?

<svg viewBox="0 0 340 200" width="100%">
  {#each [[55,55],[76,38],[88,71],[46,92],[110,50],[73,100],[103,88],[240,125],[250,146],[275,115],[292,151],[262,96],[230,157],[275,168],[186,35],[160,152]] as p}
  <circle cx={p[0]} cy={p[1]} r="4" fill="#94a3b8"/>
  {/each}
  <circle cx="79" cy="68" r="42" fill="#16a34a" fillOpacity=".08" stroke="#16a34a" strokeDasharray="4 4"/>
  {#each [[88,71],[55,55],[103,88]] as p}
  <path d={`M79 68 L${p[0]} ${p[1]}`} stroke="#16a34a" strokeWidth="1.5"/>
  <circle cx={p[0]} cy={p[1]} r="5" fill="#16a34a"/>
  {/each}
  <circle cx="79" cy="68" r="6" fill="#f59e0b" stroke="#b45309"/>
  <text x="124" y="17" fill="currentColor" fontSize="11">Espacio de embeddings</text>
  <circle cx="20" cy="188" r="4" fill="#f59e0b"/>
  <text x="30" y="192" fontSize="10" fill="currentColor">Consulta</text>
  <circle cx="104" cy="188" r="4" fill="#16a34a"/>
  <text x="114" y="192" fontSize="10" fill="currentColor">Resultados similares</text>
</svg>

Almacenas vectores junto con sus metadatos y puedes recuperar los K vecinos más cercanos sin tener que comparar exhaustivamente todos los registros.

## Comparación

| Base de datos | Especialización |
|---|---|
| PostgreSQL + pgvector | Datos relacionales y vectoriales |
| Milvus | Búsqueda vectorial a gran escala |
| Qdrant | Vectores y filtrado por metadatos |
| Chroma | Prototipos y aplicaciones RAG |
| FAISS | Librería de búsqueda vectorial, no una BD completa |

## ¿Qué tiene de interesante Milvus?

- Arquitectura distribuida, separando almacenamiento y cómputo.
- Índices HNSW, IVF y otros algoritmos de búsqueda aproximada.
- Búsqueda híbrida con vectores densos y dispersos.
- Filtrado por metadatos.
- Soporte para aceleración mediante GPU.
- Despliegue local mediante Milvus Lite.

**Su principal gracia es la escalabilidad:** tiene sentido cuando manejas millones o incluso miles de millones de embeddings.

Para sistemas agénticos pequeños o medianos donde ya utilizas PostgreSQL, probablemente pgvector sea suficiente y operacionalmente más sencillo.

---

## JP

En que está escrito milvus?

---

## ChatGPT

Milvus está escrito principalmente en **Go y C++**, con algunos componentes en Rust.

| Lenguaje | Responsabilidad |
|---|---|
| **Go** | API, coordinación, servicios distribuidos y escalabilidad. |
| **C++** | Motor vectorial, indexación y operaciones matemáticas. |
| **Rust** | Búsqueda de texto completo mediante Tantivy. |
| **Python** | SDK y herramientas de integración. |

Su motor de búsqueda vectorial se llama **Knowhere**. Abstrae diferentes librerías y algoritmos de búsqueda, permitiendo ejecutar operaciones tanto en CPU como en GPU. Go se comunica con este motor mediante CGO. <Cite refs={["turn890067479search0","turn890067479search1","turn890067479search2"]}/>

Repositorios:

- [Milvus](https://github.com/milvus-io/milvus)
- [Knowhere](https://github.com/milvus-io/knowhere)

En comparación, **Qdrant está escrito principalmente en Rust**, mientras que FAISS está escrito en C++.

---

## JP

Ya no, mira miladb esta escrito en clojure, supongo, lo vi en una charla de clojure

---

## ChatGPT

¡Ahora sí! Tenías razón. **MilaDB** es una base de datos escrita en Clojure, desarrollada por Benny Andresen y presentada en Dutch Clojure Days 2026.

Combina características de Datomic y SQLite:

- **Embedded:** corre dentro del proceso de tu aplicación, sin servidor independiente.
- **Datalog:** utiliza consultas declarativas de estilo Datomic.
- **Inmutabilidad:** la base de datos se trata como un valor.
- **Time travel:** permite consultar estados históricos.
- **Cero dependencias externas.**
- Motor de almacenamiento inspirado en bbolt y LMDB. <Cite refs={["turn780957766search3","turn318335424view0"]}/>

Su propuesta es tener algo parecido a **Datomic con la simplicidad operacional de SQLite**.

Para Kimun podría ser particularmente interesante, considerando que buscas persistencia local, relaciones consultables e historial de cambios sin levantar infraestructura adicional.

- [Repositorio MilaDB en Radicle](https://radicle.network/nodes/rosa.radicle.network/rad%3Az31B2pnXYDMJEeiwZ3Md97efTFDKg)
- [Presentación en Dutch Clojure Days](https://clojuredays.org/)

No pude acceder directamente al código fuente todavía, por lo que queda por verificar su madurez, rendimiento y compatibilidad con Babashka.

---

## JP

Como es eso? Me podriai explicae en detalle eso de “datomic con la simplicidad de sqlite”

---

## ChatGPT

La idea es que **MilaDB intenta combinar el modelo de datos de Datomic con la forma de ejecutar y almacenar una base de datos de SQLite**.

Son dos aspectos independientes: cómo representas la información y cómo opera físicamente la base de datos.

## 1. La parte de Datomic: almacenar hechos

En una base de datos relacional tradicional tienes tablas y filas. En Datomic almacenas hechos llamados *datoms*, que representan:

- Entidad.
- Atributo.
- Valor.
- Transacción.
- Si el hecho fue afirmado o retractado.

<box border radius="lg" padding={3} gap={2}>
  **Base de datos tradicional**
  <table>
    <table-row>
      <table-cell>**ID**</table-cell>
      <table-cell>**Nombre**</table-cell>
      <table-cell>**Edad**</table-cell>
    </table-row>
    <table-row>
      <table-cell>101</table-cell>
      <table-cell>Pedro</table-cell>
      <table-cell>30</table-cell>
    </table-row>
  </table>
  <divider/>
  **Modelo de Datomic**
  <table>
    <table-row>
      <table-cell>**Entidad**</table-cell>
      <table-cell>**Atributo**</table-cell>
      <table-cell>**Valor**</table-cell>
    </table-row>
    <table-row>
      <table-cell>101</table-cell>
      <table-cell>:nombre</table-cell>
      <table-cell>Pedro</table-cell>
    </table-row>
    <table-row>
      <table-cell>101</table-cell>
      <table-cell>:edad</table-cell>
      <table-cell>30</table-cell>
    </table-row>
  </table>
  <caption>Representación simplificada, sin las columnas de transacción y afirmación.</caption>
</box>

Esto permite representar relaciones entre entidades naturalmente, como en un grafo, y consultarlas mediante Datalog.

## 2. La inmutabilidad y el tiempo

Cuando Pedro cumple 31 años, conceptualmente no sobrescribes el hecho anterior. Registras su retractación y afirmas el nuevo valor.

<card gap={3}>
  <row align="center">
    <badge>t₀</badge>
    <box border radius="md" padding={2} flex={1}>
      Pedro tiene 30 años
    </box>
  </row>
  <row align="center">
    <badge>t₁</badge>
    <box border radius="md" padding={2} flex={1}>
      <text color="danger">− Pedro tiene 30 años</text>
      <text color="success">+ Pedro tiene 31 años</text>
    </box>
  </row>
  <divider/>
  {@body const [version,setVersion] = DIL.useState("1")}
  <segmented-control value={version} onChange={setVersion} options={[{"label":"Estado t₀","value":"0"},{"label":"Estado t₁","value":"1"}]}/>
  <box background="surface-secondary" radius="md" padding={3}>
    <caption>Resultado de consultar la edad de Pedro</caption>
    <title size="2xl" color="default">{version==="0"?30:31} años</title>
  </box>
</card>

Puedes consultar distintos estados históricos sin tener que mantener manualmente tablas de auditoría.

Eso es lo que Datomic denomina **database as a value**: una versión de la base de datos puede tratarse como un valor inmutable dentro de tu programa. <Cite ref="turn446492702search4"/>

## 3. La parte de SQLite: arquitectura

La diferencia está en cómo despliegas el motor.

<card gap={3}>
  **Datomic Pro**
  <box border radius="md" padding={2} align="center">Aplicación Clojure</box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <grid columns={2} gap={2}>
    <grid-item>
      <box background="surface" border radius="md" padding={3} align="center">Peer / motor de consultas</box>
    </grid-item>
    <grid-item>
      <box background="surface" border radius="md" padding={3} align="center">Transactor</box>
    </grid-item>
  </grid>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={2} align="center"><icon name="database" size="xl"/> Servicio de almacenamiento</box>
  <divider/>
  **MilaDB**
  <box border radius="lg" padding={3} gap={2}>
    <caption>Mismo proceso</caption>
    <box border radius="md" padding={2} align="center">Aplicación Clojure</box>
    <row justify="center"><icon name="arrow-down" color="secondary"/></row>
    <box background="#15803d" radius="md" padding={3} align="center" theme="dark">Motor MilaDB</box>
  </box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={2} align="center"><icon name="hard-drive" size="xl"/> Almacenamiento local</box>
</card>

MilaDB elimina la necesidad de mantener servicios separados. El motor funciona como una librería dentro de tu aplicación, igual que SQLite. <Cite ref="turn446492702search0"/>

Ojo: Datomic también tiene una versión embebida llamada Datomic Local.

## 4. Comparación

| Característica | SQLite | Datomic Pro | MilaDB |
|---|---|---|---|
| Modelo | Relacional | Entidad-atributo-valor | Estilo Datomic |
| Consultas | SQL | Datalog | Datalog |
| Historial nativo consultable | No | Sí | Sí |
| Base de datos como valor inmutable | No | Sí | Sí |
| Motor embebido | Sí | No completamente | Sí |
| Arquitectura distribuida | No | Sí | No anunciada |

## 5. ¿Por qué sería interesante para Kimun?

Podrías utilizar MilaDB para persistir directamente el grafo semántico de los documentos:

- Nodos y relaciones.
- Historial de transformaciones del AST.
- Consultas sobre versiones anteriores.
- Detección de cambios semánticos entre transacciones.

Todo esto sin levantar un servicio de base de datos aparte.

**La gracia sería tener un grafo persistente, temporal y consultable como una simple dependencia de Clojure.**

Eso sí, todavía habría que verificar directamente su implementación, especialmente cómo almacena el historial, qué tan costosas son las consultas temporales y si es compatible con Babashka.

---

## JP

Eso contra datomic local

---

## ChatGPT

Ahí la diferencia es bastante menor. **Datomic Local ya ofrece prácticamente la misma propuesta conceptual que MilaDB.** También es embebido, persistente y no necesita un servidor independiente.

## Comparación

| Característica | Datomic Local | MilaDB |
|---|---|---|
| Base de datos embebida | Sí | Sí |
| Persistencia en disco | Sí | Sí |
| Datalog | Sí | Sí |
| Inmutabilidad | Sí | Sí |
| Time travel | Sí | Sí |
| Database as a value | Sí | Sí |
| Dependencias | JVM y librerías | Clojure, sin dependencias adicionales declaradas |
| Motor de almacenamiento | Propio | Inspirado en bbolt/LMDB |
| Madurez | Consolidada | Proyecto reciente |
| Compatibilidad con Babashka | No directamente | Por verificar |

La diferencia importante estaría en **la implementación del motor de almacenamiento y su consumo de recursos**, no tanto en el paradigma. <Cite refs={["turn498137738search0","turn498137738search1"]}/>

## ¿Dónde podría ganar MilaDB?

Datomic Local tiene algunas limitaciones documentadas:

- Requiere 32 bytes de heap JVM por datom.
- Máximo de 100.000 datoms por transacción.
- Strings limitados a 4.096 caracteres. <Cite ref="turn498137738search0"/>

Eso significa que su consumo mínimo de heap escala aproximadamente así:

| Datoms | Heap requerido |
|---:|---:|
| 1 millón | 32 MB |
| 10 millones | 320 MB |
| 100 millones | 3,2 GB |

MilaDB podría ofrecer una estrategia de almacenamiento más eficiente, pero todavía no tengo benchmarks que lo demuestren.

**Para Kimun**, evaluaría principalmente tres cosas:

- Compatibilidad con Babashka.
- Consumo de RAM y velocidad de arranque.
- Coste de almacenamiento del historial.

Si MilaDB no ofrece ventajas significativas en esos tres aspectos, preferiría Datomic Local por su madurez.

---

## JP

Pregunta, a que te refieres con transaccion? Me podrias explicar datomic mas en profundidad?

---

## ChatGPT

Sí. Para entender Datomic hay que cambiar un poco el concepto de qué es una base de datos.

**Datomic no modela únicamente el estado actual de las cosas, sino también los hechos que han construido ese estado a través del tiempo.**

## 1. ¿Qué es un datom?

Es la unidad fundamental de información de Datomic. Tiene cinco componentes:

\[
d=(E,A,V,T,O)
\]

| Componente | Significado |
|---|---|
| E | Entidad |
| A | Atributo |
| V | Valor |
| T | Identificador de transacción |
| O | Si el hecho se afirma o se retracta |

Por ejemplo:

```clojure
[42 :persona/nombre "Juan" 100 true]
```

Esto significa que en la transacción 100 se afirmó que la entidad 42 tiene como nombre Juan.

También puedes representar relaciones entre entidades:

```clojure
[42 :persona/amigo 57 100 true]
```

Así puedes representar un grafo mediante datoms.

## 2. ¿Qué es una transacción?

Una transacción es **un conjunto de modificaciones que se aplican atómicamente** a la base de datos: o se aplican todas, o ninguna.

Por ejemplo, registrar que Juan cambió de ciudad y de trabajo podría constituir una sola transacción.

```clojure
[[:db/add 42 :persona/ciudad "Berlín"]
 [:db/add 42 :persona/trabajo "Investigador"]]
```

Lo interesante es que Datomic asigna a cada transacción una posición dentro de una secuencia temporal ordenada.

<card gap={2}>
  <box border radius="md" padding={3}>
    <text color="secondary" size="xs">Transacción 100</text>
    **Creación de Juan**

    Ciudad: Santiago

    Trabajo: Ingeniero
  </box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={3}>
    <text color="secondary" size="xs">Transacción 101</text>
    **Cambio de ciudad**

    − Santiago

    + Berlín
  </box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={3}>
    <text color="secondary" size="xs">Transacción 102</text>
    **Cambio de trabajo**

    − Ingeniero

    + Investigador
  </box>
</card>

Las transacciones son atómicas, pero pueden contener desde un solo cambio hasta miles de ellos.

## 3. ¿Qué se almacena realmente?

Suponiendo que ciudad y trabajo son atributos de valor único:

| E | A | V | T | O |
|---|---|---|---|---|
| 42 | ciudad | Santiago | 100 | + |
| 42 | trabajo | Ingeniero | 100 | + |
| 42 | ciudad | Santiago | 101 | − |
| 42 | ciudad | Berlín | 101 | + |
| 42 | trabajo | Ingeniero | 102 | − |
| 42 | trabajo | Investigador | 102 | + |

Fíjate que **no sobrescribimos ningún hecho anterior**. Incluso eliminar información consiste en agregar un hecho de retractación. <Cite ref="turn678309200search5"/>

## 4. El tiempo es una dimensión de consulta

{@body const [tx,setTx]=DIL.useState("102")}
<card gap={3}>
  <caption>Selecciona una transacción para consultar el estado de la base de datos.</caption>
  <segmented-control options={[{"label":"100","value":"100"},{"label":"101","value":"101"},{"label":"102","value":"102"}]} value={tx} onChange={setTx}/>
  <grid columns={2}>
    <grid-item>
      <box background="surface-secondary" padding={3} radius="md">
        <caption>Ciudad</caption>
        <title size="lg">{tx==="100"?"Santiago":"Berlín"}</title>
      </box>
    </grid-item>
    <grid-item>
      <box background="surface-secondary" padding={3} radius="md">
        <caption>Trabajo</caption>
        <title size="lg">{tx==="102"?"Investigador":"Ingeniero"}</title>
      </box>
    </grid-item>
  </grid>
  <caption>Historial acumulado de datoms</caption>
  {#each [{t:100,a:"ciudad",v:"Santiago",op:"+"},{t:100,a:"trabajo",v:"Ingeniero",op:"+"},{t:101,a:"ciudad",v:"Santiago",op:"−"},{t:101,a:"ciudad",v:"Berlín",op:"+"},{t:102,a:"trabajo",v:"Ingeniero",op:"−"},{t:102,a:"trabajo",v:"Investigador",op:"+"}].filter(x=>x.t<=Number(tx)) as d}
    <row align="center">
      <text color="secondary" size="sm">{d.t}</text>
      <badge color={d.op==="+"?"success":"danger"}>{d.op}</badge>
      <text>{d.a}</text>
      <spacer/>
      **{d.v}**
    </row>
  {/each}
</card>

Datomic ofrece operaciones como:

| Operación | Resultado |
|---|---|
| `db` | Estado actual |
| `as-of` | Estado en un punto anterior |
| `since` | Datos incorporados después de un punto |
| `history` | Historial de afirmaciones y retractaciones |
| `with` | Aplicar hipotéticamente una transacción sin persistirla |

El tiempo representa cuándo se registró un hecho, no necesariamente cuándo ocurrió en el mundo real.

## 5. ¿Cómo hace esto sin ser extremadamente lento?

Mantiene cuatro índices de datoms, ordenados de maneras distintas.

| Índice | Sirve para |
|---|---|
| EAVT | Obtener los atributos de una entidad. |
| AEVT | Buscar entidades por atributo. |
| AVET | Buscar por atributo y valor. |
| VAET | Recorrer relaciones en dirección inversa. |

Son índices que contienen los propios datos, no solamente referencias hacia ellos. <Cite ref="turn678309200search0"/>

Además, Datomic utiliza estructuras de datos persistentes e inmutables que permiten compartir información entre versiones.

<svg viewBox="0 0 340 180" width="100%">
  <g stroke="#94a3b8" strokeWidth="1.5" fill="none">
    <path d="M85 38 L45 95 M85 38 L150 95 M255 38 L150 95 M255 38 L290 95"/>
    <path d="M45 95 L25 145 M45 95 L65 145 M150 95 L130 145 M150 95 L170 145 M290 95 L270 145 M290 95 L310 145"/>
  </g>
  <rect x="48" y="7" width="74" height="32" rx="5" fill="#64748b"/>
  <rect x="218" y="7" width="74" height="32" rx="5" fill="#16a34a"/>
  <text x="85" y="27" fill="white" textAnchor="middle" fontSize="11">Versión 1</text>
  <text x="255" y="27" fill="white" textAnchor="middle" fontSize="11">Versión 2</text>
  {#each [45,150,290] as x,i}
    <rect x={x-19} y="79" width="38" height="32" rx="5" fill={["#64748b","#0d9488","#16a34a"][i]}/>
  {/each}
  {#each [25,65,130,170,270,310] as x,i}
    <rect x={x-12} y="134" width="24" height="22" rx="4" fill={i<2?"#64748b":i<4?"#0d9488":"#16a34a"} fillOpacity=".65"/>
  {/each}
  <text x="150" y="66" fill="currentColor" fontSize="10" textAnchor="middle">Compartido</text>
</svg>
<caption>Representación conceptual del structural sharing: las versiones reutilizan las estructuras que no han cambiado.</caption>

No necesita duplicar la base de datos completa por cada transacción ni reproducir todo el historial para cada consulta.

## 6. ¿Qué pasa con el esquema?

Datomic tiene esquema, pero define atributos en lugar de tablas.

- Tipo de valor.
- Cardinalidad (uno o muchos valores).
- Unicidad.
- Referencias hacia otras entidades.

Las entidades pueden combinar diferentes atributos sin pertenecer necesariamente a una tabla o clase predefinida.

## 7. ¿Cuáles son las desventajas?

- Las transacciones de una misma base de datos se serializan.
- El historial aumenta el consumo de almacenamiento.
- No está pensado para almacenar directamente archivos grandes.
- La actualización frecuente de datos efímeros puede resultar costosa.

## 8. Analogía con Git

| Git | Datomic |
|---|---|
| Commit | Transacción |
| Cambio de contenido | Afirmación o retractación |
| Snapshot del repositorio | Valor de la base de datos |
| Historial de commits | Historial de transacciones |
| Inspeccionar un commit | `as-of` |

No son equivalentes —Datomic no tiene el modelo nativo de ramas de Git—, pero la analogía sirve.

**Para Kimun, lo interesante es que podrías versionar el grafo semántico a nivel de hechos individuales, en vez de hacerlo solamente a nivel de archivos.** Y ese historial sería directamente consultable mediante Datalog.

---

## JP

Podrias revisar wittgenstein? Ahi tengo crab descrito; como lo mapeai a datomic?

---

## ChatGPT

Voy a revisar la definición de CRAB en el repo y distinguir qué partes se pueden representar directamente como datoms y cuáles requieren entidades propias.

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/search","args":{"query":"CRAB","repository_name":"jpcosec/wittgenstein","topn":20.0}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/get_repo","args":{"repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"README.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/search_commits","args":{"query":"","repository_full_name":"jpcosec/wittgenstein","topn":10.0}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"AGENTS.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/representacion-semantica.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/README.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"runs/crab_e2e/RESULTADOS.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/guia-tecnica.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/12-verdad-desconocimiento-e-inferencia.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/03-sentido-verdad-y-estados.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/sistema/README.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/21-doble-militancia-de-r.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/glosario.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/20-crab-en-el-espacio-semantico-compartido.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/sistema/del-texto-al-juego.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/23-si-determinista-vi-aprendible-y-grafos-externos.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/sistema/motor.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

Revisé la documentación actual de [Wittgenstein](https://github.com/jpcosec/wittgenstein), particularmente la representación semántica final del 22 de diciembre, el motor lógico y la separación entre sentido y verdad.

Creo que **Datomic calza bastante bien como capa de persistencia de CRAB**, aunque no reemplaza su motor lógico ni su representación neuronal.

## 1. Correspondencia fundamental

Tenemos estas dos estructuras:

| CRAB | Datomic |
|---|---|
| Contexto \(C\) | Entidad contextual |
| Relación \(R\) | Entidad relacional |
| Argumento \(A\) | Referencia a símbolo |
| Argumento \(B\) | Referencia a símbolo |
| Admisibilidad \(S_i\) | Reglas y estado de sentido |
| Verdad \(V_i\) | Atributo de valoración factual |
| Evidencia | Entidades de procedencia |
| Historial | Transacciones nativas |

La clave es que **una configuración CRAB completa se representa como una entidad de Datomic**, compuesta por varios datoms.

## 2. CRAB como entidad

<svg viewBox="0 0 340 245" width="100%">
  {#each [{x:45,y:27,k:"C",v:"Español chileno"},{x:125,y:27,k:"R",v:"Significa"},{x:215,y:27,k:"A",v:"Perro"},{x:295,y:27,k:"B",v:"Amigo"}] as n}
    <rect x={n.x-36} y="5" width="72" height="46" rx="6" fill="#64748b" fillOpacity=".13" stroke="#64748b"/>
    <text x={n.x} y="21" textAnchor="middle" fontWeight="bold" fontSize="12" fill="currentColor">{n.k}</text>
    {#if n.k==="C"}
      <text x={n.x} y="34" textAnchor="middle" fontSize="9" fill="currentColor">Español</text>
      <text x={n.x} y="45" textAnchor="middle" fontSize="9" fill="currentColor">chileno</text>
    {:else}
      <text x={n.x} y="39" textAnchor="middle" fontSize="10" fill="currentColor">{n.v}</text>
    {/if}
    <path d={`M${n.x} 51 L170 94`} stroke="#94a3b8" strokeWidth="1.4" fill="none"/>
  {/each}
  <rect x="90" y="94" width="160" height="49" rx="8" fill="#0d9488" fillOpacity=".14" stroke="#0d9488"/>
  <text x="170" y="114" textAnchor="middle" fontWeight="bold" fontSize="13" fill="currentColor">Proposición CRAB</text>
  <text x="170" y="130" textAnchor="middle" fontSize="11" fill="currentColor">Entidad #1001</text>
  {#each [{x:58,k:"Sentido",v:"Sinnvoll",c:"#0d9488"},{x:170,k:"Verdad",v:"TRUE",c:"#16a34a"},{x:282,k:"Evidencia",v:"Fragmento #27",c:"#64748b"}] as n}
    <path d={`M170 143 L${n.x} 181`} stroke="#94a3b8" fill="none" strokeWidth="1.4"/>
    <rect x={n.x-49} y="181" width="98" height="48" rx="6" fill={n.c} fillOpacity=".12" stroke={n.c}/>
    <text x={n.x} y="199" textAnchor="middle" fontSize="11" fill="currentColor">{n.k}</text>
    <text x={n.x} y="216" textAnchor="middle" fontSize="11" fontWeight="bold" fill="currentColor">{n.v}</text>
  {/each}
</svg>

En Clojure, conceptualmente:

```clojure
{:db/id       "proposicion-1001"
 :crab/c      contexto-id
 :crab/r      relacion-id
 :crab/a      perro-id
 :crab/b      amigo-id
 :crab/sense  :sinnvoll
 :crab/truth  :true
 :crab/evidence fragmento-id}
```

Los cuatro componentes serían referencias a entidades, no strings. Eso permite predicar sobre relaciones, contextos e incluso otras proposiciones.

Además, Datomic permite definir una **clave compuesta única** sobre esos cuatro atributos:

```clojure
{:db/ident       :crab/key
 :db/valueType   :db.type/tuple
 :db/tupleAttrs  [:crab/c :crab/r :crab/a :crab/b]
 :db/cardinality :db.cardinality/one
 :db/unique      :db.unique/identity}
```

Así, cada configuración CRAB tiene una identidad única, siempre que \(C\) identifique suficientemente el contexto y la partición correspondiente. <Cite ref="turn952249961search3"/>

## 3. ¿Qué hacemos con el tiempo?

Acá aparece una dimensión adicional que actualmente no forma parte de CRAB:

\[
(C,R,A,B)\longrightarrow(S,V)
\]

Con Datomic podemos consultar:

\[
(C,R,A,B,T)\longrightarrow(S_T,V_T)
\]

Donde \(T\) es el estado histórico del conocimiento.

Por ejemplo:

| Transacción | Sentido | Verdad |
|---|---|---|
| t₁ | Admisible | Desconocido |
| t₂ | Admisible | Verdadero |
| t₃ | Admisible | Desconocido |
| t₄ | Admisible | Falso |

Podemos reconstruir qué sabía el sistema en cada momento y por qué cambió su valoración.

Importante: **retractar un hecho en Datomic no equivale a declararlo falso en CRAB.** Podría simplemente pasar a desconocido.

## 4. ¿Cómo representamos los WiGames?

Según el [motor actual](https://github.com/jpcosec/wittgenstein/blob/master/wiki/sistema/motor.md), cada WiGame contiene una relación, un contexto, dos ejes y sus matrices de sentido y verdad.

| Componente | Persistencia propuesta |
|---|---|
| Contexto y jerarquía | Entidades relacionadas |
| Ejes A y B | Conjuntos de referencias |
| Firmas de R | Entidades de esquema |
| \(S_i\) | Reglas, restricciones y excepciones |
| \(V_i\) | Proposiciones con valoración factual |
| RoutingProjection | Correspondencias explícitas entre símbolos |
| Derivaciones | Referencias a premisas y reglas |

Esto permitiría utilizar las matrices actuales como **proyecciones dispersas o materializadas de la base de datos**, en vez de mantenerlas necesariamente como almacenamiento primario.

## 5. Arquitectura que propondría

<box border radius="lg" padding={3} gap={2}>
  <box border radius="md" padding={3} align="center">
    **Modelo neuronal**

    <caption>Representación semántica y propuestas CRAB</caption>
  </box>
  <row justify="center"><icon name="arrow-down-up" color="secondary"/></row>
  <box border radius="md" padding={3} align="center">
    **Motor lógico Wittgenstein**

    <caption>Admisibilidad, deducción y operaciones booleanas</caption>
  </box>
  <row justify="center"><icon name="arrow-down-up" color="secondary"/></row>
  <box border={{size:1,color:"#0d9488"}} radius="md" padding={3} gap={2}>
    <title textAlign="center" size="md">Datomic</title>
    <grid columns={2} gap={2}>
      {#each ["Proposiciones CRAB","Contextos y símbolos","Reglas y firmas","Evidencia y derivaciones","Identidades","Historial"] as item}
        <grid-item>
          <box background="surface-secondary" radius="md" padding={2} align="center">
            <text size="sm">{item}</text>
          </box>
        </grid-item>
      {/each}
    </grid>
  </box>
</box>

Los embeddings seguirían almacenándose separadamente, asociados a las identidades simbólicas, sus contextos y la versión del modelo. No materializaría el tensor de \(n^4\) componentes.

## 6. Mi conclusión

Datomic podría resolver una parte importante de Wittgenstein:

- Persistencia del conocimiento contextual.
- Identidad de proposiciones.
- Historial de cambios epistémicos.
- Trazabilidad de las inferencias.
- Consultas relacionales mediante Datalog.

Pero no resuelve automáticamente la admisibilidad lógica, la identidad semántica ni la validez de las inferencias. Esas siguen siendo responsabilidades del motor Wittgenstein.

**Lo más interesante sería tener un grafo contextual, inmutable y temporal, sobre el cual las matrices booleanas de Wittgenstein sean vistas computables.**

Es una propuesta arquitectónica basada en la documentación vigente; todavía no la he implementado ni probado contra el motor actual.

---

## JP

2 preguntas mas.
1, entiendes como relacionar owl, skos, scxml y todas esas weas que hay en kimun aca?
2, como cambia kimun con esto?

---

## ChatGPT

Voy a revisar el spec vigente de Kimun para separar la capa de representación, las ontologías y lo que cambiaría realmente en su persistencia.

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"README.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_openai_library/implicit_link::connector_openai_library/read","args":{"read":[{"ref_id":"libfile_fde3_f-7c7ccbcf2674819197472ae25b90eb9f_bcc6e1b70cac8191a02a04292f30c126"}]}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/README.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/05-estado.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/tests/wittgenstein-manifest.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/00-nucleo.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"kimun/packages/README.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/04-grafo.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/drafts/diseno-database-datomic.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/drafts/capa-g-dudas.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/17-estandares.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"docs/v2/principios.md","repository_full_name":"jpcosec/kimun"}}

---

## ChatGPT

Sí. Y revisando el repo de Kimun encontré algo importante: **ya adoptaste Datomic Local como motor de datos el 24 de diciembre**. La implementación está en transición hacia un único grafo consultable.

CRAB podría darle a ese grafo la semántica contextual que todavía falta cerrar en la capa G.

# 1. ¿Cómo se relacionan los estándares con CRAB?

La idea es que **CRAB sea la representación común**, mientras cada estándar aporta un vocabulario, una semántica o un mecanismo de evaluación especializado.

| Estándar | Rol dentro de CRAB |
|---|---|
| RDF | Representar relaciones \(R(A,B)\). |
| RDFS | Jerarquías de clases y propiedades. |
| OWL | Axiomas, propiedades lógicas e inferencia. |
| SKOS | Vocabularios, conceptos y correspondencias semánticas. |
| SHACL | Restricciones estructurales y validación de grafos. |
| SCXML | Máquinas de estado y transiciones. |
| PROV-O | Procedencia, agentes, actividades y derivaciones. |
| EARL | Resultados de verificaciones y pruebas. |
| Web Annotation | Anclaje de proposiciones a fuentes. |
| ODRL | Permisos, prohibiciones y obligaciones. |
| Hydra | Descripción de operaciones sobre APIs. |

Todos estos ya aparecen en el [manual de estándares de Kimun](https://github.com/jpcosec/kimun/blob/main/docs/v2/17-estandares.md).

## Un mismo sustrato, distintas semánticas

<box border radius="lg" padding={3} gap={2}>
  <grid columns={3} gap={2}>
    {#each ["OWL","SKOS","SCXML","SHACL","PROV-O","Hydra"] as std}
      <grid-item>
        <box border radius="md" padding={2} align="center">
          **{std}**
        </box>
      </grid-item>
    {/each}
  </grid>
  <row justify="center"><icon name="arrow-down-up" color="secondary"/></row>
  <box border={{size:1,color:"#0d9488"}} radius="md" padding={3} align="center">
    <title size="lg">CRAB</title>
    <math value="(C,R,A,B)"/>
    <caption>Representación contextual común</caption>
  </box>
  <row justify="center"><icon name="arrow-down-up" color="secondary"/></row>
  <box background="surface-secondary" radius="md" padding={3} align="center">
    **Datomic**

    <math value="(E,A,V,T,O)"/>
    <caption>Persistencia, consulta e historial</caption>
  </box>
</box>

No necesitamos inventar una representación de datos distinta para cada estándar. Sí necesitamos preservar sus reglas y operadores.

## Ejemplo: una máquina de estados SCXML

Piensa en una tarea de DeskOps.

| C | R | A | B |
|---|---|---|---|
| Ontología DeskOps | `rdfs:subClassOf` | Task | WorkItem |
| Vocabulario de estados | `skos:inScheme` | Done | TaskStatus |
| Workflow DeskOps | `scxml:transition` | InProgress | Transition01 |
| Workflow DeskOps | `scxml:target` | Transition01 | Done |
| Proyecto X | `status` | Task42 | InProgress |

Cada fila es una configuración CRAB.

Cuando se ejecuta una transición:

- **OWL** permite razonar sobre las clases involucradas.
- **SKOS** organiza el vocabulario de estados.
- **SHACL** verifica las restricciones aplicables.
- **SCXML** determina las transiciones permitidas.
- **PROV-O** registra quién ejecutó la operación.
- **Datomic** persiste el cambio y su historial.

Pero pasar una validación SHACL no implica automáticamente que una proposición sea verdadera: implica que cumple las restricciones evaluadas. <Cite ref="turn983116130search4"/>

# 2. ¿Cómo cambia Kimun?

Menos de lo que parece conceptualmente, pero bastante en su implementación.

| Componente | Situación propuesta |
|---|---|
| Núcleo del grafo | CRAB como representación canónica. |
| Persistencia | Datomic como único motor publicado. |
| Consultas | Datalog sobre Datomic. |
| Capa G | Evaluación contextual, sentido, verdad y evidencia. |
| Ontologías | Paquetes que aportan vocabulario y reglas. |
| Matrices booleanas | Vistas computables de juegos de lenguaje. |
| Embeddings | Índices derivados, sin autoridad factual. |
| Tree-sitter | Lectura estructural de fuentes. |
| Git | Versionamiento de archivos y declaraciones. |
| Merkle tree | Historial estructural si se adopta el spec propuesto. |

## La arquitectura resultante

<box border radius="lg" padding={3} gap={2}>
  <box border radius="md" padding={2} align="center">
    **Productos**

    <caption>DeskOps · specIR · Legos</caption>
  </box>
  <row justify="center"><icon name="arrow-up-down" color="secondary"/></row>
  <grid columns={2} gap={2}>
    <grid-item>
      <box border radius="md" padding={2} align="center">
        **Ontologías y reglas**
        <caption>OWL · SKOS · SCXML</caption>
      </box>
    </grid-item>
    <grid-item>
      <box border radius="md" padding={2} align="center">
        **Proyecciones**
        <caption>Documentos · UI · diagramas</caption>
      </box>
    </grid-item>
  </grid>
  <row justify="center"><icon name="arrow-up-down" color="secondary"/></row>
  <box border={{size:1,color:"#0d9488"}} radius="md" padding={3} align="center">
    **Núcleo contextual CRAB**

    <caption>Sentido · verdad · evidencia · inferencia</caption>
  </box>
  <row justify="center"><icon name="arrow-up-down" color="secondary"/></row>
  <grid columns={2} gap={2}>
    <grid-item>
      <box border radius="md" padding={2} align="center">
        **Datomic**
        <caption>Conocimiento registrado</caption>
      </box>
    </grid-item>
    <grid-item>
      <box border radius="md" padding={2} align="center">
        **Git / Tree-sitter**
        <caption>Observación de fuentes</caption>
      </box>
    </grid-item>
  </grid>
</box>

# 3. La convergencia con Wittgenstein

Creo que podemos establecer una división bastante natural:

- **CRAB:** modelo común de representación.
- **Wittgenstein:** marco lógico-semántico y arquitectura de aprendizaje.
- **Kimun:** infraestructura para observar, persistir, consultar, evaluar y materializar conocimiento.
- **Datomic:** implementación de la persistencia temporal.

Incluso Wittgenstein podría utilizar Kimun como su memoria externa de conocimiento, sin tener que desarrollar otro sistema de almacenamiento.

La decisión pendiente más importante es cerrar **D-G**, la separación entre sentido, verdad, respaldo y verificación de Kimun. La documentación actual de Wittgenstein proporciona una base mucho más desarrollada para resolverla.

Mi recomendación sería **unificar el contrato de datos CRAB entre ambos proyectos, no fusionar los proyectos completos**.

---

## JP

Ahora, otra pregunta. Para poder operativizar kimun, lo que faltaria es definir como hacemos lo que hace shacl, sparql, neo4j y wea.
Datomic dejaria hacer eso de una?

---

## ChatGPT

**Sí, en buena parte.** Datomic podría reemplazar varios de los motores que actualmente tiene Kimun, pero no implementa automáticamente todos sus estándares.

La diferencia está entre **tener los mecanismos computacionales** y **tener implementada la semántica de cada estándar**.

## 1. ¿Qué puede absorber Datomic?

| Herramienta | Función | ¿Datomic puede hacerlo? |
|---|---|---|
| SPARQL | Consultas sobre grafos | Sí, mediante Datalog, sin compatibilidad directa con SPARQL. |
| Neo4j | Recorrido y consulta de grafos | Sí, mediante referencias, joins y reglas recursivas. |
| SHACL | Validación de restricciones | Sí, implementando las restricciones como consultas y validadores. |
| OWL | Inferencia ontológica | Parcialmente, mediante reglas Datalog. |
| SCXML | Máquinas de estados | Puede persistir y consultar estados; necesita un evaluador de transiciones. |
| PROV-O | Procedencia | Sí, representándola mediante entidades y transacciones. |
| Git | Historial del conocimiento | Sí, aunque no reemplaza el versionamiento de archivos. |

Datomic proporciona consultas declarativas, reglas componibles y navegación recursiva mediante Pull. <Cite refs={["turn336689263search0","turn336689263search1"]}/>

## 2. Lo interesante: validar antes de escribir

Datomic tiene una operación llamada `with`, que permite aplicar cambios hipotéticos sin persistirlos.

<box border radius="lg" padding={3} gap={2}>
  <box border radius="md" padding={2} align="center">Estado actual de Kimun</box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={2} align="center">Propuesta de cambio</box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box background="surface-secondary" radius="md" padding={3} align="center">
    **Datomic `with`**

    <caption>Estado hipotético del grafo</caption>
  </box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <box border radius="md" padding={3} gap={1} align="center">
    **Evaluación**
    <caption>Datalog · SHACL · OWL · SCXML · verificadores</caption>
  </box>
  <row justify="center"><icon name="arrow-down" color="secondary"/></row>
  <grid columns={2} gap={2}>
    <grid-item>
      <box border={{size:1,color:"#16a34a"}} radius="md" padding={3} align="center">
        <icon name="check-circle" color="success" size="lg"/>
        **Válido**
        <caption>Persistir transacción</caption>
      </box>
    </grid-item>
    <grid-item>
      <box border={{size:1,color:"#dc2626"}} radius="md" padding={3} align="center">
        <icon name="x-circle" color="danger" size="lg"/>
        **Inválido**
        <caption>Rechazar propuesta</caption>
      </box>
    </grid-item>
  </grid>
</box>

Esto permite verificar las consecuencias de una modificación antes de aceptarla. El commit debe comprobar que la base no cambió desde la validación.

## 3. ¿Qué simplificaría en Kimun?

Yo reduciría su núcleo operacional a seis primitivas:

| Primitiva | Función |
|---|---|
| `q` | Consultar relaciones y patrones. |
| `pull` | Recuperar subgrafos. |
| `with` | Simular modificaciones. |
| `transact` | Aplicar modificaciones. |
| `as-of` | Consultar estados anteriores. |
| `history` | Consultar cambios históricos. |

Sobre ellas construiría los evaluadores especializados.

## 4. ¿Eliminaría SHACL, SPARQL y Neo4j?

- **Neo4j:** probablemente sí, como dependencia operacional, salvo que necesitemos algoritmos especializados de grafos.
- **SPARQL:** lo mantendría como interfaz de interoperabilidad, no como consulta interna obligatoria.
- **SHACL y OWL:** conservaría los estándares y sus evaluadores existentes inicialmente. Después evaluaría cuánto podemos compilar directamente a Datalog.
- **SCXML:** conservaría su semántica, pero ejecutaría las transiciones sobre Datomic.

**La arquitectura ideal sería un solo motor de datos y múltiples lenguajes de conocimiento sobre él**, en lugar de múltiples bases que mantienen copias del mismo grafo. Eso calza directamente con el principio de Kimun de tener un núcleo mínimo y una torre de abstracciones componibles.

---

## JP

Ahora, en wittgenstein tengo un principio de implementacion de evaluacion de los wi usando jax, le podis echar un ojo?

---

## ChatGPT

Voy a revisar la implementación JAX y sus pruebas, especialmente cómo representa cada \(W_i\), cómo evalúa sentido y verdad, y qué parte podría operar directamente sobre los datos de Kimun.

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/anexo-operativo-crab.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/sistema/calculo-matricial.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"experiments/crab_e2e/PROTOCOLO.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"wiki/interpretacion-logica-booleana/26-gpu-proposiciones-complejas-y-verbalizacion.md","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/system/deduction.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"runs/crab_e2e/g4/parity.json","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/system/wigame.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"runs/crab_e2e/g4/torch.json","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/matrices/boolean_matrix.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"runs/crab_e2e/g4/jax.json","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/crab/lotes.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/matrices/boolean_matrix_engine.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/crab/formulas.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/matrices/vi_matrix.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/system/wi_game_registry.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/matrices/si_matrix.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"tests/crab/test_lotes.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

{"path":"/connector_76869538009648d5b282a4bb21c3d157/link_68a3a84a32e081919b06fb1fa0f23d88/fetch_file","args":{"path":"src/operational_model/system/wi_game_queries.py","repository_full_name":"jpcosec/wittgenstein"}}

---

## ChatGPT

Sí. Le eché un ojo a Wittgenstein y encontré algo bien interesante: **ya tienes buena parte del motor de cómputo que podría necesitar Kimun**, aunque todavía no está integrado completamente.

## 1. Qué tienes implementado

Encontré tres componentes distintos:

| Componente | Implementación | Función |
|---|---|---|
| [BooleanMatrixEngine](https://github.com/jpcosec/wittgenstein/blob/master/src/operational_model/matrices/boolean_matrix_engine.py) | JAX | Álgebra matricial booleana |
| [WiGame](https://github.com/jpcosec/wittgenstein/blob/master/src/operational_model/system/wigame.py) | Python | Representación semántica de mundos locales |
| [CRAB Lotes](https://github.com/jpcosec/wittgenstein/blob/master/src/crab/lotes.py) | JAX / PyTorch / NumPy | Evaluación matricial por lotes |

El tercero es particularmente interesante. Ya soporta:

- Composición de relaciones.
- Clausura transitiva.
- Operaciones lógicas.
- Valores desconocidos mediante máscaras.
- Agrupación de matrices para procesamiento paralelo.
- Verificación de paridad entre backends.

Y, fundamentalmente, **no necesitas materializar el hipertensor CRAB completo**. Puedes operar sobre cada \(W_i\) por separado.

## 2. Cómo lo integraría con Kimun y Datomic

<box border radius="xl" padding={4} gap={1}>
  <box background="#E4EDE5" radius="lg" padding={3} theme="light" align="center">
    **Kimun**

    <text size="sm">Ontologías, restricciones, reglas y conocimiento</text>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <box background="#DFE9F7" radius="lg" padding={3} theme="light" align="center">
    **Datomic**

    <text size="sm">Persistencia CRAB, identidad, contexto e historial</text>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <box border radius="lg" padding={3} align="center">
    **Compilador de mundos locales**
    <row justify="center" gap={2}>
      {#each [1,2,3] as n}
        <box key={n} align="center" gap={1}>
          <svg viewBox="0 0 80 80" width="66px" height="66px">
            {#each Array.from({length:16},(_,i)=>i) as i}
              <rect x={2+i%4*19} y={2+Math.floor(i/4)*19} width="17" height="17" rx="2" fill={(i+n*3)%5<2?"#32976D":"#929292"} opacity={(i+n*3)%5<2?0.9:0.17}/>
            {/each}
          </svg>
          <math value={`W_${n}`}/>
        </box>
      {/each}
    </row>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <box background="#EAE3F6" radius="lg" padding={3} theme="light" align="center">
    **Wittgenstein / JAX**

    <text size="sm">Inferencia · Validación · Composición · Clausura</text>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <box border radius="lg" padding={3} align="center">
    **Resultados verificables**

    <text size="sm">Nuevos hechos, contradicciones y evidencia inferencial</text>
  </box>
</box>

Datomic sería la fuente de verdad. JAX sería el motor algebraico sobre materializaciones de esa base de conocimiento.

## 3. Qué podrías reemplazar con esto

| Tecnología | Posible equivalente |
|---|---|
| SPARQL | Datalog de Datomic |
| Neo4j | Referencias, Datalog y operaciones matriciales |
| SHACL | Restricciones semánticas y validadores |
| OWL Reasoner | Reglas de inferencia y motor Wittgenstein |
| RDF Store | Representación CRAB en Datomic |

No serían reemplazos completos de los estándares, pero sí de buena parte de sus capacidades operativas.

## 4. Qué falta corregir

Detecté cuatro puntos importantes:

- **Sentido y verdad:** el motor JAX antiguo confunde hechos desconocidos con hechos falsos. El nuevo motor mejora esto, pero aún necesita incorporar explícitamente \(S_i\).
- **Alineación simbólica:** dos matrices con dimensiones compatibles no necesariamente comparten los mismos símbolos.
- **Contexto:** las inferencias entre mundos deben estar autorizadas explícitamente.
- **Proveniencia:** el motor matricial debe permitir reconstruir qué hechos y reglas justifican una conclusión.

Además, en el [benchmark actual](https://github.com/jpcosec/wittgenstein/blob/master/runs/crab_e2e/g4/jax.json) hay paridad numérica, pero todavía no evidencia de aceleración: son matrices pequeñas y la ejecución GPU incluye costes de inicialización.

Mi revisión fue estática; no volví a ejecutar las pruebas.

## 5. Mi conclusión

Creo que la separación natural entre tus proyectos sería:

- **Kimun:** lenguaje de representación y especificación del conocimiento.
- **Datomic:** memoria persistente y temporal.
- **Wittgenstein:** semántica formal y cálculo inferencial.
- **JAX:** aceleración computacional.

Lo interesante es que podrías construir un **motor de conocimiento simbólico, contextual, temporal y vectorizado**, sin depender necesariamente de una base de datos de grafos adicional ni de un reasoner OWL externo para las operaciones que implementes.

---

## JP

La wea es que creo que shacl, owl, shrdlu, eliza son basicamente "tests" de la capacidad de crab o no? crab es una especie de lenguaje madre de ellos. Una especie de lisp vectorial en cierta forma

---

## ChatGPT

Sí, cachai que creo que esa es una interpretación bastante potente de CRAB.

**Más que un formato de representación del conocimiento, CRAB podría ser un lenguaje intermedio semántico sobre el cual implementar distintos sistemas simbólicos.** Algo parecido al rol de las S-expressions en Lisp, pero con una realización algebraica y matricial.

Desde esa perspectiva, OWL, SHACL, SHRDLU y ELIZA serían **benchmarks de expresividad y capacidad operacional** de CRAB.

## 1. Cada sistema prueba una capacidad distinta

| Sistema | Qué pondría a prueba de CRAB |
|---|---|
| RDF | Representación relacional |
| SKOS | Organización conceptual y taxonomías |
| OWL | Axiomas e inferencia lógica |
| SHACL | Validación de restricciones |
| SPARQL | Consultas y composición relacional |
| ELIZA | Reconocimiento de patrones y transformaciones simbólicas |
| SHRDLU | Razonamiento contextual, planificación y acción |
| SCXML | Transiciones de estado y comportamiento |
| Prolog | Unificación, recursión y resolución lógica |
| Lisp | Composición, evaluación y metaprogramación |

No son capacidades equivalentes: OWL trabaja con conocimiento bajo mundo abierto, SHACL valida grafos, ELIZA transforma patrones lingüísticos y SHRDLU incorpora planificación. Precisamente por eso serían buenos benchmarks complementarios. <Cite refs={["turn204680616view1","turn747547477search0","turn747547477search1","turn407164576search38"]}/>

## 2. CRAB como Lisp vectorial

La analogía me parece particularmente buena:

| Lisp | CRAB |
|---|---|
| Átomo | Vector simbólico |
| S-expression | Proposición contextualizada |
| Lista | Estructura relacional |
| Función | Operador algebraico |
| Entorno | Contexto \(C\) |
| `eval` | Evaluación sobre \(W_i\) |

La propiedad más interesante sería que **las propias reglas y operaciones puedan representarse dentro de CRAB**, de la misma manera que Lisp trata código como datos.

Eso permitiría aspirar a una forma de homoiconicidad semántica.

## 3. Una arquitectura unificada

<box border radius="xl" padding={3} gap={2}>
  <grid columns={3} gap={2}>
    {#each ["OWL","SHACL","SPARQL","ELIZA","SHRDLU","SCXML"] as name}
      <grid-item>
        <box background="surface-secondary" radius="md" padding={2} align="center">
          **{name}**
        </box>
      </grid-item>
    {/each}
  </grid>
  <box align="center">
    <icon name="arrow-down" color="secondary" size="lg"/>
    <caption>Traducción semántica</caption>
  </box>
  <box background="#E4EDE5" theme="light" radius="lg" padding={3} align="center">
    <title size="xl">CRAB</title>
    Representación intermedia universal (objetivo)
    <math value="(C,R,A,B)"/>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <box background="surface" border radius="lg" padding={3} align="center">
    **Álgebra de mundos locales**
    <math value="W_1,W_2,\\ldots,W_n"/>
    <caption>Composición · Inferencia · Evaluación · Transformación</caption>
  </box>
  <box align="center"><icon name="arrow-down" color="secondary" size="lg"/></box>
  <grid columns={2}>
    <grid-item>
      <box background="surface-secondary" radius="md" padding={3} align="center">
        **Datomic**
        <caption>Persistencia</caption>
      </box>
    </grid-item>
    <grid-item>
      <box background="surface-secondary" radius="md" padding={3} align="center">
        **JAX**
        <caption>Cómputo algebraico</caption>
      </box>
    </grid-item>
  </grid>
</box>

## 4. La hipótesis de investigación

Yo plantearía algo como:

> Distintos formalismos simbólicos pueden expresarse mediante una representación relacional contextual común y evaluarse mediante un conjunto de operadores algebraicos compartidos.

Pero hay que distinguir tres propiedades:

- **Representabilidad:** CRAB puede codificar las estructuras.
- **Equivalencia semántica:** CRAB preserva su significado.
- **Equivalencia operacional:** CRAB puede ejecutar sus operaciones y producir resultados equivalentes.

La primera no garantiza las otras dos. Todavía tendrías que demostrarlo para cada formalismo.

Y ahí creo que aparece una dirección súper interesante para Wittgenstein: **en vez de inventar benchmarks sintéticos exclusivamente, utilizar formalismos simbólicos existentes como una batería progresiva de pruebas de expresividad de CRAB.**

Cada operación que no logres representar o ejecutar revelaría una capacidad algebraica que todavía le falta al sistema.