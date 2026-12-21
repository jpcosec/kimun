---
estado: vigente
posee: principios de diseño (manda sobre 00-nucleo donde difieran)
fuentes: [spec de sldb: principios/*, decisiones del dueño]
al: 2026-12-21
---

# kimun: principios

> Adoptados el 2026-11-28 por pedido del dueño («necesito que adaptes esos principios acá, no que
> los discutas»). La fuente es el spec de sldb: `~/proyectos/SLDB_1/sldb/docs/spec/principios/fundamentos.md`
> (nivel 1), `principios/README.md` (nivel 2), `estructuras.md` (nivel 3) y `principios/criterios.md`.
> Esta página no los reescribe: los dice con las piezas de kimun y fija cómo se cumplen aquí.
> Manda sobre `00-nucleo.md` donde los dos difieran; `00-nucleo.md` sigue valiendo donde coincide.
> El principio 9 se incorporó el 2026-12-19 por decisión del dueño; los principios 1–8 vienen del
> spec de sldb.

## Las fuentes

Wittgenstein (hechos y relaciones, signo y símbolo, juegos con reglas, parecidos de familia, el
orden de la certeza), el Zettelkasten (unidades con dirección estable, el enlace por sobre la
clasificación, el fichero que se consulta), la autopoiesis (un adentro con topología propia, el
afuera que perturba, el observador, el sistema que actúa sobre sí) y, como apoyo, los sistemas
que mantienen justificaciones (cada conclusión guarda en qué se apoya). El detalle está en la
fuente.

## Los nueve principios, en kimun

**1. El valor sale de las relaciones.** Lo que hay en kimun son proposiciones `(R A B)` en
contexto. Un término no vale por su nombre sino por las proposiciones en que entra. Que dos cosas
sean la misma es una proposición declarada, nunca una coincidencia de nombres.
En kimun: las relaciones se declaran con `relation` y son nodos que se pueden consultar
(`rel:`); un enlace del texto es una relación más. A y B son términos, anclas, conjuntos de archivos,
proposiciones o literales; un literal es un escalar sin tipo (string, número, keyword, booleano)
o, desde el 2026-11-30, un literal con tipo XSD (`#xsd/date "2026-11-30"`, `#inst "…"`) o un
texto con idioma (`#lang/es "creador"`), guardado con su tipo
(`kimun.graph.literal`).

**2. Entre signo y símbolo no hay un paso natural: lo fijan reglas.** El archivo es signo; el
grafo de proposiciones es símbolo; los dos proyectan los mismos hechos con reglas distintas.
Toda proyección dice con qué reglas se hace, qué conserva y cómo se comprueba volviendo.
En kimun: las lecturas (`reading`), las recetas (`generated`), las vistas, las notaciones y el
export a specIR son proyecciones, y cada una declara esas tres cosas.

**3. Hay un adentro y un afuera, y el afuera perturba pero no instruye.** Adentro están las
proposiciones; afuera, los archivos. Se tocan solo por anclas (`at:`), que son los sensores. Lo
que un archivo dice hoy lo dice el archivo; qué se sigue de eso lo decide el grafo. Hasta el
archivo, el cambio lo ve git; dentro del archivo solo importa lo anclado.

**4. El sistema actúa, también sobre sí mismo.** Reglas, modelos, vistas, notaciones y plugins
son declaraciones Clojure en la misma red (homoiconicidad). Una acción del sistema es un hecho
más, con autor (quien declaró la regla que la disparó) y apoyo. Qué es un hook sigue abierto.

**5. Los tipos salen de lo que entró.** Para entrar no se exige un tipo. `def-type` y `type-of`
dicen qué es algo por un eje; puede haber muchos ejes, independientes. Un eje es una consulta
declarada (`def-view`), no una pieza del núcleo, y lo que hace falta para un caso está en el
cruce de ejes.

**6. Todo lo dicho es dicho por alguien.** Cada proposición trae quién la dijo (persona, agente
o cálculo) y cómo se supo: **observada** (salió de una fuente por una lectura), **declarada**
(alguien la escribió), **propuesta** (espera que alguien la declare o descarte) o **calculada**
(la produjo kimun; no tiene autoridad y se puede rehacer). Registrar algo no lo vuelve cierto.

**7. Saber algo es poder sostenerlo.** Una proposición vale mientras se mantiene aquello en que
se apoya. Cuando un ancla cambia, la consecuencia baja por las relaciones y no se lo lleva todo.
Adentro no se borra: lo que deja de sostenerse queda dicho, con ese hecho encima. Lo calculado
se puede rehacer.

**8. Se consulta, no se contempla.** Nadie ve el grafo entero: se le pregunta. Toda respuesta
dice hasta dónde miró y distingue «no hay» de «no se miró». Preguntar no cambia el grafo.

**9. Un núcleo mínimo y una torre de abstracciones componibles.** *(Agregado el 2026-12-19,
decisión del dueño.)* Todo producto comparte un núcleo chico y estable; sobre él, cada nivel
superior abstrae y aplica el anterior para ofrecer un lenguaje más expresivo hacia afuera
(por ejemplo: sustrato `IO`/Clojure → `(R A B)` → `datalog` → `shacl`/`owl` → ontologías y
vistas → dominios y productos como `UML`, `specIR` o `deskops`). Un nivel nunca depende de
uno más externo. Los anillos no son cajas monolíticas que se cargan enteras: son una
restricción de dirección y estabilidad sobre el grafo de bricks, y cada producto ensambla
únicamente el núcleo más el cono mínimo de bricks —propios o externos— que necesitan las
piezas que elige.

## Editar (nivel 2)

Sobre lo observado manda el archivo; sobre las consecuencias, el grafo. Un cambio se aplica
sobre la versión que se vio, conserva lo que otro tocó en otra parte y muestra el choque si
tocaron lo mismo. Un cambio vale o no vale sin importar por qué entrada se pidió (CLI, MCP, HTTP,
web): se propone, se comprueba y solo si pasa se escribe. Todo lo que se puede hacer es una
operación de kimun, y cada entrada solo la expone.

## Decisiones de adaptación (coordinador, 2026-11-28)

- **Nombres con puntos.** El dueño confirmó el 2026-11-15 que los nombres con puntos son
  jerarquía (`UI.view.dashboard` bajo `UI.view`). Para no unir cosas por cómo se llaman
  (principio 1), esa jerarquía es un hecho **calculado** (`(rdfs/subClassOf UI.view.dashboard UI.view)`
  `:by "kimun dotted-hierarchy"`, consultada por `subclass*` en `kimun.graph.hierarchy`) y se
  muestra así: vale para agrupar y consultar, no tiene autoridad, y una relación declarada la reemplaza.
- **Autor por defecto.** Una declaración escrita en `kimun/*.clj` sin autor explícito es
  **declarada** por el archivo que la contiene, y el autor se muestra como «sin autor». Lo que
  escribe kimun por una entrada (web, CLI, MCP) lleva autor explícito.
- **El kernel en módulos.** La partición de `mecanismos/modulos.md` del spec de sldb (Puertos,
  Grafo, Árboles, Consulta, Anclaje, Proyección, Sostén, Acción) es el objetivo del kernel de
  kimun. El kernel ya está repartido en esos módulos (`kimun.{base, ports, graph, query,
  trees, anchoring, projection, support, action}`); Sostén existe en su mínimo (`kimun.support.support`)
  y Acción en su segundo corte (2026-11-30, pedido del dueño: hooks y un lugar para código
  ejecutable): `(def-hook nombre "doc" {:on #{:manual :before-write :anchor-changed} :when
  <Datalog> :effect :calculate|:observe|:propose|:reject :scope :calculate|:write-inside :run
  (fn [ctx] …)})` en `kimun/*.clj`; `kimun.action.hooks` evalúa la condición con
  Consulta (si declara `:in $ ?subject`, recibe el sujeto del hecho), corre el código por el
  puerto `kimun.ports.exec` y aplica las cuatro compuertas de la definición (condición,
  autor, alcance, origen). Un hook corre a mano (`(run-hook nombre sujeto)`), antes de una
  escritura, que rechaza con `action/rejected`, o cuando se pide `(react)`: calcula la certeza
  como `(certainty)` y corre los hooks `:anchor-changed` una vez por nodo movido o suelto, con
  ese nodo como sujeto. Nunca por una consulta: `(certainty)` no dispara nada. Lo que un hook
  calcula entra a la sesión como `:calculated`; lo que observa, como `:observed`, y si es un
  ancla `(at …)` queda como extremo con la huella que Anclaje da de esa parte; lo que propone,
  como `:proposed` con su motivo. Las propuestas viven en la sesión: `(proposals)` las lista,
  `(accept-proposal id)` las declara en `kimun/*.clj` por `declare-add!` (con el autor que
  acepta, un motivo y el guardia antes de escribir) y `(dismiss-proposal id motivo)` deja
  encima el hecho del descarte, sin borrar nada. Observar y proponer solo calculan (`:scope
  :calculate`). Fuera de este corte: el disparo por cambio de estado, persistir las propuestas
  pendientes y los comandos externos.
  `scripts/check_rings.clj` hace cumplir las reglas de dependencia entre
  módulos (`bb lint`); el store viejo (`kimun.legacy`, en cuarentena) se retiró el 2026-12-02
  (`05-estado.md`).

## Criterios para revisar una pieza de kimun

Ante una pieza, una propuesta o una página: ¿de qué principio cuelga?, ¿alguno la rechaza?, ¿es
de este nivel o es técnica? Cada criterio dice qué rechaza y cómo está kimun hoy (2026-11-28, actualizado tras integrar las cuatro tareas de alineación).

| # | Rechaza | Hoy |
|---|---|---|
| 1 | Que el enlace escrito en un texto no aparezca entre sus relaciones | en parte: los enlaces de Markdown se leen aparte |
| 1 | Unir dos términos porque se llaman igual | en parte: la jerarquía por puntos se trata como calculada |
| 2 | Una proyección que no dice sus reglas, qué conserva ni cómo se comprueba | se cumple: `render-view`, `preview` y `export-check` traen `:projection`; el export se comprueba volviendo (d08c1a2b) |
| 2 | Que el código y los documentos entren con reglas tan distintas que no se puedan relacionar | en parte: tree-sitter para los dos, dos caminos de lectura |
| 3 | Tener que reescribir un documento para seguirlo | se cumple: se ancla desde `kimun/*.clj` |
| 3 | Reconectar solo un ancla cuyo destino se renombró | se cumple: el ancla queda rota y se ve |
| 4 | Reglas, vistas o notaciones que viven en el programa | en parte: notaciones y vistas son datos; una regla que calcula, observa, propone o rechaza una escritura se declara como hook en `kimun/*.clj`, y puede reaccionar a un ancla que cambió con `(react)` (Acción, segundo corte); el export a specIR tiene código por tipo de diagrama |
| 5 | Exigir un tipo para entrar | se cumple |
| 6 | Una proposición sin autor ni forma de saberse | se cumple: `:how` y `:by` en cada proposición; las entradas firman lo que escriben (ba870151); las propuestas (`:proposed`) las producen los hooks `:propose`, con el hook como autor y su motivo, y una persona las declara o descarta (Acción, segundo corte) |
| 7 | Mostrar lo sabido como vigente o caído sin bajar la consecuencia | se cumple en su mínimo: firme/movido/suelto contra la huella de git, consecuencias por caminos, re-anclar con motivo (8a5b4cd7) |
| 7 | Borrar como forma de corregir | se cumple: no hay borrado de declaraciones |
| 8 | Una respuesta vacía que no dice si miró | se cumple en las vistas: `:looked` y `:empty-reason` (d08c1a2b) |
| Editar | Rechazar un guardado porque otro tocó otra parte del archivo | se cumple: fusión en tres vías por líneas (f37bde7e) |
| Editar | Una entrada que escribe sin pasar por una operación que comprueba | se cumple en el bridge y en HTTP; las escrituras a `kimun/**/*.clj` se comprueban antes (faa22f2d) |
| 9 | Monolitizar un anillo o forzar a un producto a cargar bricks que no usa | se cumple en parte (2026-12-21): `projects/core` ensambla solo el núcleo (`base`, `ports`, `graph`, `trees`, `anchoring`, `specir-core`) y `ops` se partió en `workspace-io`, `runtime`, `detector`, `doctor` y `capabilities`; pero los conos de `cli`, `http` y `mcp` siguen abarcando casi todo el repo (`19-polylith.md`; análisis en `bitacora.md`) |
| 9 | Que un nivel inferior de abstracción dependa de uno más externo | en parte: `bb lint` impone `kernel < lib < ops < face` y monotonía `:ring` en `pkg.edn`, y el `:ring` de cada `brick.edn` guarda la monotonía; falta alinear `D3` con los manifiestos: `query`, `support` y `action` quedan fuera del núcleo estricto (`projects/core`) pero figuran en `:ring 0` (`bitacora.md`) |
