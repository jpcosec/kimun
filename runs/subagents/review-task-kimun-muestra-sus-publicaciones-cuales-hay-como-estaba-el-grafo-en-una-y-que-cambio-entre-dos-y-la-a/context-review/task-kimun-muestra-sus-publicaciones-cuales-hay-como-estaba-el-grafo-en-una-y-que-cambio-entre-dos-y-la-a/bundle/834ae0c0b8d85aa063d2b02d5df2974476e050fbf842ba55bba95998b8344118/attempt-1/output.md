## REFORMULACION
- **Propósito:** que kimun permita leer sus publicaciones (nodos B1 mínimo, B2 y B3 del plan), porque hoy «publicación» no existe en CLI ni SDK y no hay diff entre dos.
- **Resultado:** listar publicaciones (orden, lote, commit que vio, cuándo); consultar proposiciones y fuentes tal como estaban en una publicación; y diferencia entre dos publicaciones con el archivo causante. La ayuda de primer nivel nombra «publicación». Tests de database y CLI en verde. Sobre el proyecto de ejemplo de armar.sh, los comandos responden las preguntas 3, 4, 5 y la parte de 12.
- **Repo:** kimun.
- **Límites:** dentro, components/database (lectura as-of e history por lote), comando CLI con su forma SDK, ayuda, catálogo SDK, docs/v2/06-superficies-y-cli.md y tests. Fuera, with y what-if, validar reglas en publicaciones pasadas, conservar historia al rehacer la base, atributos de sentido o verdad, y migrar d-q o graph-query.
- **Nota:** no es un paquete ejecutable. Agrupa B1–B3 del plan, pero su validación se plantea como una unidad.

## AMBIGUEDADES
1. «si armar.sh no publica una por revisión o la base no las conserva, arreglar la causa y decirlo». No se dice hasta dónde llega la corrección, y eso se sale del alcance de «Dentro».
2. «exportar lo que haga falta en la interface». No se identifica qué interface.
3. «un comando de CLI y su forma en el SDK». No hay nombre del comando ni forma definida.
4. «prefijo del commit que vio (:pub/head)». No hay longitud mínima del prefijo ni regla si es ambiguo.
5. «qué afirmaciones y qué respaldos aparecieron y desaparecieron». «Respaldos» no se asocia explícitamente con fuentes o anchorings. Tampoco hay forma de mostrar un cambio de atributo en una misma proposición.
6. «la parte de 12 que pregunta desde cuándo y en qué se apoyaba». La parte no está delimitada en el input.
7. «pegar comando y salida en el informe». No se indica dónde ni con qué nombre se escribe el informe.

## DRY-RUN (hipotético, sin ejecutar)
- **Lecturas:** runs/agente-nuevo/2026-12-28-linea-base.md; preguntas.md (3, 4, 5, 6, 12) y resultado-base.md; diseno-grafo-publicado-crab.md §4 B1–B3 y §8.5; core.cljc (head, publish!, :pub/batch, :pub/head); components/graph-store; armar.sh; registro de ayuda y catálogo SDK.
- **Cambios previstos:** primero tests (database: orden, as-of, diff igual a la diferencia de conjuntos; CLI: proyecto temporal con tres publicaciones). Después, funciones as-of e history por lote, comando CLI y su forma SDK, entrada de ayuda y de catálogo, y sección en docs/v2/06.
- **Dependencias:** armar.sh debe producir tres publicaciones y la base debe conservarlas. Si no, la causa se corrige antes.
- **Validaciones futuras:** `scripts/test_jvm.sh kimun.database kimun.graph-store kimun.command kimun.cli kimun.errors kimun.sdk`; `bb lint`; ejecutar los comandos nuevos sobre el proyecto de ejemplo y pegar la salida.

## FUTURO
- Un ejecutor implementa el cambio y produce el informe con comandos y salidas.
- Un humano decide el nombre del comando y su forma SDK, la longitud del prefijo y la presentación de cambios de atributo.
- Un humano decide si corregir armar.sh entra en esta tarea o en otra.
