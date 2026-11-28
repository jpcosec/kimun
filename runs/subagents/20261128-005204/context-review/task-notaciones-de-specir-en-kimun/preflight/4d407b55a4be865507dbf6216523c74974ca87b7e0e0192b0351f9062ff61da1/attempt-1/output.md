## REFORMULACION

Encargo: portar a kimun el sistema de notaciones de spec2viz. Resultado esperado: resolver una vista (salida de view-data) más una notación al JSON de `notation-contract.md` §11 (`spec, title, diagram_type, notation, level, layout, nodes…, links…, fragments, skipped`); portar las notaciones builtin a `resources/kimun/notations/*.edn`, añadir mindmap y hierarchy, crear `kimun.plugins.notation`, extender `sexpr_sdk` con `(notations)` y `(render-view spec-o-vista notacion)`, permitir `kimun/notations/*.edn`, y exponer `GET /api/notations` y `POST /api/view` con `notation`. Repo: `/home/jp/proyectos/kimun`; fuentes en `/home/jp/proyectos/SLDB_1/spec2viz`. Fuera de alcance: el dibujo en la web.

## AMBIGUEDADES

1. «las ocho notaciones builtin»: el Rationale enumera siete (`statechart, uml-class, componentes, actividad, secuencia, despliegue, matriz`); habría que inventar la octava.
2. «component para el resto» frente a «componentes»: no fija el id canónico; habría que inventar el valor de `notation`.
3. «unidos por ' and '»: no define precedencia ni paréntesis; habría que inventar la gramática.
4. «comparando tambien ancestros por puntos de la relacion»: no explica el algoritmo; habría que inventarlo.
5. «relacion sin link va a skipped»: no da la forma de cada entrada `skipped`; habría que inventarla si §11 no la fija.
6. «carga opcional de notaciones del proyecto en kimun/notations/*.edn»: no indica precedencia ni sobrescritura sobre las builtin; habría que inventarla.
7. «(render-view spec-o-vista notacion)»: no dice cómo distinguir spec de vista; habría que inventarlo.
8. «POST /api/view acepta notation»: no define cuerpo ni respuesta; habría que inventarlos.
9. «hierarchy para {:hierarchy ..}»: no define cómo detectar esa forma; habría que inventarlo.

## DRY-RUN

Un ejecutor leería la tarea, `notation-contract.md` §4/§5/§6/§11, los YAML de `spec2viz/notations` y `palettes/default.yml`, y el `view-data`, `sexpr_sdk` y bridge actuales. Cambios previstos: EDN portados, namespace `notation`, gramática `where`, casado de glifos/links, defaults, tests y endpoints. Dependencias: `task-vistas-como-query-con-jerarquia`, contrato y YAML disponibles, pod treesitter para los comandos `bb`. Validaciones futuras: `bb lint`, `notation-test`, `views-test` y pytest del bridge. Sin ejecutar nada.

## FUTURO

El nodo predecesor debe entregar la forma de `view-data`; un humano decide fidelidad del port y nombres canónicos; otra tarea realiza el dibujo web; el contrato §11 concreta `skipped` y `fragments` si el input no basta.
