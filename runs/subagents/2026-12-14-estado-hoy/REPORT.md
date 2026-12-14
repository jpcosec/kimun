# `05-estado` §1 decía que hoy hay un store; ya no

Corte del 2026-12-14. `docs/v2/05-estado.md` §1 «Qué hay hoy» describía el motor de versionado
content-addressed: kernel formato 4, pool S/M/G, Merkle por ruta, revisiones inmutables,
`docs`/`models`/`find`/`edges`/`graph`/`semantic` y diagnósticos del store. Ese store se retiró el
2026-12-02. §1 se reescribió con la arquitectura de hoy (sin store): núcleo de proposiciones,
anclaje y lenguajes (tree-sitter, Web Annotation), proyecciones/modelos, declaraciones y
sesión, RDF/estándares y paquetes, acción y SCXML, caras (CLI/HTTP/MCP/Code Mode), monitoreo
con git, inclusión/empaquetado, y lo no implementado (S4/S5, G, embeddings, C2, Node).

§2 «Medidas» conserva las cifras del store real, ahora marcadas como históricas; la de la
suite quedó al día en el corte anterior. La nota de cabecera dice que §1 y esa cifra están al
día y el resto conserva el texto del 2026-10-09.

## Validación

- `check_estado.py` + `diff.txt`: los 17 módulos nombrados (`kernel.*`, `lib.*`, `ops.*`,
  `face.*`) existen bajo `src/kimun/`; §1 ya no contiene «formato 4», «pool de nodos»,
  «Merkle» ni «revisiones inmutables»; 0 fallos.
