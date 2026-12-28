## REFORMULACION
- **Propósito:** que kimun tenga un comando que corra la batería de lenguajes formales y muestre, por formalismo y nivel, si el grafo representa, conserva el significado y ejecuta igual.
- **Resultado:** una tabla de diez formalismos por nivel, con estado (passed, failed, cantTell, inapplicable, untested) y razón. En este corte, RDF y SKOS en niveles 1-2 y SPARQL en nivel 3 solo sobre lo que Datalog admite. Los demás salen untested con su razón y el nodo del plan que falta. Un passed exige ejecución real contra el oráculo (rdflib, owlrl, pyoxigraph).
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** no implementar SHACL ni OWL en el motor, no instalar oráculos nuevos, no registrar resultados en la base, no casos para los otros siete formalismos.

## AMBIGUEDADES
1. «sale como delegado»: «delegado» no está en la lista de estados (passed, failed, cantTell, inapplicable, untested). Para representarlo hay que inventar un estado o asignarle uno existente.
2. «el comando y su forma en el SDK»: no se nombra el comando ni se fija su firma.
3. «salen failed o untested con la operación que falta»: no hay criterio para elegir entre failed y untested.
4. «un control negativo por nivel (un caso que debe fallar y falla)»: no se indica qué caso sirve de control ni cómo construirlo para cada nivel.
5. «ida y vuelta isomorfa según rdflib»: no se define la comparación de isomorfismo ni el criterio de «conserva el significado» para SKOS nivel 2.
6. «scripts/test_jvm.sh kimun.cli … kimun.service»: la lista no incluye namespaces de adaptadores ni de los casos con oráculo, que deben ejecutarse. No se dice cómo se validan.
7. El bundle menciona rituales del Board, pills y átomos ligados, pero el input solo trae el TaskDoc, con `pills: []` y `atoms: []`.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc; `docs/v2/drafts/bateria-lenguajes-formales.md` (§2, §3, §4.1-4.3, §5, §7); `runs/agente-nuevo/2026-12-28-segunda-corrida.md`; `components/rdf`, `vocabulary` (compiler, :lost), `sparql`, `graph-query`, `export-rdf`, `export-rdf-check`; `adapters/semantic`; `docs/v2/17-estandares.md`.
- **Cambios previstos:** tests primero, por caso y nivel, con control negativo; casos mínimos de RDF (§4.1), SKOS (§4.2) y SPARQL (§4.3) en un directorio; comando y forma SDK; entrada en la ayuda, retirando «not yet»; actualizar `docs/v2/06-superficies-y-cli.md`; tabla de diez formalismos.
- **Dependencias:** rdflib, owlrl y pyoxigraph ya presentes en `adapters/semantic`; razones y nodos faltantes tomados de §3 y §5 del borrador.
- **Validaciones futuras:** `scripts/test_jvm.sh` con los namespaces listados; `bb lint`; comprobar que ninguna fila passed proviene de una corrida sin oráculo.

## FUTURO
- JP decide dónde viven los casos (el TaskDoc lo deja abierto).
- Decisión humana sobre el nombre definitivo del comando y su forma SDK (ver ambigüedad 2).
- Otro nodo del plan debe cubrir SHACL, OWL, SCXML, Prolog, ELIZA, Lisp y SHRDLU.
- Registro de resultados en la base y cruce con la capa G: fuera de este nodo, a cargo de otro.
