**REFORMULACION**

- **Propósito:** definir una batería de pruebas de formalismos (RDF, SKOS, OWL RL, SHACL, SPARQL, SCXML, Prolog, ELIZA, SHRDLU, Lisp) que muestre qué puede expresar y ejecutar CRAB.
- **Resultado:** un borrador en `docs/v2/drafts/bateria-lenguajes-formales.md` con, por formalismo, la capacidad que prueba, un caso mínimo, un oráculo, criterios para los tres niveles (representa, conserva el significado, ejecuta igual), el estado actual en kimun con su ruta, la operación del núcleo que falta y el orden de la batería.
- **Repo:** kimun.
- **Límites:** solo documentación. No escribir los casos ni tocar código. Excluido el motor matricial de wittgenstein. Wittgenstein solo en lectura.

**AMBIGUEDADES**

1. "Scope: *Fuera: escribir los casos*" frente a "Done When: *un caso mínimo ... por formalismo*". No se sabe si el caso mínimo debe ir descrito en el borrador o como archivo aparte. Para decidirlo habría que inventar el formato.
2. "*criterio de cada nivel*" y "*los tres niveles (representa, conserva el significado, ejecuta igual)*". No se define cómo se mide "conserva el significado" ni qué cuenta como "ejecuta igual". Sin eso no hay criterio verificable.
3. "*qué operación del núcleo faltaría*". No se dice qué es "el núcleo" ni dónde está documentado.
4. "*oráculo (implementación de referencia y cómo se corre)*" y "*qué hay en /home/jp/proyectos/wittgenstein sobre SHRDLU y ELIZA*". No se especifica qué implementación de referencia usar para cada formalismo. Habría que elegirla sin base en el input.
5. "*Ordenar la batería de lo más barato a lo más caro*". No se define el criterio de coste. Habría que inventarlo.
6. "*docs/v2/tests/wittgenstein-manifest.md*" aparece en Implementation Path pero no en `references`. Tampoco se explica qué son las "fases E y L" del README.
7. "*Validation: bb lint*". No se indica qué comprueba `bb lint` sobre un documento Markdown.

**DRY-RUN** (hipotético, sin ejecutar)

- **Lecturas:** los seis documentos y directorios listados; `components` shacl, sparql y reasoner; las máquinas SCXML; `adapters/semantic`; `resources/kimun/vocab`. En wittgenstein, solo SHRDLU y ELIZA, en lectura.
- **Cambios previstos:** crear `docs/v2/drafts/bateria-lenguajes-formales.md` con una sección por formalismo y una tabla de orden final.
- **Dependencias:** nodos de las fases E y L del plan del grafo; el manifiesto de wittgenstein, que hay que confirmar.
- **Validaciones futuras:** `test -f docs/v2/drafts/bateria-lenguajes-formales.md` y `bb lint`.

**FUTURO** (lo decide un humano u otro nodo)

- Elegir el criterio de los tres niveles y el de coste para ordenar la batería.
- Elegir el oráculo de referencia por formalismo.
- Decidir si el caso mínimo va en el borrador o en un archivo separado.
- Redactar los casos mínimos, si se encarga a otro nodo.
- Confirmar qué es el "núcleo" y qué operación falta.
