# Dictamen de gates (D-G) — revisión de `integracion-d0-g-completo.md §5`

Autor: Pi. Solo lectura; no edité el informe ajeno ni docs/código/spec/roadmap. No decido
contenido por el dueño: clasifico qué pregunta es realmente un gate, qué es inferible/implementable
y qué correcciones hay. Contraste con `00 §1.2, §1.3, §4.1`, `14 §3–4` y `§18`, y con el texto
alemán del Tractatus (transcripción de 526 nodos).

## Clasificación en una tabla

| # (`integracion §5`) | ¿Gate del dueño? | Motivo |
|---|---|---|
| 1. Canonicalizar falsedad: `(R A B):false` vs `~(R A B):true` | **Parcial**: solo la parte de **identidad del hecho** | la parte de sintaxis/índice (Datalog, `not`) es implementable; queda 1 pregunta semántica |
| 2. Dónde vive el sentido/admisibilidad `S_i` (M vs G) | **No**: inferible del contrato | `14 §4` ya declara el vocabulario admisible `L_i` por contexto; `14 §8` hace los índices derivados |
| 3. Condición de `False`: textual vs derivada | **No como pregunta nueva**: cae en D-G (ya abierto) | representable en spec con evidencia/derivación; la **autoridad** es D-G (`00 §4.2–§4.3`) |

## Pregunta 2 — sentido/admisibilidad: **no es gate**

Contraste pedido:
- `00 §1.2`: "toda proposición pertenece a un contexto, y **el contexto fija** el álgebra de `R` y
  el sentido de `A` y `B`". → el sentido es **contextual**.
- `00 §1.3`: relaciones, términos y contextos ocupan lugares en jerarquías; cruzar contextos exige
  correspondencia justificada. → la admisibilidad depende de taxonomías.
- `00 §4.1`: "la evaluación de la verdad **presupone** esclarecer el sentido en su contexto:
  *sinnvoll*, *sinnlos*, *unsinnig*". → el sentido precede a la verdad, dentro del contexto.
- `14 §3`: un `W_i` es nodo `:fact/:context` **y** árbol-índice.
- `14 §4`: `R`, `A`, `B` son símbolos en árboles de taxonomía; **"el vocabulario admisible de un
  contexto (relaciones, ejes `A × B`; `L_i` en Matrix) es un documento `source` en EDN"**.
- `14 §18`: todo documento es instancia de una clase; la clase (M) aporta el **tipado estructural**
  y el perfil por store.
- `14 §8`: `W_i` se evalúa como matrices booleanas; **son índices derivados**, nunca autoridad.

Dictamen: no es "M **o** G". El contrato ya reparte: **la admisibilidad se declara por contexto**
(`L_i`, documento `source`, lado G) y **la estructura/tipado la aporta la clase** (M, `14 §18`);
la `S_i` materializada es un **índice derivado** (`14 §8`), no un dato persistido con autoridad.
Por tanto la pregunta está respondida por `00`/`14`; solo queda implementación (cómo se calcula y
cachea), que es decisión de diseño, no del dueño. Corregir el planteamiento "¿M o G?" por
"¿cómo se declara `L_i` y cómo se deriva `S_i`?".

## Pregunta 3 — condición de `False` (textual vs derivada): **no es un gate nuevo**

- Es **representable en spec sin gate**: un hecho lleva (a) valor `True/False` y (b) evidencia o
  derivación (span anclado, o regla/modelo + inputs). `02 §3.2` ya obliga evidencia por arista;
  `14 §7` ya distingue anclas de evaluación (motor/versión); `14 §5` maneja afirmación como
  evidencia con origen.
- Lo que **no** se puede cerrar en spec es la **autoridad**: si un `False` derivado por exclusión
  cuenta como establecido o exige acto de un actor. Eso es exactamente `00 §4.2` ("sentido y verdad
  son cuestiones distintas; D-G abierta: si *anclado/derivado* es el eje de la verdad o expresa el
  soporte") y `00 §4.3` ("registrar una afirmación no basta para establecerla … ningún motor
  confiere autoridad").
- Dictamen: **no añadir una pregunta nueva**; la pregunta 3 se subsume en D-G. La spec puede fijar
  ya la *forma* (todo hecho con `:evidence`/`:derivation`), y D-G decide la *fuerza* (si un derivado
  es autoritativo o promovido).

## Pregunta 1 — canonicalización de la falsedad: **queda 1 núcleo semántico**

- La disyuntiva mezcla dos cosas: **identidad** (semántica) y **sintaxis/índice** (implementación).
- La parte implementable: Datalog admite `not`, o un predicado con `truth=false`; ambas se pueden
  generar y consultar igual. TLP 5.5/5.502 (la negación es la operación `N(ξ)`) y 4.0621 (`~` no
  corresponde a nada en la realidad) no obligan a una sintaxis.
- La parte que **sí pesa**: ¿la **identidad del hecho incluye la forma/sentido** de la proposición
  —`p` y `~p` son dos coordenadas distintas con la misma realidad (TLP 4.0621)— o se colapsa a
  `(R A B)` con un booleano? Afecta "mismo hecho" para contradicción (`00 §4.4`, dentro de `W_i`) y
  para la misma forma proposicional en dos fuentes (`00 §1.4`).
- Dictamen: **es la única pregunta con núcleo semántico no cubierto por D-G**, pero **admite un
  default estructurable** (preservar la forma proposicional como identidad y tratar la polaridad
  como valor, con el evaluador conociendo la equivalencia de 4.0621). Por eso la marco
  **indispensable solo si el dueño no acepta ese default**; no elijo por él. Recomendación de
  redacción: preguntar únicamente "¿la identidad del hecho incluye el sentido de la proposición?",
  no "¿cómo canonicalizar e indexar?".

## Correcciones a `integracion §5`

1. **Cita**: se vuelve a atribuir *unsinnig* a **5.4733**; corresponde a **4.003, 4.1272, 6.53**
   (5.4733 dice "keinen Sinn"). Ya señalado en `revision-pi-tractatus.md §1`.
2. **Cita 5.512**: se parafrasea como "la negación invierte el sentido sin crear un objeto nuevo".
   5.512 literalmente dice que `~p` es verdadera cuando `p` es falsa y que **lo que niega no es el
   signo `~` sino la regla común** a todas las notaciones que niegan `p`. La paráfrasis es aceptable
   como glosa, no como cita.
3. **Hecho negativo vs proposición falsa**: la pregunta 3 usa 2.06 (*negative Tatsache*) para
   hablar de `False`. 2.06 es el **no-consistir** (lado ontológico); `False` es un valor de la
   proposición (4.25). No identificar "hecho `False`" con "hecho negativo".
4. **`S_i` no es dato con autoridad**: la opción "persistir `S_i` en G" choca con `14 §8` (índices
   derivados, nunca `p×p` global). El contrato persistible es el **vocabulario `L_i`** (`14 §4`),
   no la matriz.
5. **Título de §6 "arquitectura canónica"**: es propuesta, no contrato (ya notado en
   `revision-pi-tractatus.md §5`).

## Qué queda realmente al dueño (sin decidir por él)

- **Indispensable con núcleo semántico**: solo la parte de identidad de la Pregunta 1 (¿la
  identidad del hecho incluye el sentido de la proposición?). Con default posible.
- **Ya en D-G, no repetir**: la fuerza/autoridad de un `False` derivado (Pregunta 3).
- **No es gate**: Pregunta 2 (sentido/admisibilidad), resuelta por `00 §1.2/§4.1` y `14 §3–4, §8`.
- **No volver a preguntar**: ausencia = no sabido / no mapeado (ya contestado).
