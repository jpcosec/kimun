---
sldb:
  by: agent
  at: '2026-12-17T14:13:17Z'
  authority: generated
  via: create_document
# unclear | suggestion | alert
kind: suggestion
# e.g., other_repo
sender_project: specir
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-17T11:13:14'
# open: the note is deleted on ack, never closed
status: open
# project identity that acknowledged the note
# ISO 8601 timestamp, set when acknowledged
# why the note was acknowledged; empty when no reason was given
ack_reason: ''
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Hydra como estándar para describir APIs en todos nuestros sistemas

_Describe the incoming message with enough evidence to triage._

Decisión de JP, 2026-12-17: Hydra es el vocabulario estándar para describir las APIs en todos nuestros sistemas.

Qué es: Hydra Core (http://www.w3.org/ns/hydra/core) describe una API HTTP en RDF: hydra:ApiDocumentation, hydra:Class, hydra:supportedOperation, hydra:Operation con hydra:method, hydra:expects, hydra:returns, y hydra:Collection para listas. Como ya son ternas, calza directo con (R A B). Un cliente genérico puede leer la documentación y descubrir las operaciones.

Qué no es: no es una recomendación del W3C, es un borrador de un Community Group. Describe HTTP: no cubre CLI ni MCP. OpenAPI no se bota: donde un framework lo genera desde el código, es la fuente que se lee.

Lo que le toca a kimun, que es de donde lo toman los demás:
1. Compilarlo a resources/kimun/vocab y agregar su fila en docs/v2/17-estandares.md, que hoy no tiene ningún estándar de API.
2. Ojo con el compilador. Probado con kimun vocab compile sobre core.jsonld pasado a Turtle: salen 25 relaciones y faltan las centrales (expects, returns, supportedOperation, supportedProperty, apiDocumentation). Causa: Hydra las tipa como hydra:Link o hydra:TemplatedLink, que son subclases de rdf:Property, y el compilador solo emite lo tipado directamente como propiedad. Agregando rdf:type rdf:Property a esas 17, salen 42 relaciones con las cinco incluidas. Lo correcto parece ser que el compilador siga rdfs:subClassOf hasta rdf:Property.
3. También reporta perdidos rdfs:domain, rdfs:range y schema:domainIncludes; hay que ver si importan.
4. El W3C solo publica core.jsonld en esa dirección (pedir text/turtle da 406) y vocab compile lee Turtle o RDF/XML, así que la fuente hay que convertirla.
5. Después, que kimun serve publique su propia API con Hydra.
