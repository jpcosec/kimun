# Las anclas de código salen como Web Annotation: el manual decía que faltaban

Corte del 2026-12-14. Pendiente verificado en `docs/v2/17-estandares.md §3`, fila
**tree-sitter** (`docs/v2/17-estandares.md`, línea 47 hasta hoy): decía «falta la salida en
Web Annotation» para las anclas de código (Python, JS/TS/TSX, SQL). La proyección de `(at …)`
ya cubre cualquier ancla que resuelva una lengua registrada, y las lenguas de código están en
`kimun.lib.languages/default` (`lib/code/anchors.cljc` + `lib/code/grammars.cljc`), así que la
frase era falsa.

## Qué se hizo

- `test/kimun/lib/rdf/turtle_test.cljc`: prueba nueva
  `code-anchors-are-web-annotation-specific-resources`, al lado de la de Markdown. Ancla el
  símbolo `Foo.bar` de un `mod.py` con `(at "mod.py" {:symbol "Foo.bar"})`, resuelve con
  `declared/states` y `languages/default`, y exige la misma proyección que una sección de
  Markdown: `oa:SpecificResource`, `oa:hasSource` al archivo, `oa:TextQuoteSelector` con el
  texto íntegro de las líneas, `FragmentSelector` `line=3,6` con `dcterms:conformsTo` RFC 5147,
  nada en `:lost`, y los mismos bytes con las proposiciones invertidas. La prueba lleva el
  `with-pod` de `test/kimun/lib/code/anchors_test.cljc`: sin pod de Python dice `SKIPPED`.
- `docs/v2/17-estandares.md` §3, fila tree-sitter: ya no dice que falta; dice que las anclas de
  símbolo de Python, JavaScript, TypeScript, TSX y SQL salen con la misma regla `:anchor`, y
  cita la prueba.

Comprobado a mano antes de escribir la prueba, sobre un proyecto temporal con un `mod.py` y una
declaración `(uses (at "mod.py" {:symbol "Foo.bar"}) foo-bar)`:
`kimun eval '(export-rdf {:format :trig})'` emitió

```
<urn:kimun:ref:at%3Amod.py%23%5B%7B%3Asymbol%20%22Foo.bar%22%7D%5D>
    rdf:type oa:SpecificResource ;
    oa:hasSource <urn:kimun:ref:at%3Amod.py> ;
    oa:hasSelector _:a1d61eba4d68eb2a5 , _:a59db6ed48588826c .
_:a59db6ed48588826c rdf:type oa:TextQuoteSelector ;
    oa:exact "    def bar(self, x):\n        \"\"\"Return x.\"\"\"\n        return x\n" .
_:a1d61eba4d68eb2a5 rdf:type oa:FragmentSelector ;
    rdf:value "line=3,6" ; dcterms:conformsTo <http://tools.ietf.org/rfc/rfc5147> .
```

## Validación

- `directed.txt`: `kimun.lib.rdf.turtle-test`, 12 pruebas, 121 aserciones, 0 fallos, 0 errores
  (con el pod; la prueba de código se salta sin pod, no finge pasar).
- `mutation.txt`: quitando las lenguas de código de `languages/default` (mutación temporal de
  `src/kimun/lib/languages.cljc`, restaurada y verificada con `diff`), la prueba falla
  (`1 errors`, exit 1): el ancla de `mod.py` ya no la acepta ninguna lengua y Markdown la
  rechaza como localizador malformado. El `src/` quedó idéntico.
- `lint.txt`: `bb lint`, 136 archivos y 27 paquetes, ok.

## Límites

- No se tocó el compilador: la proyección OA ya existía (`9c18899f`). Lo que faltaba era la
  prueba que fija que cubre código y la frase del manual; esto cierra esa deuda documental.
- Se fija `:symbol`; `{:docstring …}` resuelve por la misma regla pero no se afirma aquí.
- La prueba necesita el pod para Python; sin pod se salta con aviso.
