---
estado: borrador
posee: rediseño de cómo kimun juzga la coherencia (nodo D9 del plan del grafo contextual, replanteado), un solo grafo donde lo que choca se resuelve por contexto
fuentes: [desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md, docs/v2/00-nucleo.md, docs/v2/14-juego-del-lenguaje.md, docs/v2/tests/agente-nuevo/, runs/research/2026-12-28-crab-datomic/coherencia-por-contexto/]
al: 2026-12-28
---

# Un solo grafo coherente: lo que choca se resuelve por contexto

> Borrador de diseño (`task-redisenar-como-kimun-juzga-la-coherencia-un-solo-grafo-el-choque-se-resuelve-por-contexto`).
> No es autoridad y no cambia código. Reemplaza la recomendación de
> `docs/v2/drafts/diseno-reglas-por-contexto.md`, que partió de un planteo que JP corrigió
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`, «Corrección de JP sobre el
> contexto»). Las medidas de ese borrador siguen sirviendo y aquí se citan.
> **Medido** quiere decir que hay un comando y una salida guardada en
> `runs/research/2026-12-28-crab-datomic/coherencia-por-contexto/` (§10), sobre el commit
> `78525e48`. Lo demás es lectura del código, con archivo y línea, y se dice.
> Este borrador no dice qué significa que algo sea verdadero. Esa decisión (J1 del plan: si
> «verdadero» es «tiene respaldo» o es un valor aparte) sigue abierta y JP no la quiere cerrar.
> Aquí se habla de cosas **dichas**, **respaldadas** por una fuente, **coherentes** o **en conflicto**.
>
> **Nota del 2026-12-28.** JP leyó §0 y las cinco preguntas y precisó el modelo
> (`desk/drawer/plans/grafo-contextual-crab-sobre-datomic/README.md`, «Segunda precisión de JP
> sobre el contexto»): un contexto no es un nombre en una taxonomía de un solo eje, son propiedades
> compartidas por una serie de hechos, y «lo general vale en lo fino» no es una regla fija de kimun.
> `docs/v2/drafts/diseno-contexto-como-propiedades.md` reemplaza de este borrador el modelo (§0),
> el hecho en varios contextos (§4), el conflicto (§5), las preguntas (§7, ya contestadas) y el
> orden de cortes (§8). Siguen valiendo, y aquel las cita, las medidas de lo que kimun hace hoy al
> juzgar (§2 y §3) y la tabla de comandos (§6, columna «Hoy»).

## 0. El modelo, en mis palabras

Kimun guarda cosas dichas. Cada una tiene la forma «A está en la relación R con B» y se dice
siempre dentro de algún discurso: hablando de QA, hablando de Producción, hablando de la interfaz.
A ese discurso los documentos lo llaman **contexto**.

1. **Hay un solo grafo y tiene que ser coherente.** No hay un grafo por ambiente ni por equipo. Es
   uno, y en él no pueden quedar dos cosas que se contradigan.
2. **Coherente no quiere decir cerrado.** Cuando llega algo que choca con lo que ya está, kimun no
   lo rechaza y tampoco lo deja pasar callado: marca el choque y pide que alguien lo resuelva.
3. **El contexto es la manera de resolverlo.** Lo más probable, cuando dos cosas chocan, es que
   cada una hable de un lugar distinto. «La API se autentica con OAuth» y «la API se autentica con
   SAML» chocan si las dos hablan de QA; no chocan si una habla de QA y la otra de Producción. Por
   eso nada se afirma a secas: se afirma en un discurso. La otra salida es que una de las dos
   estuviera mal: se corrige o se retira, y queda la historia de que se dijo.
4. **El contexto no es una reja.** No existe para esconder hechos ni para repartir permisos. Es
   una clasificación de discursos, una taxonomía: hay discursos más generales y más finos
   («despliegue», «despliegue en QA»), y lo que ordena es de qué se está hablando.
5. **Un hecho puede responder a varios contextos a la vez.** Una vista de la interfaz habla al
   mismo tiempo de cierta API, de cierta regla de negocio, de cierta decisión de método y de cierta
   forma de despliegue. No vive en un solo cajón.
6. **El contexto es una cosa más del grafo.** De un contexto se dicen cosas, igual que de cualquier
   término (que es parte de otro, que valió hasta tal fecha), y eso que se dice de él también se
   dice en algún discurso.
7. **Una regla también es algo que se dice en un discurso.** «En QA un servicio se autentica con
   un solo modo» se dice hablando de QA. Su papel es volver incompatibles dos cosas dichas en ese
   discurso. No es un programa aparte que recorre hechos. *(Este punto lo deduzco yo. JP lo dijo de
   un registro de decisión de arquitectura, que vale al hablar de la interfaz y no del servidor, y
   de una regla que queda deprecada con el tiempo; de una regla escrita como forma SHACL no está
   escrito. Es la pregunta 1.)*

**El ejemplo.** Una API de pagos con dos ambientes. La regla de modo único se dice en QA.

| Publicación | Se dice en QA | Se dice en Producción | Bajo el modelo |
|---|---|---|---|
| Primera | OAuth (el README y la configuración) | OAuth | Coherente. Que OAuth se diga en los dos ambientes no junta nada: son dos cosas dichas, cada una en su discurso. |
| Segunda | OAuth (el README) y SAML (la configuración) | OAuth | Hay un choque **dentro de QA**: dos modos, y una regla dicha en QA que admite uno. No es un error que haya que rechazar. Es una pregunta abierta: ¿cuál de las dos se sostiene en QA, o hablan de cosas distintas? Mientras nadie conteste, kimun sabe quién dijo cada cosa y, si le preguntan el modo de QA, contesta «hay dos candidatas» sin elegir. Producción no participa. |
| Tercera | SAML (el README y la configuración) | OAuth | Coherente. Alguien resolvió el choque corrigiendo el README. «OAuth en QA» dejó de decirse y queda en la historia. Que Producción diga OAuth no choca con nada: es otro discurso. |

Hoy kimun hace otra cosa en la tercera publicación: junta lo que se dice en QA con lo que se dice
en Producción, cuenta dos modos y da por rota la regla de QA (§2).

Si algo de esta sección está mal, lo que sigue no sirve: conviene corregirla primero.

## 1. Qué está decidido, y qué no está escrito

Lo que sigue ya lo fijan los documentos del núcleo. Este borrador lo usa y no lo vuelve a abrir.

| Lo decidido | Dónde |
|---|---|
| Toda proposición pertenece a un contexto; no hay hechos universales. | `docs/v2/00-nucleo.md` 1.2; `docs/v2/14-juego-del-lenguaje.md` §1, P2 |
| Relaciones, términos y contextos ocupan lugares en jerarquías. Cruzar de un contexto a otro exige una correspondencia justificada. | `00-nucleo.md` 1.3; `14` §3, «Ruteo entre contextos» |
| La misma forma dicha en dos fuentes conserva sus contextos y su procedencia. Relacionarlas es explícito. | `00-nucleo.md` 1.4 |
| Una contradicción dentro de un contexto se señala y exige desambiguación o corrección explícita. Nunca se resuelve en silencio. | `00-nucleo.md` 4.4; `14` §1, P4 |
| La contradicción se evalúa dentro de un contexto. Al proyectar o unir contextos aparece el conflicto entre fuentes, y se pide desambiguación. | `14` §3, «Consecuencia de P4» |
| El conflicto tiene forma (`{:context :facts [...] :kind :contradiction\|:ambiguous :candidates [...]}`), lo produce el evaluador, vive fuera de lo afirmado hasta que un actor lo resuelve, y se resuelve de tres maneras: separar en contextos, retractar con historia, o marcar una fuente como equivocada en ese contexto. Sin resolver, no bloquea el resto: las consultas que lo tocan devuelven «ambiguo» con candidatos. | `14` §6; decisión 25 de `14` §12 |
| Un contexto es un nodo del grafo, además de un índice. Los contextos más finos o más gruesos que un documento se declaran. | `14` §3 |
| El contexto es una de las clasificaciones transversales de primera clase, y la pertenencia a una la afirma un selector o un actor. | `14` §16 (P13, decisión 34) |
| Las propiedades de una relación se declaran por contexto, como hechos: `(property comparte transitive)` en un contexto. | `14` §4 |
| El valor que kimun calcula con las reglas es un índice derivado **por hecho y contexto**, nunca escrito por un actor. | `docs/v2/drafts/preguntas-abiertas.md`, fila `D-G-operacional` (JP, 2026-12-15) |
| Sentido y verdad son cuestiones distintas, y cómo se relacionan sigue abierto. | `00-nucleo.md` 4.1 y 4.2; el plan, nota sobre J1 |

Dos de esas filas tienen un estatuto que importa para el orden de cortes (§8): todo el conflicto
lógico de `14` §6 es «contrato objetivo de la capa G», la capa del sentido y la verdad, que está
bloqueada por la decisión abierta; el índice derivado por hecho y contexto, en cambio, ya está
aceptado e implementado.

Lo que **no está escrito** en ningún documento, y este borrador necesita:

1. Si una regla escrita como forma SHACL es un hecho del discurso como cualquier otro (pregunta 1).
2. Si lo dicho en un discurso más general se sostiene en uno más fino sin declararlo. `00-nucleo`
   1.3 dice que hay jerarquías y que cruzar exige una correspondencia; no dice si bajar por la
   jerarquía es un cruce (pregunta 2).
3. Con qué se dice la taxonomía de contextos: con qué relación y en qué discurso (pregunta 3).
4. Cómo cuenta, en cada discurso, un hecho que responde a varios. `00-nucleo` 1.2 dice «pertenece
   a un contexto», en singular; JP dijo después que puede responder a varios. No es
   necesariamente una contradicción entre los dos, pero la representación queda abierta (pregunta 4).
5. Dónde queda guardado un conflicto sin resolver. `14` §6 dice «fuera del pool afirmado»; no dice
   si se guarda o se recalcula.
6. Qué violaciones de una regla son un choque entre cosas dichas y cuáles son falta de sentido
   (algo que no se puede decir así en ese discurso). Es de la capa G y este borrador no lo fija.
   Aquí «coherente» quiere decir solo «sin choques»; lo sin sentido (*unsinnig*) queda fuera.

## 2. Qué hace hoy kimun y en qué se aparta

El ejemplo es `docs/v2/tests/agente-nuevo/`: tres revisiones de un proyecto chico. Kimun las leyó
una por una, y a lo que leyó cada vez lo llama publicación. Salidas completas en
`salida/hoy-r1.txt`, `-r2.txt` y `-r3.txt`.

### 2.1 Juzga mezclando los contextos

| Publicación | Se dice en QA | En Producción | `validate-shapes` | `check api-de-pagos --context qa` | `doctor` |
|---|---|---|---|---|---|
| Primera | OAuth | OAuth | `:conforms true` | código 0 | `verdict: ok`, código 0 |
| Segunda | OAuth, SAML | OAuth | `:conforms false` | «3 of 4 facts … break a rule of context qa», código 3 | `shapes/Violation`, código 3 |
| Tercera | SAML | OAuth | `:conforms false` | «2 of 3 facts … break a rule of context qa», código 3 | `shapes/Violation`, código 3 |

- **En la tercera el choque no existe en ningún discurso.** Los dos hechos que kimun cuenta se
  dicen en lugares distintos: SAML en `qa`, OAuth en `produccion` (`salida/modelo-r3.txt`, línea
  «hoy»).
- **En la segunda acierta, pero cuenta de más.** De los tres hechos que da por rotos, uno es el
  OAuth de Producción.
- **En la primera pasa por casualidad.** «OAuth en QA» y «OAuth en Producción» son dos cosas dichas
  (dos identificadores, `b2db2b87` y `b915945a`), pero el validador recibe los hechos sin contexto,
  los recibe como uno solo y cuenta un solo modo.

Por qué: `components/shacl/src/kimun/shacl/core.cljc:78` arma los datos de la validación con todas
las proposiciones, sin separar por contexto, y `adapters/semantic/kimun_semantic/ops.py:386` une lo
que recibe. El contexto que se le pasa a `check` solo elige qué reglas cuentan
(`components/shacl/src/kimun/shacl/sdk.cljc:50-62`). Kimun lo dice de sí mismo: su ayuda avisa que
cada regla se juzga «with the facts of every context together» (`sdk.cljc:103` y `:109`;
`components/command/src/kimun/command/commands/evaluate.cljc:87`).

Esto se aparta de `14` §3 («la contradicción lógica se evalúa dentro de un contexto») y también de
una decisión que JP ya aceptó: el valor que se calcula con las reglas es «por hecho y contexto»
(`preguntas-abiertas.md`, `D-G-operacional`).

### 2.2 Informa una violación; no abre un conflicto

Lo que kimun entrega en la segunda publicación (`salida/hoy-r2.txt`):

```
{:conforms false, :results [{:focus "api-de-pagos", :path "despliegue/modo-de-autenticacion", :value nil,
  :severity "sh:Violation", :source-shape "qa/ModoUnico", :constraint "sh:MaxCountConstraintComponent", …}]}
```

- **No dice qué cosas dichas chocan.** Nombra el término y la relación. No trae los dos hechos, ni
  en qué contexto se dijo cada uno, ni qué fuente lo respalda (`:value nil`).
- **Lo trata como un error que rechaza.** `doctor` lo clasifica `:severity :error`
  (`components/doctor/src/kimun/doctor/doctor.cljc:207-208`) y sale con código 3, que en la tabla de
  kimun es «rejected». `14` §6 dice que un conflicto sin resolver no bloquea el resto.
- **No queda nada guardado.** Después de las tres publicaciones `history list` da `count: 0`, y
  una publicación guarda lo que se dijo, no lo que se juzgó.
- **No hay nada con qué resolverlo.** El código del producto no nombra un conflicto entre cosas
  dichas: «conflict» aparece solo para escrituras de archivos, publicaciones simultáneas y nombres
  repetidos, y «contradic» no aparece (`salida/buscar-conflicto.txt`). La forma «ambiguo, con
  candidatos» sí existe, para nombres y para fragmentos de fuentes (código de salida 2), no para
  hechos.

### 2.3 Un hecho tiene un solo contexto

- En el ejemplo y en este repositorio, el contexto de toda proposición es un texto: 3397 de 3397 y
  12.398 de 12.398; ninguna tiene una colección (`salida/modelo-r1.txt` y `modelo-kimun.txt`,
  sección A).
- El contexto es parte de la identidad: el identificador de una proposición es la huella de
  `{:r :a :b :context}` (`components/graph/src/kimun/graph/db.cljc:288`; recalculado en 200
  proposiciones, coinciden las 200).
- En la base, `:prop/context` es un texto de un solo valor
  (`components/datom-mapping/src/kimun/datom_mapping/datalog.cljc:38`).

### 2.4 El contexto es un nombre, no algo de lo que se predica

- **Nada se dice de un contexto.** En el ejemplo hay 8 proposiciones dichas en `qa` y ninguna que
  hable de `qa`; `kimun declare about qa` contesta «no statement names it» (`salida/hoy-r1.txt`).
  En este repositorio, de 20 contextos con hechos, ninguno aparece como sujeto u objeto de una
  proposición (`modelo-kimun.txt`, sección C).
- **Un contexto solo tiene ficha si su archivo declara una dirección web.** La ficha guarda esa
  dirección y dónde se declaró (`db.cljc:537-548`;
  `components/declaration/src/kimun/declaration/core.cljc:1520`). `qa`, `produccion` y `despliegue`
  no tienen ninguna (sección C).
- **Se filtra por igualdad de nombre.** Preguntar por un contexto compara textos
  (`db.cljc:1093`). Los términos sí tienen jerarquía (`db.cljc:1094-1095`); los contextos no.

Esto se aparta de `14` §3 («un contexto es un nodo») y de lo que JP dijo: los contextos son tan
contexteables como cualquier hecho.

### 2.5 Lo que ya calza

- **La regla ya se guarda como cosas dichas en un contexto.** `qa/ModoUnico` son cinco
  proposiciones del contexto `qa` (`salida/historia-r3.txt`, `publications show 2 --context qa`).
- **La misma forma en dos contextos son dos cosas dichas**, como pide `00-nucleo` 1.4.
- **La historia de lo dicho está.** Kimun sabe que «OAuth en QA» se dijo en las publicaciones
  primera y segunda, que dejó de decirse en la tercera, qué archivo lo causó, y aclara que eso
  no es que sea falso (`salida/historia-r3.txt`).

## 3. Qué significa «coherente dentro de un contexto», con los datos que hay

### 3.1 Qué se sostiene en un discurso

La lectura mínima es: en un discurso se sostiene lo dicho en él. No alcanza. La regla de QA habla
de los servicios, y que `api-de-pagos` es un servicio se dice en `despliegue`, el discurso general
del que QA es una parte. Medido (`salida/modelo-r2.txt`, sección E):

| Qué se toma como sostenido en `qa` | Primera | Segunda | Tercera |
|---|---|---|---|
| esperado | 0 choques | 1 | 0 |
| hoy: todo lo dicho en cualquier contexto | 0 | 1 (con un hecho de Producción) | **1** |
| solo lo dicho en `qa` | 0 | **0** | 0 |
| lo dicho en `qa` y en `despliegue`, que lo contiene | 0 | 1 | 0 |

Con solo lo dicho en `qa`, la regla no tiene de quién hablar y calla en la segunda publicación,
que es justo donde hay un choque. Es peor que lo de hoy, porque no se nota.

La tercera fila supone dos cosas: que `qa` está bajo `despliegue`, y que lo dicho en el discurso
general se sostiene en el fino. La primera se la di al script a mano; la segunda no está escrita
(§1) y es la pregunta 2. Lo que sí está escrito es el otro sentido: pasar de un discurso a otro
que no lo contiene exige una correspondencia declarada (`00-nucleo` 1.3; `14` §3). Por eso lo de
Producción no entra en QA.

Con esa lectura, el choque de la segunda publicación sale así, con la forma de `14` §6:

```
{:context "qa", :kind :contradiction, :rule "qa/ModoUnico",
 :facts [{:id "b2db2b87", :b "OAuth", :dicho-en "qa", :fuentes ["README.md"]}
         {:id "9010cb56", :b "SAML",  :dicho-en "qa", :fuentes ["config/qa.yaml"]}],
 :candidates ["OAuth" "SAML"]}
```

Lo escribe el script de medida, no kimun. `:rule` no está en la forma de `14` §6: lo agrego porque
sin la regla no se sabe qué hace incompatibles a los dos hechos (la propuesta
`kimun-spec-grafo-contextual.md` §2 lo pide: una contradicción «requiere una regla»).

### 3.2 De dónde sale hoy la taxonomía

De ningún lado. Lo que hay (`salida/modelo-r1.txt` y `modelo-kimun.txt`, sección D):

| Dato | Qué dice en realidad | Estado |
|---|---|---|
| El `(:require …)` del archivo de declaraciones | «uso nombres de ese otro archivo» | Está en el archivo; no llega al grafo. `qa` requiere a `despliegue`. |
| El nombre con puntos (`wiki.docs` bajo `wiki`) | kimun ya deduce de ahí la jerarquía de los **términos** (`components/graph/src/kimun/graph/hierarchy.cljc:39-46`) | Para contextos no se usa. En este repositorio ningún contexto tiene por prefijo a otro. |
| Hechos sobre contextos | nada | 0 proposiciones. |

El `require` da el resultado esperado en las tres publicaciones (misma tabla, variante `req`), y
es lo que el borrador anterior midió como «b2». Pero no es una taxonomía de discursos, y la medida
de §5.2 lo muestra: al separar QA en dos discursos más finos, ninguno requiere a `qa`, y la regla
deja de hablar de ellos sin aviso.

### 3.3 En este repositorio

`salida/modelo-kimun.txt`: 12.398 proposiciones en 20 contextos; se dicen reglas en 7. Hoy hay un
solo resultado de validación (una regla de arquitectura sobre un archivo). Juzgando por discurso
sale el mismo, en el discurso donde se dice la regla, con y sin taxonomía. Este repositorio no
tiene ningún caso donde lo dicho en un contexto rompa la regla de otro, así que no distingue nada:
lo que distingue es el ejemplo.

Ese resultado sirve para otra cosa. No es un choque entre dos hechos: es un hecho solo contra una
regla. Si la regla es también algo dicho (punto 7 del modelo), todo choque es entre cosas dichas,
la regla y uno o más hechos, y las resoluciones son las mismas, incluida la que JP nombró: la
regla dejó de valer.

## 4. Un hecho que responde a varios contextos

Hoy no se puede (§2.3). Las maneras de representarlo, con su costo medido en identificadores
(`salida/modelo-r1.txt` y `modelo-kimun.txt`, sección B; este repositorio tiene 12.398
proposiciones y 12.395 formas distintas, 3 de ellas dichas en dos contextos):

| Opción | Cómo queda un hecho que responde a tres contextos | Identificadores de hoy que cambian | Qué cuesta |
|---|---|---|---|
| 1. Una proposición por contexto, como hoy | tres proposiciones y un hecho más que dice que son el mismo decir | 0 | El hecho se triplica; corregirlo son tres cambios coordinados. Que responde a los tres a la vez queda dicho aparte. |
| 2. Un conjunto de contextos dentro de la identidad | una proposición | 0 si el conjunto de uno se escribe como hoy; 12.398 si no (medido: escrito como colección da otra huella) | El contexto deja de ser un texto en todo el código. Agregarle un contexto a un hecho lo convierte en otro hecho. |
| 3a. La forma `(R A B)` con identificador propio, y «esta forma se dice en C» como una afirmación aparte, al lado del identificador de hoy | una forma y tres afirmaciones | 0 (se agregan 12.395 identificadores de forma) | Una entidad más por forma. `diseno-grafo-publicado-crab.md`, D3, midió 5 datos más por proposición en la base. |
| 3b. Lo mismo, con el identificador de la afirmación derivado del par (forma, contexto) | igual | 12.398, y todo lo que los cite | Es lo que pide la propuesta `kimun-spec-grafo-contextual.md` §2. |

Recomiendo **3a**. Es la única donde «este hecho responde a este contexto» es a su vez algo dicho,
con quién lo dijo y qué lo respalda, y por tanto se puede decir en un discurso, discutir y retirar.
Eso es lo que piden «tan contexteable como cualquier hecho» y `14` §16 (la pertenencia la afirma
un selector o un actor). No cambia ningún identificador. La decisión es de JP y ya estaba anotada
como D3 en el plan.

Ninguna opción contesta lo que importa para la coherencia: si ese hecho cuenta entero en cada uno
de sus contextos (pregunta 4).

## 5. Qué es un conflicto

### 5.1 Forma y lugar

La forma es la de `14` §6, más la regla (§3.1). El lugar, según `14` §6, es «fuera de lo afirmado
hasta que un actor lo resuelve». Hoy no vive en ningún lado (§2.2).

Hay dos cosas distintas que guardar, y propongo tratarlas distinto:

- **Que hay un choque** se puede recalcular: sale de lo dicho y de las reglas de cada publicación,
  y kimun ya guarda las dos cosas por publicación. Es un índice derivado, como el valor que se
  calcula hoy con las reglas. «¿Desde cuándo choca QA?» se contesta recalculando sobre las
  publicaciones anteriores.
- **Que alguien lo resolvió, cómo y por qué** no se puede recalcular: es un acto. `14` §6 pide una
  transacción registrada. Guardarlo es de la capa G (§8).

### 5.2 Las resoluciones, sobre las tres publicaciones

La segunda publicación tiene el choque de §3.1. Las tres salidas que admite `14` §6:

**Separar en contextos.** El README habla de QA según la documentación y la configuración de QA
según lo desplegado: dos discursos más finos bajo `qa`. Medido sobre una copia de la segunda
publicación (`resolucion-separar/`, `salida/modelo-r2-separado.txt`):

| | Choques |
|---|---|
| `qa` (queda la regla) | 0 |
| `qa.documentado` (OAuth, del README) | 0 |
| `qa.configurado` (SAML, de la configuración) | 0 |
| kimun hoy, sobre la misma copia | 1 |

Lo que muestra la medida:

- Con el kimun de hoy, separar no resuelve nada: sigue mezclando y sigue dando la regla por rota.
- Funciona solo si la regla dicha en `qa` se sostiene en los discursos que `qa` contiene, y lo
  dicho en ellos no sube a `qa`. Si subiera, el choque volvería (pregunta 2).
- Con el `require` como taxonomía también da 0, pero porque la regla dejó de hablar de los dos
  discursos nuevos. Un silencio, no una coherencia (§3.2).
- Los dos hechos cambian de identificador al cambiar de contexto (`b2db2b87` pasa a `661de2ac`),
  y nada dice que el nuevo es el viejo movido para resolver un choque.

**Corregir o retirar, con historia.** Es lo que pasa entre la segunda publicación y la tercera:
alguien corrige el README. Kimun ya guarda esa historia (§2.5). Lo que no guarda es que ese cambio
cerró un choque: `publications diff 2 3` dice qué desapareció y qué archivo lo causó, nada más.

**Marcar una fuente como equivocada en ese contexto**, con un hecho sobre su fragmento. No hay con
qué: se puede escribir un hecho sobre un fragmento del README, pero nada lo lee al juzgar. No lo medí.

Cuál de las tres corresponde no lo decide kimun. `14` §6: lo resuelve un actor.

### 5.3 Mientras no se resuelve

`14` §6: el conflicto marca el contexto afectado, y las consultas que lo tocan devuelven «ambiguo»
con los candidatos, sin elegir. Hoy, en la segunda publicación, preguntar el modo de QA devuelve
los dos hechos sin ninguna marca (`salida/hoy-r2.txt`, primer comando), y `doctor` falla el
proyecto entero.

## 6. Qué contesta cada comando

«Hoy» está medido en la tercera publicación (`salida/hoy-r3.txt`). «Bajo el modelo» es lo que se
sigue de §0 y de las medidas de §3 y §5; ningún comando lo hace.

| Comando | Hoy | Bajo el modelo |
|---|---|---|
| `validate-shapes` | Un veredicto para todo: `:conforms false`, con un resultado que nombra término, relación y regla. | Una respuesta por discurso donde se sostiene alguna regla. En la tercera: `qa`, coherente. En la segunda: `qa`, un choque, con los dos hechos, quién dice cada uno y la regla. |
| `check api-de-pagos --context qa` | Lista los hechos del término en cualquier contexto y da por rotos dos de tres, entre ellos el OAuth de Producción. Código 3. | Lista lo que se sostiene en `qa` sobre el término: SAML (dicho en `qa`, dos fuentes) y que es un servicio (dicho en `despliegue`). El OAuth de Producción no aparece. Nada en conflicto. |
| `check api-de-pagos --context produccion` | Lista también el hecho de QA, y a cada hecho le cuelga la violación de la regla de QA con valor `:unknown`. | Lista lo que se sostiene en `produccion`. Ninguna regla habla ahí: sin juicio. |
| `operational-value ID {:context "qa"}` | `:false` para SAML en QA. También juzga con las reglas de QA el hecho de Producción: `:false`. | Para SAML en QA: coherente. Para el hecho de Producción: no es un valor, es «ese hecho no se dice en `qa`». |
| `doctor` | `shapes/Violation`, error, código 3. | Tercera: sin hallazgos. Segunda: un conflicto pendiente en `qa`, con sus hechos y sus fuentes, y el resto del proyecto sano. Si eso hace fallar al comando es la pregunta 5. |

Los nombres `:true`, `:false` y `:unknown` de hoy vienen de la decisión `D-G-operacional`. Este
borrador no los cambia ni los interpreta: cómo se nombran es de la capa G.

## 7. Preguntas para JP

**1. ¿Una regla es una cosa dicha más?**
Afecta todo lo demás: si lo es, una regla se sostiene en un discurso por lo mismo que un hecho, se
retira o se depreca con la misma historia, y un choque se puede resolver también moviendo o
retirando la regla. Si no, hace falta un mecanismo aparte que diga dónde rige cada regla.
Lo que se sabe: los datos ya son así (§2.5); `14` §4 lo dice de las propiedades de una relación;
tú lo dijiste de un registro de decisión y de una regla que se depreca.
Recomiendo que sí. Queda sin tocar una distinción que es de la capa G: una regla puede declarar
una exclusividad (dos hechos no van juntos) o una condición de sentido (eso no se puede decir así).

**2. Lo dicho en un discurso general, ¿se sostiene en los más finos sin declararlo?**
Afecta qué quiere decir «coherente en QA». Lo que se sabe: sin eso la regla de QA calla (§3.1);
con eso, y sin que nada suba ni cruce de costado, el ejemplo da lo esperado en las tres
publicaciones y la resolución por separación funciona (§5.2).
Recomiendo: baja siempre, no sube nunca, y todo otro cruce es una correspondencia declarada, que
es lo que ya dice `14` §3. Consecuencia que conviene que confirmes: si el discurso fino dice algo
distinto del general, eso es un choque que se resuelve, no una excepción que gana en silencio.

**3. ¿Con qué se dice la taxonomía de discursos?**
Afecta el primer corte de código. Hoy no existe (§3.2). Opciones: (a) el `require` del archivo: no
pide escribir nada, pero dice otra cosa y calla reglas al separar (§5.2); (b) hechos sobre los
contextos, con una relación propia, dichos en algún discurso; (c) el nombre con puntos, como ya se
hace con los términos.
Recomiendo (b): es la única donde la taxonomía es contexteable, que es lo que pediste. (c) puede
acompañarla como hecho calculado, igual que en los términos, si te parece.

**4. Un hecho que responde a varios contextos, ¿cuenta entero en cada uno? ¿Y cómo se guarda?**
Afecta la coherencia y los identificadores. Dos lecturas: el hecho está en el discurso de la API
y también en el del despliegue, y en cada uno puede chocar; o se sostiene solo donde se cruzan
todos. Recomiendo la primera: es lo que dice «habla a la vez de», y la segunda se puede expresar
como un discurso más fino. Para guardarlo recomiendo la opción 3a de §4, que no cambia ningún
identificador.

**5. Un conflicto sin resolver, ¿hace fallar a `doctor`?**
Afecta a quien use kimun en una integración continua. Dijiste que el grafo tiene que ser siempre
coherente; `14` §6 dice que un conflicto sin resolver no bloquea el resto.
Recomiendo que las dos cosas valgan: lo afirmado sigue coherente porque el choque queda apartado
como conflicto, y `doctor` lo informa con categoría propia, nombrando el discurso, los hechos y
las fuentes, sin llamarlo error del proyecto. Que el código de salida sea distinto de cero mientras
haya conflictos pendientes me parece útil, pero es tuyo.

## 8. Orden de cortes

Cada corte de código cierra con su prueba del agente nuevo (fase Z del plan).

| # | Corte | Dónde | Espera |
|---|---|---|---|
| 1 | Todo contexto tiene ficha en el grafo, declare o no una dirección web. | `declaration/core.cljc:1520`; `graph/db.cljc:537-548` | Nada. Es parte de D1 del plan. |
| 2 | De un contexto se predica, y la taxonomía son hechos. Una sola función contesta «qué discursos se sostienen en este». | `graph/db.cljc`; una función nueva | Preguntas 2 y 3. |
| 3 | Juzgar por discurso: una corrida por discurso donde se sostiene alguna regla; cada resultado trae su discurso, los hechos que chocan y la regla. | `shacl/core.cljc:67-94`, `145-165` y `193-218`. La opción para filtrar por contexto ya existe (`components/rdf/src/kimun/rdf/turtle.cljc:613-620`). | Corte 2; pregunta 1. |
| 4 | Los comandos leen eso: `operational-value`, `check`, `doctor` y los textos de ayuda que hoy avisan de la mezcla. | `shacl/sdk.cljc:25-84` y `:103-109`; `command/commands/evaluate.cljc:80`; `doctor/doctor.cljc:195-222` | Corte 3; pregunta 5. |
| 5 | Prueba: la pregunta 13 de `docs/v2/tests/agente-nuevo/preguntas.md` da lo esperado, y también la 6, la 7 y la 8 cuando esté lo que les falta por otro lado. | `runs/agente-nuevo/` | Corte 4. La 6 necesita además juzgar una publicación anterior (B3 del plan); la 7 y la 8, probar una afirmación dentro de un contexto sin escribirla (C1). |
| 6 | Un hecho responde a varios contextos. | esquema e identidad | Pregunta 4 (D3 del plan). |
| 7 | Reglas que comparan discursos (QA y Producción con el mismo modo): se dicen en un discurso al que los otros dos se proyectan con una correspondencia declarada. | — | D4 y D5 del plan. |
| 8 | El conflicto como cosa guardada fuera de lo afirmado; la resolución como acto registrado (quién, por qué, qué choque cierra, qué hecho viejo es el nuevo movido); las consultas contestan «ambiguo, con candidatos»; los nombres de los valores; qué es choque y qué es falta de sentido. | — | La capa G (G3, G5 y G6 del plan) y J1. |

Los cortes 1 a 5 no fijan ninguna lectura de «verdadero»: calculan un índice derivado, como el de
hoy, sobre los hechos de cada discurso. El corte 3 es, en código, casi el mismo que el borrador
anterior describió como «validar por contexto» (su §6); lo que cambia es de dónde sale qué se
sostiene en un discurso y qué se entrega.

## 9. Lo que no medí

- **El cambio hecho.** Todo lo de «bajo el modelo» sale de un script que llama a las funciones del
  producto con los hechos recortados. Ningún comando de kimun lo hace.
- **Una taxonomía dicha en el grafo.** No existe. La del ejemplo se la pasé al script por parámetro.
- **Los tests.** El borrador anterior midió, sobre el commit `3c9043b1`, que validar por contexto
  leyendo el `require` no cambia ningún test de 18 espacios de nombres (su §7). No lo repetí sobre
  el commit de hoy ni con una taxonomía que no sea el `require`. Dos de esos tests son reglas de
  un paquete que juzgan a quien lo usa: bajo el modelo, eso pide que el discurso de quien usa el
  paquete esté bajo el del paquete, y no lo probé.
- **Un hecho en varios contextos.** No hay ninguno; medí solo el costo en identificadores.
- **Un choque de un solo hecho contra una regla, con la forma de conflicto.** En el único caso de
  este repositorio el script deja `:facts` vacío: el sujeto es un archivo y el script solo arma los
  hechos cuando es un término.
- **Marcar una fuente como equivocada**, y **proyectar un discurso sobre otro**: no hay mecanismo.
- **La regla que compara ambientes** del borrador anterior (su §4.2): la midió con el `require`.
  Bajo el modelo es el corte 7 y no la repetí.
- **Lo calculado por kimun** (la jerarquía que deduce de los nombres, lo que infiere el razonador):
  en qué discurso se sostiene. El borrador anterior leyó en el código que el razonador también
  mezcla contextos; no lo comprobé.
- **Lo sin sentido.** Nada de este borrador distingue un choque de una falta de sentido.

## 10. Cómo reproducir

Todo en `runs/research/2026-12-28-crab-datomic/coherencia-por-contexto/` (2026-12-28, commit
`78525e48`, pySHACL 0.40.2), con el candado y el tope de memoria de `docs/operacion-agentes.md`:

```bash
export KIMUN_POD=<checkout principal>/pods/treesitter/target/release/pod-kimun-treesitter
export KIMUN_SEMANTIC_PYTHON=<checkout principal>/adapters/semantic/.venv/bin/python
R=runs/research/2026-12-28-crab-datomic/coherencia-por-contexto
KIMUN_PREFIJO="timeout 900 flock /tmp/kimun-bb.lock $HOME/bin/memcap 3" KIMUN_UNA_JVM=1 \
  docs/v2/tests/agente-nuevo/armar.sh --hasta 1 DIR            # y --avanzar DIR para la segunda y la tercera
$R/hoy.sh DIR                                                   # §2 y §6, en cada publicación
$R/modelo.sh DIR/proyecto --bajo "qa<despliegue,produccion<despliegue" --requires   # §2.3, §2.4, §3, §4
cp -r DIR/proyecto COPIA && cp $R/resolucion-separar/qa.clj COPIA/kimun/ \
  && mkdir COPIA/kimun/qa && cp $R/resolucion-separar/qa/*.clj COPIA/kimun/qa/      # en la segunda publicación
$R/modelo.sh COPIA --bajo "qa<despliegue,produccion<despliegue,qa.documentado<qa,qa.configurado<qa" --requires   # §5.2
$R/historia.sh DIR                                              # §2.5 y §5.2, en la tercera publicación
$R/modelo.sh . --requires --muestra 3                           # §3.3 y §4, este repositorio
$R/buscar-conflicto.sh                                          # §2.2
```

| Archivo | Qué es |
|---|---|
| `hoy.sh`, `salida/hoy-r{1,2,3}.txt` | lo que kimun contesta hoy en cada publicación |
| `modelo.clj`, `modelo.sh`, `salida/modelo-r{1,2,3}.txt`, `salida/modelo-kimun.txt` | qué hay en el grafo (secciones A a D) y la coherencia por discurso (E) |
| `resolucion-separar/`, `salida/modelo-r2-separado.txt` | la segunda publicación con QA separado en dos discursos |
| `historia.sh`, `salida/historia-r3.txt` | lo que kimun guarda de la corrección del README |
| `buscar-conflicto.sh`, `salida/buscar-conflicto.txt` | dónde nombra el código un conflicto |

En las salidas de `modelo.clj`, la etiqueta «calculados por kimun (kimun.\*)» cuenta los contextos
de nombre `kimun.*`; en este repositorio incluye `kimun.architecture`, que no es calculado.
