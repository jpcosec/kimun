---
estado: borrador
posee: el contexto como propiedades compartidas por una serie de hechos, la metodología con que una base resuelve sus choques y el reemplazo de doctor (nodos D3, D4 y D9 del plan del grafo contextual)
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, docs/v2/drafts/diseno-coherencia-por-contexto.md, docs/v2/00-nucleo.md, docs/v2/14-juego-del-lenguaje.md, docs/v2/tests/agente-nuevo/, runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/]
al: 2026-12-28
---

# El contexto como propiedades compartidas: índices, metodología para los choques y doctor en dos

> Borrador de diseño (`task-disenar-el-contexto-como-propiedades-compartidas-la-metodologia-para-resolver-choques-y-el-reemplazo`).
> No es autoridad y no cambia código. Sigue a `docs/v2/drafts/diseno-coherencia-por-contexto.md`,
> que acertó el fondo (un solo grafo coherente; lo que choca se resuelve, no se rechaza) y quedó
> corto en lo que JP precisó después
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`, «Segunda precisión de JP
> sobre el contexto»): trató el contexto como un nombre en una taxonomía de un solo eje y propuso
> una regla fija de kimun para «lo general vale en lo fino». Este borrador reemplaza de aquel el
> modelo (§0), el hecho en varios contextos (§4), el conflicto (§5), las preguntas (§7) y el orden
> de cortes (§8). Sus medidas de lo que kimun hace hoy al juzgar (§2 y §3) siguen valiendo y aquí
> se citan sin repetirlas.
>
> **Medido** quiere decir que hay un comando y una salida guardada en
> `runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/` (§10), sobre el commit
> `b2197815`. Lo demás es lectura del código, con archivo y línea, y se dice.
>
> Este borrador no dice qué significa que algo sea verdadero. Esa decisión (J1 del plan) sigue
> abierta y JP no la quiere cerrar. Aquí un hecho está **dicho**, **respaldado** por una fuente,
> **vigente** o no en una fecha, y **en choque** o no con otros.

## 0. El modelo, en mis palabras

Kimun guarda cosas dichas, cada una con la forma «A está en la relación R con B».

1. **Un contexto son propiedades que comparte una serie de hechos**, no un cajón con nombre.
   «Lo que el README dice de QA» es un contexto: los hechos que comparten *salir del README* y
   *hablar de QA*. Las propiedades dicen **de qué se habla** (la interfaz de una app, de varias,
   de una parte) y **cómo se dice**: el canal (un documento leído, la salida de un script, una
   pregunta directa a un cliente), el lenguaje (español libre, YAML, SKOS, RDF) y la ontología
   general.
2. **Un contexto no es puro.** Un hecho tiene varias propiedades y está en varios contextos a la
   vez: «la API usa OAuth», del README, habla de QA y de autenticación, viene de un documento y
   está en español.
3. **Lo ideal es que el hecho llegue ya indexado**: de qué habla, de dónde sale, quién lo dijo y
   cuándo. Como eso no siempre se tiene claro al escribir, la fuente, el quién y el cuándo son
   lo que permite revisarlo después.
4. **La fecha también indexa.** «Deprecada», «valió mientras usábamos tal librería», «vale hasta
   tal fecha» y «sobreescrita por esta otra» son propiedades del hecho. Lo que no está vigente
   no choca con nada.
5. **Hay un solo grafo y lo que choca se resuelve.** No todo sale de los choques, pero un choque
   suele avisar que falta revisar los contextos de esos hechos: hablan de cosas distintas y
   nadie lo escribió.
6. **De base, todo hecho vale lo mismo**: una regla, la salida de un script, un documento leído,
   una decisión humana, la propuesta de un modelo. Kimun no trae una tabla de quién gana. Cada
   base declara en su ontología qué pesa más, y esa declaración es otra cosa dicha, con autor y
   fecha.
7. **Lo general vale en lo fino, excepto en la subparte donde hay otra regla; salvo que la regla
   sea absoluta.** Cuál es cada regla lo declara la base.
8. **Kimun deja una metodología, no un reglamento**: unos pasos fijos (§4) que miran las
   propiedades de cada hecho y lo que la base declaró, y terminan en *no hay choque*, *resuelto
   por tal declaración*, *violación de una regla absoluta* o *pendiente, con sus salidas*. Se
   puede criticar, reescribir y probar.

**Tres ejemplos** (corridos en §4.3):

| Ejemplo | Qué choca | Cómo termina |
|---|---|---|
| La API de pagos | En QA el README dice OAuth y la configuración dice SAML; una regla de QA admite un solo modo. Producción dice OAuth y no participa. | La base no declaró nada: **pendiente**. El choque nombra los dos hechos y en qué difieren (la fuente, el lector, el lenguaje de la fuente). Deja de estar pendiente cuando alguien escribe de qué habla cada uno, corrige el README, depreca uno, o declara que la configuración pesa más. |
| «No dejamos cosas hardcodeadas» | La regla vale para todo el código; en los datos de prueba hay un valor hardcodeado y otra regla que lo permite. | Regla declarada absoluta: **violación**, aunque la subparte tenga su regla. Declarada con excepciones: rige la regla de la subparte, sin choque. Sin declarar: pendiente, y dice qué falta declarar. |
| «Las fechas se formatean con moment» | La regla es de marzo de 2025; en julio de 2026 un componente usa otra librería. | Con «vale mientras usemos moment» o «vale hasta el 1 de junio de 2026», la regla **ya no rige**. Preguntado como estaba en mayo de 2026, regía. Sin índice de vigencia, el componente choca con una regla vieja. |

**Lo que deduje yo y no dijiste:**

- (a) Un hecho *está en* un contexto cuando tiene todas las propiedades de ese contexto.
- (b) Las propiedades de un hecho son otras cosas dichas *sobre* ese hecho, cada una con su
  autor (§2). Así «este hecho habla de la interfaz» también se puede discutir y retirar.
- (c) Si la base no declaró nada, el choque queda pendiente: no gana lo más fino ni lo más nuevo
  (pregunta 1).
- (d) Una regla es un hecho más, con contexto, vigencia y propiedades, y cuenta solo los hechos
  que comparten aquello de lo que la regla habla (pregunta 2).

Si algo de esta sección está mal, lo que sigue no sirve: conviene corregirla primero.

## 1. Qué índices de contexto trae hoy un hecho, y cuáles faltan

Medido sobre el ejemplo de `docs/v2/tests/agente-nuevo/` en su segunda publicación
(`salida/indices-r2.txt`) y sobre este repositorio (`salida/indices-kimun.txt`). «Del proyecto»
deja fuera los vocabularios que kimun trae y lo que kimun calcula: 14 de 3398 proposiciones en el
ejemplo y 6367 de 12.397 en este repositorio.

Una proposición tiene estos campos y ninguno más: `:r`, `:a`, `:b`, `:context`, `:id`, `:at`,
`:how`, `:by`, `:source`, y a veces `:sources` y `:also-at` (sección A de las dos salidas).

### 1.1 Lo que ya trae sin que nadie lo pida

| Índice | De dónde sale | En el ejemplo (14) | En este repositorio (6367) |
|---|---|---|---|
| Un contexto de origen | `:context`: el nombre del archivo de declaraciones donde se escribió. Es uno solo, es un texto y es parte del identificador (`components/graph/src/kimun/graph/db.cljc:288`). | 14 | 6367 |
| Dónde se declaró | `:at`, archivo y línea de la declaración. | 14 | 6367 |
| Cómo llegó | `:how`: declarado, leído de una fuente, calculado por kimun o propuesto (`db.cljc:113-116`). | 7 declarados, 7 leídos | 984 declarados, 5383 leídos |
| El lector | `:by "reading archivo:línea"`: qué lector de qué archivo de declaraciones lo emitió. | 7 | 5202 |
| La fuente | `:source`, la ruta del archivo leído; `:sources` cuando dos fuentes dicen lo mismo. | 7 de 7 leídos; 1 con dos fuentes | 5383 de 5383 leídos; 0 con dos fuentes |
| La parte de la fuente | La proposición que une un fragmento con lo que dice lleva el archivo y el localizador (título, párrafo, nombre de función). | 4, 2 con localizador dentro del archivo | 5383, 4033 con localizador |
| La publicación | No está en la proposición. La base guarda cada publicación con la fecha en que kimun la tomó y el commit, y `kimun declare about --proposition ID` contesta «said since publication 1 (commit e399e11)» (`salida/escribir-r2.txt`). | 3 publicaciones | no medido |

### 1.2 Lo que falta

| Índice que nombraste | Qué hay hoy | Medida |
|---|---|---|
| De qué habla, más allá del contexto de origen | Nada. Ninguna proposición dice algo de otra, salvo las que la unen a su fuente. | Ejemplo: 4 proposiciones cuyo B es otra proposición, las 4 son «este fragmento dice esto». Repositorio: 0 (sección F). |
| El lenguaje de la fuente (Markdown, YAML, Python, SKOS, RDF) | Ningún campo. Solo se puede deducir de la extensión de la ruta. | Ejemplo: `md` 4, `yaml` 4. Repositorio: `py` 3159, `js` 851, `mjs` 603, `jsx` 589, `md` 181 (sección D). |
| El idioma | Ningún campo. Un valor literal puede llevar lengua, y solo los vocabularios importados la usan. | Literales con lengua en hechos del proyecto: 0 y 0. En los vocabularios: 765 y 895, todos `en`. |
| El canal (documento leído, salida de un script, pregunta directa a un cliente) | Nada. `:how` distingue leído de declarado, no por dónde llegó. | Ningún campo (sección A). |
| Quién, como persona | `:by` existe, pero nadie lo usa para una persona. | Ejemplo: 7 de 14 sin autor. Repositorio: 1165 con un texto que no es un lector, y todos son nombres de programas (`kimun code`, `projection TaskDoc`, `sldb`…), ninguno una persona (sección B). |
| Cuándo se dijo | Ningún campo de fecha. La documentación del código muestra `^{:by "jp" :at "2026-11-28T10:00:00Z"}` (`components/declaration/src/kimun/declaration/core.cljc:75`), pero la fecha no se guarda: escrita así, la proposición queda con `:by "jp"` y `:at {:file … :line 20}`. | `salida/escribir-r2.txt`, proposición de la línea 20; sección E: `:at` es siempre `{:file :line}`. |
| La vigencia (deprecado, vale hasta, vale mientras, sobreescrito por) | Nadie la escribe. Kimun ya trae las relaciones estándar que la dicen (`owl:deprecated`, `dcterms:valid`, `dcterms:isReplacedBy`, `prov:invalidatedAtTime`), sin ningún uso. | 0 usos en los dos; 0 proposiciones que reemplacen a otra (sección E). |
| La ontología general | La ficha de un contexto guarda una dirección web y dónde se declaró, nada más. | Con ficha: 8 de 12 contextos y 17 de 20; claves `:iri :at :how :by :context` (sección G). |
| Algo dicho de un contexto | Nada: ningún contexto aparece como A o B de una proposición. | 0 y 0 (sección F). |

En corto: kimun ya indexa bien **de dónde** viene cada hecho (archivo, parte, lector) y **en qué
publicación** se dijo. No indexa **de qué habla** más que con un nombre único, ni **cómo se
dice**, ni **cuándo**, ni **hasta cuándo**.

## 2. La forma de datos

Lo que hay que poder guardar: (1) varias propiedades por hecho, (2) propiedades de un contexto y
de una regla, (3) la vigencia, (4) lo que la base declara para resolver; todo sin cambiar ningún
identificador y sabiendo quién escribió cada cosa y dónde.

### 2.1 Las opciones y su costo

| Opción | Cómo queda «este hecho habla de la documentación» | Identificadores de hoy que cambian | Qué cuesta |
|---|---|---|---|
| **A. Una proposición sobre la proposición**: `(R hecho valor)`, donde A es el hecho. | Una proposición más, con su identificador, su autor y su lugar. | **0** (medido: 3398 antes, 0 de ellos faltan después). | Una proposición por propiedad escrita (13 en el experimento). Las propiedades que kimun ya trae (§1.1) no se escriben: se leen de los campos. Ya se puede escribir con el kimun de hoy. |
| B. Lo mismo, más un identificador propio para la forma `(R A B)` sin contexto (la opción 3a del borrador anterior). | Igual, colgada de la forma. | 0 | Una clase nueva de entidad: 12.395 identificadores de forma en este repositorio y 5 datos más por proposición en la base (`diseno-coherencia-por-contexto.md` §4). Compra juntar la misma forma dicha en dos contextos, y eso pasa en 3 de 12.395 formas. |
| C. Un conjunto de contextos dentro de la identidad. | El hecho pasa a ser otro hecho. | Todos, o 0 con una excepción para el conjunto de uno (mismo §4). | Agregar un contexto a un hecho le cambia el identificador. |
| D. Un campo `:contexts` en la proposición, fuera del identificador, como `:sources`. | Un valor más en una lista. | 0 | Lo más barato de guardar. Pero el índice no es una cosa dicha: no tiene autor ni lugar, no se puede retirar ni discutir solo, y no admite fecha. |

**Elijo A.** Las razones:

- Es la única donde «este hecho habla de esto» tiene quién y dónde, que es lo que dijiste que
  importa porque el contexto no se tiene claro al escribir.
- No cambia ningún identificador y no agrega ninguna clase de entidad: usa lo que ya existe (una
  proposición cuyo A es otra proposición, que es como hoy se une un fragmento con lo que dice).
- Se puede escribir hoy (§2.2), así que el primer corte de código no es de guardado.
- Es B sin el identificador de forma. Si un día hace falta juntar la misma forma dicha en varios
  contextos, el identificador de forma se agrega sin tocar nada de lo anterior. Hoy no tiene uso
  medido (3 formas de 12.395).

El plan anotó «la forma con identificador propio y "se dice en" al lado» (la opción B). Me aparto
en esto solo: sin el identificador de forma.

Lo que queda igual: el `:context` de hoy sigue en el identificador. Deja de ser *el* contexto del
hecho y pasa a ser uno de sus índices, el contexto de origen.

### 2.2 Medido: ya se puede escribir

Sobre una copia del ejemplo en su segunda publicación agregué un archivo de declaraciones
(`contextos.clj.plantilla`) con trece proposiciones. Resultado (`salida/escribir-r2.txt`):

| Qué se escribió | Cómo | Resultado |
|---|---|---|
| De un contexto se predica | `(skos/broader qa despliegue)` | Queda guardada. `kimun declare about qa`, que contestaba «no statement names it», contesta 1. |
| Propiedades de un hecho, con autor | `^{:by "jp"} (dcterms/subject prop:b2db2b87… documentacion)` | Queda con `:by "jp"`. `kimun declare about --proposition b2db2b87…` las lista todas bajo «8 statements name it». |
| El canal y el idioma | `(canal prop:… documento-leido)`, `(dcterms/language prop:… "es")` | Quedan guardadas. `canal` la declaré en el mismo archivo: kimun no trae una relación para eso. |
| La vigencia | `(owl/deprecated prop:… true)`, `(prov/invalidatedAtTime prop:… #xsd/dateTime "…")`, `(dcterms/isReplacedBy prop:viejo prop:nuevo)`, `(vale-mientras prop:… prop:otro)` | Quedan guardadas. Las tres primeras son relaciones que kimun ya trae; `vale-mientras` la declaré. |
| Lo que la base declara | `(precede (at "config/qa.yaml") (at "README.md"))`, `(absoluta prop:regla true)` | Quedan guardadas; las dos relaciones las declaré. |
| Propiedades de una regla | `(dcterms/subject prop:regla configuracion-desplegada)` | Queda guardada, igual que sobre cualquier hecho. |

- **Identificadores:** de las 3398 proposiciones de antes, las 3398 siguen con el mismo
  identificador. Hay 966 nuevas: 13 las del archivo, 950 del vocabulario PROV, que kimun carga
  entero la primera vez que un archivo lo pide, y 3 calculadas por kimun.
- **Nada de esto se lee al juzgar.** Con el archivo puesto, `validate-shapes`, `check` y `doctor`
  contestan lo mismo que sin él (mismo `shapes/Violation`, código 3). Leerlo es el trabajo de los
  cortes (§8).
- **La fecha escrita se pierde** (§1.2). Es el único defecto de guardado que encontré.

### 2.3 Qué queda siendo cada cosa

| Cosa | Qué es en los datos |
|---|---|
| Una propiedad de un hecho | Lo que kimun ya guarda en los campos del hecho (§1.1), más cada proposición cuyo A es ese hecho. |
| Un contexto | Un conjunto de propiedades. No hace falta crearlo: existe en cuanto algunos hechos las comparten. Cuando hay que decir algo de él («QA es una subparte de despliegue») se usa su nombre como término, y eso que se dice es otra proposición, con su propio contexto. |
| La taxonomía | Proposiciones `skos:broader` entre esos términos. Es la relación que kimun ya trae y que SKOS usa para «más general que». |
| Una regla | Un hecho. De la proposición que la dice se predica como de cualquier otra: de qué habla, hasta cuándo vale, si es absoluta. |
| La ontología de la base | No es un archivo aparte: son las proposiciones con que la base dice qué es subparte de qué, qué pesa más y qué regla es absoluta. |

Cuatro relaciones no tienen equivalente en los vocabularios que kimun trae y habría que darlas:
el canal, «vale mientras», «pesa más que» y «es absoluta». En el experimento las declaré en el
archivo del ejemplo; en qué vocabulario de kimun viven y cómo se llaman es de implementación.

## 3. La vigencia como índice

Las cuatro frases que usaste, como propiedades escritas sobre el hecho o la regla:

| Lo que dijiste | Propiedad | Cuándo deja de estar vigente el hecho |
|---|---|---|
| «Esta regla está deprecada» | `(owl/deprecated hecho true)` | Desde que se dice. |
| «Es válida hasta tal fecha» | `(prov/invalidatedAtTime hecho fecha)` | Cuando la fecha de la consulta llega a esa fecha. |
| «Fue sobreescrita por esta regla nueva» | `(dcterms/isReplacedBy viejo nuevo)` | Mientras el nuevo esté vigente. Si el nuevo cae, el viejo vuelve. |
| «Fue válida cuando usábamos tal librería» | `(vale-mientras hecho otro-hecho)` | Cuando el otro hecho deja de decirse o de estar vigente. |

Dos consecuencias:

- **La vigencia se contesta para una fecha.** «¿Choca?» es «¿choca hoy?» o «¿chocaba el 1 de
  mayo?». El prototipo recibe la fecha como parámetro (§4.3, casos 1e, 1f y 3d).
- **Un hecho no vigente no se borra ni se niega.** Sigue dicho, con su fuente y su historia; deja
  de contar al juzgar. Kimun ya separa «dejó de decirse» de cualquier otra cosa en
  `publications diff`; esto agrega «se sigue diciendo, pero ya no rige».

## 4. La metodología para resolver un choque

No hay un reglamento universal ni un catálogo de choques. Hay un procedimiento corto, igual para
toda base, y unas pocas declaraciones que cada base escribe en su ontología.

### 4.1 Lo que una base declara

| Declaración | Forma | Qué significa |
|---|---|---|
| Subparte | `(skos/broader fino general)` | Lo dicho en lo general vale en lo fino. |
| Qué pesa más | `(precede X Y)` | Entre dos hechos en choque, el que tiene la propiedad X se sostiene sobre el que tiene Y. X e Y son valores de cualquier índice: una fuente, un canal, un autor, un tema. |
| Regla absoluta | `(absoluta regla true)` | Ninguna subparte puede decir otra regla: lo que la contradice ahí es una violación. Con `false`, la regla admite que una subparte diga otra. |
| Vigencia | las cuatro de §3 | Hasta cuándo cuenta un hecho o una regla. |

Todas son proposiciones: tienen autor y lugar, se dicen en un contexto y se pueden retirar. Dos
bases distintas pueden declarar lo contrario.

### 4.2 Los pasos

Entrada: una regla y una fecha (por defecto, hoy).

1. **¿La regla está vigente en esa fecha?** Si no, no hay nada que juzgar, y se dice por qué.
2. **Qué hechos caen bajo la regla.** Los que valen en el contexto donde la regla se dice (los
   dichos ahí o en uno más general) y que además tienen las propiedades escritas de la regla: si
   la regla habla de lo desplegado, no cuenta un hecho que habla de lo documentado.
3. **Se sacan de la cuenta los hechos no vigentes** en esa fecha, anotando cuáles y por qué.
4. **En el contexto de la regla y en cada subparte, ¿lo que queda es incompatible?** Si no, no
   hay choque.
5. **Si el choque está en una subparte**, se mira lo que la base declaró de la regla:
   - absoluta: **violación**. No hay excepción posible, aunque la subparte tenga otra regla;
   - admite excepciones y la subparte dice otra regla: rige la de la subparte, y se vuelve a
     contar con ella;
   - la subparte dice otra regla y la base no declaró nada: **pendiente**, y se dice qué falta
     declarar.
6. **Si la base declaró qué pesa más** entre propiedades que distinguen a los hechos, y con eso
   uno solo se sostiene sobre todos los demás: **resuelto por precedencia**, citando la
   declaración.
7. **En cualquier otro caso: pendiente.** Se entrega el choque como dato (§5), con sus salidas.

Lo que la metodología nunca hace: elegir sin una declaración que lo respalde, borrar un hecho, o
decir cuál de los dos es el correcto. «Se sostiene» quiere decir «es el que cuenta en este
contexto según lo que esta base declaró».

### 4.3 Los tres ejemplos, corridos

`metodologia.clj` escribe los pasos como funciones puras y corre dieciséis casos; la salida, con el
choque completo de cada uno, está en `salida/metodologia.txt`. Los hechos del primer ejemplo son
proposiciones reales de kimun (`salida/hechos-r2.edn`, las 27 del proyecto); los del segundo y el
tercero están escritos en el script con la misma forma, porque el ejemplo no los tiene.

**Ejemplo 1. La API de pagos, segunda publicación.** En QA, el README dice OAuth (`b2db2b87`) y
la configuración dice SAML (`9010cb56`); la regla `qa/ModoUnico` admite un modo.

| Caso | Qué declaró la base | Resultado |
|---|---|---|
| 1a | Nada. | **Pendiente** en `qa`. Los dos hechos difieren en la fuente (`README.md`, `config/qa.yaml`), el lector y el lenguaje de la fuente (`md`, `yaml`). Salidas: revisar contextos, corregir, deprecar, declarar precedencia. |
| 1b | QA y Producción son subpartes de despliegue. | Igual. El OAuth de Producción no entra: Producción no es QA ni lo contiene. |
| 1g | *Revisar contextos:* lo del README habla de la documentación, lo de la configuración habla de lo desplegado, y la regla habla de lo desplegado. | **No hay choque.** Lo del README queda anotado como fuera del contexto de la regla, con la propiedad que no tiene. Ningún identificador cambió. |
| 1h | Los mismos índices sobre los dos hechos, sin decir de qué habla la regla. | Pendiente, y el choque ahora muestra que difieren también en el tema. |
| 1c | *Declarar precedencia:* `config/qa.yaml` pesa más que `README.md`. | **Resuelto por precedencia**: se sostiene SAML, según la declaración `96464cdb`. |
| 1d | *Deprecar:* lo del README fue sobreescrito por lo de la configuración. | **No hay choque.** OAuth queda anotado como no vigente, sobreescrito por `9010cb56`. |
| 1e, 1f | Lo del README vale hasta el 2 de diciembre de 2026. | Preguntado como estaba el 1 de diciembre: pendiente. Preguntado hoy: no hay choque. |

La cuarta salida, **corregir**, es lo que pasa en la tercera publicación del ejemplo: alguien
cambia el README y OAuth en QA deja de decirse. Kimun ya guarda esa historia
(`diseno-coherencia-por-contexto.md` §2.5).

**Ejemplo 2. «No dejamos cosas hardcodeadas».** La regla se dice en `codigo`. Hay un valor
hardcodeado en `codigo.fixtures` (los datos de prueba), donde otra regla lo permite, y otro en
`codigo.pagos`, donde no hay otra regla.

| Caso | Qué declaró la base | `codigo.fixtures` | `codigo.pagos` |
|---|---|---|---|
| 2a | La regla es absoluta. | **Violación**, aunque ahí haya otra regla. Salidas: corregir, revisar contextos, deprecar la regla. | **Violación.** |
| 2b | La regla admite excepciones. | No hay choque: rige la regla de la subparte. | Pendiente: no hay otra regla ahí. |
| 2c | Nada. | **Pendiente**: «falta declarar si `codigo/SinHardcode` es absoluta o admite excepciones». | Pendiente. |

Es la sutileza que pediste: el mismo dato es una violación o una excepción según lo que la base
dijo de la regla, y si no dijo nada, kimun no lo decide.

**Ejemplo 3. Una regla deprecada por fecha.** «Las fechas se formatean con moment» se dice en
`frontend` el 10 de marzo de 2025. El 1 de julio de 2026 un componente usa `date-fns`.

| Caso | Vigencia escrita | Preguntado | Resultado |
|---|---|---|---|
| 3a | Ninguna. | hoy | Pendiente: el componente choca con una regla vieja. |
| 3b | La regla vale mientras se diga «frontend usa moment», y eso vale hasta el 1 de junio de 2026. | hoy | La regla no rige: «ya no se dice» aquello de lo que dependía. |
| 3c | La regla vale hasta el 1 de junio de 2026. | hoy | La regla no rige. |
| 3d | La misma. | como estaba el 1 de mayo de 2026 | La regla regía y no hay choque: el componente todavía no se había dicho. |
| 3e | La regla está deprecada, sin fecha. | hoy | La regla no rige. |

### 4.4 Cuando la ontología no dice nada, y cómo se prueba

- **Sin declaración, el choque queda pendiente** (casos 1a, 2c y 3a). Es lo que se sigue de «de
  base todo hecho vale lo mismo»: sin algo dicho por la base, kimun no tiene con qué preferir.
  Pendiente no es un error del proyecto ni bloquea lo demás (`14-juego-del-lenguaje.md` §6).
- **La prueba es el script.** Cada caso declara lo esperado y el script sale con 1 si alguno no
  da. Para criticar un paso basta agregar un caso que dé un resultado que no debería; para
  reimplementar la metodología, la implementación nueva tiene que pasar los mismos casos. Los
  casos son el contrato, no las líneas del script.
- **Lo que el prototipo no es.** No corre SHACL: sus reglas son solo de la forma «de un mismo A,
  a lo más N hechos con esta relación», y la cuenta la hace él. Compara las propiedades escritas
  por igualdad, sin subpartes. Nada del producto lo llama.

## 5. Qué es un choque, como dato

Es lo que entrega el paso 7, y también los pasos 5 y 6 cuando resuelven. El del caso 1a, tal
como sale (abreviado):

```
{:contexto "qa", :sujeto "api-de-pagos",
 :regla "qa/ModoUnico", :regla-dicha-en "qa", :regla-habla-de [],
 :incompatibilidad "a lo más 1 de despliegue/modo-de-autenticacion; vigentes 2",
 :hechos [{:id "b2db2b87", :dice (despliegue/modo-de-autenticacion "api-de-pagos" "OAuth"),
           :indices-libres [[:declarado-en "kimun/qa.clj"] [:dicho-en "qa"] [:fuente "README.md"]
                            [:lector "reading kimun/qa.clj:10"] [:lenguaje-de-la-fuente "md"] [:origen :observed]],
           :indices-escritos []}
          {:id "9010cb56", :dice (despliegue/modo-de-autenticacion "api-de-pagos" "SAML"),
           :indices-libres [… [:fuente "config/qa.yaml"] [:lector "reading kimun/qa.clj:20"] [:lenguaje-de-la-fuente "yaml"] …],
           :indices-escritos []}],
 :difieren-en [:fuente :lector :lenguaje-de-la-fuente],
 :estado :pendiente,
 :salidas [:revisar-contextos :corregir :deprecar :declarar-precedencia]}
```

| Parte | Qué es | De dónde sale |
|---|---|---|
| Los hechos | Cada cosa dicha que choca, con su identificador. | Las proposiciones. |
| Los contextos de cada uno | Todas sus propiedades: las que kimun trae y las escritas. | §1.1 y §2. |
| Las fuentes, quién y cuándo | Están entre las propiedades: la fuente, el lector o el autor, y la publicación desde la que se dice. | §1.1. El prototipo no lee todavía la publicación (§9). |
| La regla o la incompatibilidad | Qué regla los hace incompatibles, dónde se dice, de qué habla y qué límite se pasó. | La regla, que es otro hecho. |
| En qué difieren | Los índices en que los hechos no coinciden. Es el material para revisar contextos. | Se calcula. |
| El estado | Pendiente, resuelto por precedencia, violación; y cuando resolvió una declaración, cuál. | Los pasos 5 a 7. |
| Las salidas | Qué se puede escribir para que deje de estar pendiente. | La tabla que sigue. |

**Las salidas son cosas que se escriben**, y por eso tienen autor, lugar e historia sin agregar
nada:

| Salida | Qué se escribe | Caso |
|---|---|---|
| Revisar contextos | Propiedades sobre los hechos y sobre la regla: de qué habla cada uno. | 1g |
| Corregir | Se cambia la fuente; el hecho viejo deja de decirse y queda en la historia. | tercera publicación |
| Deprecar | Una propiedad de vigencia sobre el hecho o sobre la regla. | 1d, 1f, 3b, 3c, 3e |
| Declarar precedencia | `(precede X Y)` en la ontología de la base. | 1c |
| Declarar qué clase de regla es, o la regla de la subparte | `(absoluta regla true/false)`, u otra regla dicha en la subparte. | 2a, 2b |

Esto cambia una cosa del borrador anterior, que dejaba «la resolución como acto registrado» para
la capa del sentido y la verdad: aquí toda resolución es una proposición común, que kimun ya
guarda con su historia por publicación. Lo que sigue esperando a esa capa es cómo se nombra el
valor de cada hecho y qué es una falta de sentido y no un choque.

**Dónde vive el choque.** No se guarda: se recalcula de lo dicho, igual que hoy el valor que
kimun calcula con las reglas. «¿Desde cuándo choca?» se contesta recalculando sobre una
publicación anterior o sobre otra fecha.

## 6. `doctor`, replanteado

> **El corte 1 está hecho** (tarea
> `task-kimun-doctor-diagnostica-la-instalacion-y-kimun-check-sin-nombre-revisa-la-base-de-conocimiento`,
> 2026-12-28): `kimun doctor` es la instalación y `kimun check` sin nombre la base de conocimiento,
> en `components/doctor/src/kimun/doctor/` (`installation.cljc`, `base.cljc`, `command.cljc`); la
> forma de cada respuesta está en `docs/v2/06-superficies-y-cli.md`. §6.1 describe lo que había
> antes (commit `d1c8ced0`). De §6.2 no se hizo lo que espera una decisión: la tercera parte se llama
> «reglas», sus hallazgos conservan severidad y código, y no hay código 4 para un choque pendiente.

### 6.1 Qué comprueba hoy

`kimun doctor` corre una función sobre el proyecto abierto
(`components/doctor/src/kimun/doctor/doctor.cljc:500-579`) que junta once comprobaciones, las
clasifica en `expected`, `repairable` o `error` y sale con código 3 si hay algún `error`
(`components/command/src/kimun/command/commands/doctor.cljc:29-36`).

| Comprobación | Línea | Qué mira | Es de |
|---|---|---|---|
| declaraciones y lectores (dentro de `diagnose`) | 531-543 | Archivos de declaraciones que no se pueden leer y lectores que fallan. | la base: estructura |
| `check-anchors` | 75-144 | Si cada parte anclada de una fuente sigue estando donde se dijo, se movió o se perdió. | la base: respaldo |
| `check-shapes` | 195-223 | Las reglas (formas SHACL) contra los hechos de todos los contextos juntos. | la base: choques. Su rama `shapes/engine-error` (219-223) es de la instalación. |
| `check-packages` | 225-237 | Si los paquetes que el proyecto declara se resuelven. | la base: estructura |
| `check-include` | 263-310 | Si `kimun.include.edn` coincide con lo que git versiona. | la base: estructura (qué archivos forman la base) |
| `check-ignored` | 239-261 | Declaraciones que git ignora y por eso nadie lee. | la base: estructura |
| `check-old-store` | 476-485 | Si quedó en el proyecto el directorio del motor anterior. | la instalación |
| `check-database` | 487-498 | Si lo que kimun derivó no se pudo escribir en su base local. | la instalación |
| `check-models` | 312-360 | Documentos que no calzan con su modelo, tipos inválidos o sin declarar, máquinas de estados mal formadas. | la base: estructura; los tipos inválidos son choques |
| `check-links` | 375-403 | Enlaces `[[…]]` de Markdown que no llevan a nada. | la base: respaldo |
| `check-generated` | 405-435 | Documentos generados que faltan o no están al día. | la base: estructura |

Medido (`salida/doctor-r3.txt`):

- **Doctor no diagnostica la instalación.** No tiene ninguna comprobación del pod que lee código,
  del Python del motor de reglas, de la versión ni del servicio residente. Esos datos están
  repartidos en otros comandos (`kimun pod path`, `kimun resident status`, `kimun --version`).
- **En un directorio vacío, sin proyecto, contesta `verdict: ok` y código 0.** No dice que ahí
  no hay proyecto.
- **Un defecto de la instalación sale disfrazado de defecto de la base.** Con el Python del
  motor de reglas apuntando a nada, el ejemplo da `shapes/engine-error`, categoría `shapes`,
  severidad `error`, código 3: el mismo código y la misma categoría que una regla rota. Con el
  pod apuntando a nada no dijo nada.
- **Un choque sale como error del proyecto.** En la segunda y en la tercera publicación del
  ejemplo da `shapes/Violation` y código 3 (`diseno-coherencia-por-contexto.md` §2.2).

### 6.2 La propuesta: dos comandos

**`kimun doctor` diagnostica la instalación.** Se puede correr en cualquier directorio.

| Comprueba | Hoy |
|---|---|
| La versión de kimun y de lo que lo corre. | `kimun --version` |
| El pod que lee código: cuál se encontró y dónde. | `kimun pod path` |
| El Python del motor de reglas: si está y tiene sus paquetes. | solo aparece cuando falla, como `shapes/engine-error` |
| La base local: si se puede escribir, y si quedó el directorio del motor anterior. | `check-database`, `check-old-store` |
| El servicio residente: si corre y dónde. | `kimun resident status` |
| Si aquí hay un proyecto: si hay declaraciones y si está dentro de un repositorio git. | no se comprueba |

Salida: una línea por componente con «está / falta / no se pudo comprobar» y el comando que lo
arregla. Códigos, de la tabla que kimun ya tiene: 0 si todo está; 7 («capability») si falta un
componente; 5 («store») si la base local no se puede escribir. Nunca 3: la instalación no
rechaza nada de lo que el proyecto dice.

**`kimun check`, sin nombre, diagnostica la base de conocimiento.** Hoy `kimun check NOMBRE
--context C` juzga un término; sin nombre juzgaría la base entera, en tres partes:

| Parte | Comprobaciones de hoy | Qué contesta |
|---|---|---|
| **Estructura**: ¿se puede leer la base? | declaraciones y lectores, paquetes, `include`, declaraciones ignoradas, modelos, generados | Lo que no se pudo leer, con archivo y línea. |
| **Respaldo**: ¿lo dicho sigue teniendo su fuente? | anclajes, enlaces | Cada parte que se movió o se perdió y qué hechos deja sin respaldo. |
| **Choques**: ¿lo dicho es coherente? | reglas y tipos | Por contexto, cada choque como dato (§5) con su estado: pendiente, resuelto por una declaración, o violación de una regla absoluta. |

Códigos: 0 si no hay nada que atender; 3 («rejected») si la base no se puede leer o hay una
violación de una regla absoluta; 4 («conflict») si lo único que hay son choques pendientes. Un
choque pendiente no es un error del proyecto, y quien use kimun en una integración continua
puede distinguirlo por el código (pregunta 5). Si falta un componente de la instalación, `check`
no lo informa como defecto de la base: dice que esa parte no se pudo comprobar y remite a
`kimun doctor`, con código 7.

Las tres severidades de hoy (`expected`, `repairable`, `error`) siguen sirviendo para estructura
y respaldo. Para los choques las reemplaza el estado.

## 7. Preguntas para JP

No pregunto lo que ya contestaste ni lo que es de implementación (cómo se guarda, cómo se llaman
las relaciones, en qué componente va cada cosa).

**1. Si la ontología de la base no dice nada, ¿el choque queda pendiente?**
Afecta el paso 5 y el 7: qué pasa con toda base que todavía no declaró nada, que hoy son todas.
Lo que se sabe: dijiste que de base todo hecho vale lo mismo, y también que la taxonomía funciona
como «vale en tales partes excepto en esta subparte donde hay otra regla». La segunda frase se
puede leer como que, sin declarar nada, la regla de la subparte gana.
Recomiendo que quede pendiente y que el choque diga qué falta declarar (caso 2c). La otra lectura
es que lo fino gane por defecto y `absoluta` sea lo único que haya que declarar: es menos
trabajo para la base, pero entonces kimun elige sin que nadie lo haya dicho.

**2. ¿Una regla cuenta solo los hechos que comparten aquello de lo que la regla habla?**
Afecta el paso 2 y es lo que hace que «revisar contextos» resuelva algo (caso 1g frente a 1h).
Lo que se sabe: dijiste que un registro de decisión vale cuando se habla de la interfaz y no del
servidor. Lo que deduzco: que eso se decide por las propiedades *escritas* sobre la regla (de qué
habla), y no por las que trae por cómo fue dicha (su archivo, su lector); la regla de QA está
escrita en un archivo Clojure y eso no la limita a hechos escritos en Clojure.
Recomiendo que sí, con esa distinción. Si una base quiere una regla que valga «para todo lo que
viene de tal canal», lo escribe sobre la regla como cualquier otra propiedad.

**3. ¿Entre qué se declara lo que pesa más?**
Afecta el paso 6. Dijiste «cada ontología declara las jerarquías que permiten resolver los
choques». En el prototipo la precedencia se declara entre valores de cualquier índice (esta
fuente sobre aquella, este canal sobre aquel, una decisión humana sobre la propuesta de un
modelo) y vale en toda la base.
Recomiendo dejarlo así de abierto, y que la declaración, como toda cosa dicha, pueda decirse en
un contexto y valer solo ahí («en QA la configuración pesa más que el README; en la
documentación pública, al revés»). Lo segundo no lo implementé (§9). Si pensabas en algo más
acotado, por ejemplo solo una jerarquía de tipos de origen, el paso 6 se simplifica.

**4. ¿Qué fecha es «cuándo se dijo»?**
Afecta toda consulta de vigencia. Hay tres fechas posibles: la que escribe quien declara (hoy se
pierde, §1.2), la del commit de la fuente, y la de la publicación en que kimun lo tomó (la única
que hoy se guarda).
Recomiendo: la escrita cuando la hay, y si no la de la primera publicación que lo dijo; y que la
vigencia («vale hasta») siempre sea una fecha escrita, nunca deducida.

**5. Un choque pendiente, ¿hace fallar la comprobación de la base?**
Afecta a quien use kimun en una integración continua. Lo preguntó el borrador anterior y
contestaste otra cosa más importante (que doctor está mal planteado); esto quedó sin contestar.
Recomiendo lo de §6.2: sale con un código propio, distinto del de una base que no se puede leer
y del de una violación de regla absoluta, y quien lo llama decide si eso le corta el paso.

## 8. Orden de cortes

Cada corte dice qué podría hacer al terminar un usuario nuevo de kimun que hoy no puede. Cada
corte de código cierra con su prueba del agente nuevo (fase Z del plan).

| # | Corte | Al terminar, un usuario nuevo puede | Espera |
|---|---|---|---|
| 1 | **`doctor` es de la instalación.** Comprueba pod, Python, base local, residente y si hay proyecto. El error del motor de reglas deja de salir como defecto de la base. | Saber con un comando, en cualquier directorio, si su kimun está completo y si está parado en un proyecto. Hoy un directorio vacío contesta «ok» y un Python que falta sale como una regla rota. | Nada. |
| 2 | **Indexar al escribir.** Kimun trae las relaciones que faltan (canal, vale mientras, pesa más, absoluta), guarda la fecha escrita, y `declare about --proposition` contesta todas las propiedades de un hecho: las que trae y las escritas. | Decir de un hecho de qué habla, por qué canal llegó, quién y cuándo lo dijo y hasta cuándo vale, sin inventar relaciones, y preguntarle a kimun «en qué contextos está este hecho». Hoy se puede escribir (§2.2), pero la fecha se pierde y nada lo junta. | Pregunta 4 para la fecha. |
| 3 | **La vigencia cuenta.** Lo no vigente en la fecha de la consulta se marca así en `q`, `declare about` y `check`, con el porqué; las consultas aceptan una fecha. | Deprecar una regla o ponerle fecha de término y dejar de recibirla como rota; preguntar cómo estaba algo en una fecha. Hoy una regla vieja sigue juzgando para siempre. | Corte 2. |
| 4 | **`check` juzga por contexto y entrega choques.** Una corrida por contexto donde se dice alguna regla (el corte 3 del borrador anterior), con lo general valiendo en lo fino según `skos:broader`, y cada resultado como el dato de §5. `check` sin nombre recorre la base en sus tres partes. | En el ejemplo: recibir en la tercera publicación «QA es coherente» (hoy: regla rota, por lo que dice Producción) y en la segunda un choque con los dos hechos, sus fuentes y en qué difieren (hoy: un término y una regla, sin hechos). Es la pregunta 13 de `docs/v2/tests/agente-nuevo/preguntas.md`. | Cortes 2 y 3; preguntas 2 y 5. |
| 5 | **Las declaraciones de la base resuelven.** Los pasos 5 y 6: regla absoluta o con excepciones, la regla de la subparte, qué pesa más. Los casos de `metodologia.clj` pasan a ser tests del producto. | Resolver un choque escribiendo una línea en su ontología y que kimun diga por cuál declaración se resolvió; tener una regla que ninguna subparte puede saltarse. Hoy no hay con qué. | Corte 4; preguntas 1 y 3. |
| 6 | **La prueba del agente nuevo.** El agente recibe el ejemplo en su segunda publicación y tiene que dejarlo sin choques pendientes por cada una de las salidas. | — | Corte 5. |

Fuera de estos cortes, como en el borrador anterior: reglas que comparan dos contextos (QA y
Producción con el mismo modo), que piden una correspondencia declarada entre los dos; y todo lo
de la capa del sentido y la verdad (cómo se nombra el valor de un hecho, qué es falta de sentido).

Los cortes 1 y 2 no dependen de ninguna respuesta salvo la fecha. Ningún corte fija una lectura
de «verdadero»: todos calculan, sobre lo dicho, qué está vigente y qué choca.

## 9. Lo que no medí

- **Nada de la metodología corre en kimun.** Es un script aparte. El paso 4 lo hace una cuenta
  propia, no SHACL, y solo para reglas de la forma «a lo más N». Que SHACL corrido por contexto
  entregue los hechos que chocan lo midió el borrador anterior (su §3.1) con otro script.
- **Los ejemplos 2 y 3 no son proposiciones de kimun.** Están escritos en el script con la misma
  forma. No comprobé que un lector real emita «este archivo hardcodea tal valor».
- **Subpartes entre valores de propiedades escritas.** El prototipo compara por igualdad: si la
  regla habla de «la interfaz» y el hecho de «la interfaz de pagos», hoy no coinciden.
- **La publicación como «cuándo».** Los hechos reales del ejemplo 1 no llevan fecha en el
  prototipo; la vigencia de los casos 1e y 1f sale de una fecha escrita. Los del ejemplo 3 llevan
  la fecha puesta a mano.
- **Precedencias que se contradicen, o en ciclo**, y precedencia dicha en un contexto y válida
  solo ahí (pregunta 3). El prototipo resuelve solo cuando un hecho se sostiene sobre todos los
  demás y ninguno sobre él.
- **Cuántas propiedades escritas necesita una base real.** Medí que escribirlas no cambia
  identificadores y cuesta una proposición cada una; no cuántas harían falta en este repositorio
  ni cuánto tarda listarlas con 12.000 hechos.
- **El costo en la base Datomic** de las proposiciones nuevas: son proposiciones comunes, y su
  costo por proposición lo midió `diseno-grafo-publicado-crab.md`; no lo repetí.
- **El identificador de forma** (opción B): no lo implementé ni medí más que su conteo.
- **Lo propuesto por un modelo** (`:how :proposed`): no hay ninguno en el ejemplo ni en este
  repositorio, así que no probé un choque entre una propuesta y un hecho leído.
- **`doctor` sobre este repositorio.** No lo repetí; la medida que hay es la del borrador
  `diseno-reglas-por-contexto.md`
  (`runs/research/2026-12-28-crab-datomic/reglas-por-contexto/salida/doctor-kimun.txt`, commit
  `3c9043b1`).
- **Por qué el pod ausente no dio ningún hallazgo.** El ejemplo solo lee Markdown y YAML; no
  comprobé un proyecto que lea código.
- **Quién llama hoy a `kimun doctor` y depende de su código 3.** Busqué en `bb.edn`, `scripts/` y
  `.github/` y no aparece; no busqué fuera del repositorio.
- **Los tests del producto.** No cambié código, así que no los corrí. Corrí `bb lint`.
- **El lenguaje de la fuente** lo deduzco de la extensión del archivo. No medí fuentes sin
  extensión ni un mismo archivo con dos lenguajes.

## 10. Cómo reproducir

Todo en `runs/research/2026-12-28-crab-datomic/contexto-como-propiedades/` (2026-12-28, commit
`b2197815`, pySHACL 0.40.2), con el candado y el tope de memoria de `docs/operacion-agentes.md`:

```bash
export KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter
export KIMUN_SEMANTIC_PYTHON=<checkout principal>/adapters/semantic/.venv/bin/python
R=runs/research/2026-12-28-crab-datomic/contexto-como-propiedades
P="timeout 900 flock /tmp/kimun-bb.lock $HOME/bin/memcap 3"
KIMUN_PREFIJO="$P" KIMUN_UNA_JVM=1 docs/v2/tests/agente-nuevo/armar.sh --hasta 2 DIR2   # segunda publicación
KIMUN_PREFIJO="$P" KIMUN_UNA_JVM=1 docs/v2/tests/agente-nuevo/armar.sh DIR3             # tercera
$R/indices.sh DIR2/proyecto                    # §1, el ejemplo (antes de escribir.sh)
$R/indices.sh .                                # §1, este repositorio
HECHOS=$R/salida/hechos-r2.edn $R/escribir.sh DIR2    # §2.2; deja los hechos para la metodología
$P bb $R/metodologia.clj $R/salida/hechos-r2.edn      # §4 y §5; sale con 1 si un caso falla
$R/doctor.sh DIR3 VACIO                        # §6; VACIO: un directorio vacío fuera de todo repositorio
```

| Archivo | Qué es |
|---|---|
| `indices.clj`, `indices.sh`, `salida/indices-r2.txt`, `salida/indices-kimun.txt` | los campos de cada proposición y qué índice de contexto da cada uno |
| `contextos.clj.plantilla`, `escribir.sh`, `salida/escribir-r2.txt` | la forma de datos escrita con el kimun de hoy, y los identificadores antes y después |
| `salida/hechos-r2.edn` | las proposiciones del proyecto de ejemplo después de escribir, entrada de la metodología |
| `metodologia.clj`, `salida/metodologia.txt` | los pasos de §4.2 como funciones puras, los dieciséis casos y el choque de cada uno |
| `doctor.sh`, `salida/doctor-r3.txt` | lo que `doctor` contesta en el ejemplo, en un directorio vacío y con la instalación rota |
