# Revisión de control de calidad — `agy-g-tractatus.md` e `integracion-d0-g-completo.md`

Autor: Pi. Solo lectura; no edité los informes ajenos. Contraste contra la transcripción alemana
completa `wittgenstein/Matrix/Old/tractatus/truth_machine/tractatus_tree_de.json` (526 nodos;
provenance en cabecera: `structure_source: tractatus_formatted.md`, `text_source: TLP.json`) y
contra el EPUB español (Valdés Villanueva, 2007). Verifiqué las rutas de Matrix citadas
(`truth_value.py`, `matrix.md:16`, `paper_v2/sections/03_proposed_representation.md:23`,
`atoms/…`): todas existen. Los dos informes están bien encaminados; abajo lo que hay que corregir.

## 1. Atribuciones y traducción

- **`agy` §2.3 atribuye *unsinnig* a 5.4733: es incorrecto.** 5.4733 dice "wenn er keinen Sinn
  hat…", no usa "unsinnig". Los loci de *unsinnig* son 4.003 ("nicht falsch, sondern unsinnig"),
  4.1272 ("unsinnige Scheinsätze") y 6.53. La cita de 4.4611 ("gehören zum Symbolismus") sí es
  literal y correcta.
- **`agy` §2.2 glosa 4.0621** añadiendo "la negación es una operación lógica sobre la polaridad":
  eso **no está en 4.0621**; viene de 5.5/5.502 (`N(ξ)`). Marcar como glosa, no como texto.
- **Terminología**: el EPUB español (Valdés Villanueva) traduce `Sachverhalt` = "estados de cosas",
  `Sachlage` = "situación", `Bild` = "figura", `Satz` = "proposición", `Tatsache` = "hecho". `agy`
  usa "hecho" también para `negative Tatsache` (2.06): correcto, pero debe quedar claro que
  "hecho positivo/negativo" (2.06) **no** es lo mismo que el valor de verdad de una proposición
  (ver §3).

## 2. Bivalencia ≠ mundo cerrado (lo más importante)

- `agy` §4.2 afirma que el Tractatus "confirma **con absoluta pureza**" la regla del dueño. Es una
  **sobreafirmación**: 4.023/4.25 fijan la **bivalencia de la proposición** (toda proposición *con
  sentido* es V o F); 1.12 y 2.06 afirman que la realidad es **completa** (la totalidad de los
  hechos fija lo que es y lo que no es el caso). Es decir, TLP es ontológicamente un **mundo
  cerrado**; el "no mapeado" del dueño es una decisión **representacional de kimun** (un mapa
  parcial), no una tesis del Tractatus. Presentarlo como lectura literal confunde bivalencia
  (semántica) con ausencia de mapeo (epistémica/ingeniería).
- La formulación correcta ya aparece en `agy` §4.3 ("no mapeado / no afirmado") y en
  `integracion` §4.2 (`:unmapped`): conservarla y **quitar** el "confirma con pureza" de §4.2.1.

## 3. Proposición / negación / hecho negativo / ausencia (están colapsados)

- `agy` §4.2.1 y `integracion` §4.1 escriben "Wahr = hecho positivo / Falsch = hecho negativo" y
  modelan "un hecho `:false` = estado de cosas negativo". Eso **funde cuatro cosas**:
  (i) proposición falsa, (ii) negación explícita `~p`, (iii) hecho negativo de 2.06, (iv) ausencia
  de mapeo. 4.25 los *correlaciona* para el enunciado elemental, no los identifica:
  `p` falsa y `~p` verdadera comparten realidad (4.0621) pero tienen **sentidos opuestos** (no son
  el mismo símbolo), y el "hecho negativo" es el lado ontológico (el no-consistir), no un valor.
- Recomendación: separar en el informe "polaridad de la proposición" (dominio del símbolo) de
  "hecho positivo/negativo" (dominio de la realidad). Sin esto, la decisión representacional que
  el dueño quiere precisar queda borrada.

## 4. Preguntas ya contestadas al dueño

- **`agy` §7 Duda 2 e `integracion` §5 Duda 2** preguntan si lo no mapeado se comporta como False
  bajo **mundo cerrado / Negation as Failure**. El dueño ya respondió: "lo que no se sabe
  simplemente no está mapeado", y pidió no volver a preguntar si ausencia = False. Ambas dudas
  deben retirarse (o reformularse solo como *diagnóstico de consulta*, `:unmapped`, ya decidido).
- Nota: `agy` §4.3 ya da la respuesta; §7 Q2 se contradice con §4.3 al seguir preguntándolo.

## 5. Sobreafirmaciones

- `agy` §5 se titula "Errores de **Traducción** Detectados en las Propuestas de Matrix": son
  desacuerdos conceptuales de arquitectura, no errores de traducción. Retitular ("Desvíos
  conceptuales") evita elevar interpretaciones a hechos.
- `agy` §4.2.2 llama a `TruthValue.UNKNOWN` "contaminación de lógica trivalente de bases de datos
  relacionales (tipo SQL NULL o Kleene logic)": editorializa y mezcla cosas (NULL **no** es un
  valor de verdad; Kleene es lógica trivalente). Basta: "el dueño fija True/False para kimun;
  `UNKNOWN` de Matrix no se adopta".
- `agy` §5 Error 2 ("error filosófico mayúsculo") sobre
  `paper_v2/…/03_proposed_representation.md:23` ("tautological… sinnlos") es **excesivo y en parte
  confuso**: si la implicación `vegetable ⇒ food` se fija en el vocabulario/axiomas de `W_i`, es
  **analítica dentro del sistema** (una tautología *de ese cálculo*), no una "verdad contingente
  empírica" como dice `agy`. El desacuerdo real es de vocabulario (tautología como función de
  verdad de elementales vs. analiticidad del modelo), no un error flagrante.
- `agy` §5 Error 3 se apoya en un contraejemplo débil: "la zanahoria tiene hojas rugosas" no es
  "falsa en botánica" (las zanahorias tienen hojas); es un cruce de categorías, justo lo que
  Matrix llama *unsinnig*. De hecho el propio repo lo define como **violación sintáctica**
  (`atoms/…/06_Absurdo_Unsinnig_como_Violacion_Sintactica.md`), lo que contradice la crítica de
  `agy` a Matrix en ese punto.
- `integracion` §6 llama a su diagrama "la arquitectura **canónica**": es una propuesta; "canónica"
  sobreafirma. Igual con `agy` §6 "principios directores": son propuesta, no decisión.

## 6. Complemento — 5.5151 (negación y hecho negativo)

Texto alemán (5.5151): "¿Debe formarse el signo de la proposición negativa con el signo de la
positiva? ¿Por qué no habría de poder expresarse la proposición negativa mediante un **hecho
negativo**? (Por ejemplo: si «a» no está en una determinada relación con «b», esto podría expresar
que `aRb` no es el caso.) Pero también aquí la proposición negativa se forma indirectamente a
partir de la positiva. La proposición positiva tiene que presuponer la existencia de la negativa y
viceversa." (El EPUB español coincide: "¿Por qué no habría de poder expresarse una proposición
negativa mediante un hecho negativo?").

Consecuencia precisa, que **falta** en los dos informes:
- TLP **no prohíbe** representar la falsedad mediante un hecho negativo; 5.5151 lo plantea
  explícitamente como opción expresiva. Reificar hechos negativos (2.06) es admisible.
- TLP **sí sostiene** que la proposición negativa es *derivada* de la positiva (5.5151), y que la
  negación es una operación de verdad `N(ξ)` (5.5/5.502); y 4.0621 niega que `~` corresponda a
  algo en la realidad. Es decir: la **forma/sentido** de la proposición positiva es previa; el
  hecho negativo es su correlato ontológico, no un primitivo.
- Por tanto, para kimun la elección "booleano sobre `p`" vs "proposición `~p`" vs "hecho negativo
  reificado" es **decisión representacional** (no la fija TLP); lo que TLP veda es tratar la
  negación como un objeto del mundo (4.0621). Esto debería reemplazar la actual fusión
  `:false = hecho negativo` de `agy §6.1` e `integracion §4.1`.

## 7. Qué conservar tal cual

- Las citas de 1, 1.1, 1.12, 2, 2.06, 2.061, 2.1, 2.18, 2.222, 4.022, 4.023, 4.0621, 4.25, 4.46,
  4.461, 4.4611 y la tripartición sinnvoll/sinnlos/unsinnig: correctas.
- La explicación en castellano de CAS y por qué kimun no identifica por hash (`integracion §2`):
  correcta y útil.
- El rechazo de un tercer valor `UNKNOWN` para kimun: correcto (regla del dueño).
- La única ambigüedad restante (identidad posicional vs duradera ante rename/move,
  `integracion §3.2`): bien planteada; es la de `pi-d0.md §5`.
