# task-sosten-minimo-certeza-y-consecuencia-de-un-cambio: informe del ejecutor

> El harness no dejó escribir este archivo al ejecutor. El coordinador lo guarda a partir de sus dos reportes finales (entrega y seguimiento), en resumen. Implementa el mínimo viable de `~/proyectos/SLDB_1/sldb/docs/spec/mecanismos/cambio-y-certeza.md`.

## Qué hace
- **`kimun.plugins.support`** (nuevo, puro).
  - **Apoyos:** los apoyos de un nodo son las anclas `at:` unidas a él por una proposición.
  - **Estados calculados, sin guardar:**
    - *firme*: todos los apoyos siguen igual;
    - *movido*: al menos uno sigue igual y al menos uno no;
    - *suelto*: ninguno sigue igual;
    - un nodo sin apoyos no tiene certeza y no aparece.
  - **Consecuencias:** un BFS en los dos sentidos sobre las proposiciones sin extremo `at:`, sin repetir nodos.
  - **Zona:** la cuenta de estados por consulta.
- **Detección contra la huella guardada** (decisión del coordinador, opción b). Quien guarda la huella del archivo es git. Cada ancla se compara contra el commit de `.kimun/seen.edn` o, si no existe, contra HEAD, igual que `declare anchors`:
  - no se encuentra hoy → missing;
  - está y es igual al commit → resolved;
  - está pero difiere del commit → changed.
- **Revisar:** `(reanchor! {:node :at :reason :to? :old?})` declara una proposición nueva firmada `^{:by :at :reason :replaces}`. La vieja no se toca: queda dicha, con ese hecho encima, y una proposición reemplazada ya no apoya. Un ancla re-anclada que todavía difiere del commit visto queda *pendiente de marcar como visto*; `kimun stores seen` (o un commit, si no hay store) la deja firme.
- **SDK:**
  - operaciones `certainty`, `consequences` y `reanchor!`;
  - `view-data` agrega la certeza por nodo y la cuenta en `:looked`;
  - `declare-add!` acepta `:reason` y `:replaces`.
- **Bridge:** `GET /api/certainty`, `GET /api/consequences` y `POST /api/reanchor`.
- **Web:**
  - el borde del nodo indica su certeza;
  - la línea «Miré» suma «N firmes, M movidos, K sueltos»;
  - el inspector tiene una sección Sostén con estado, apoyos, consecuencias y la marca de pendiente;
  - en DocumentView, «Anclar de nuevo» abre `ReanchorDialog`, donde se elige un bloque y se escribe un motivo obligatorio.

## Validación
- `bb lint`: ok, 139 archivos.
- Pruebas dirigidas (support, views, sexpr-sdk): 24 tests, 241 aserciones.
- Las mismas junto con 21 namespaces más: 161 tests, 1690 aserciones, 0 fallas.
- bridge: 20. vitest: 168. build: ok. e2e: 13, incluida `support.spec.js`. Esa e2e edita el párrafo y muestra *suelto*; al re-anclar con motivo queda *pendiente*; después de un commit queda *firme*.
- Mutaciones detectadas:
  - ronda 1: consecuencias de un solo salto, sin `standing`, movido colapsado en suelto;
  - ronda 2: sin comparación, sin marca de pendiente, siempre HEAD.

## Desvíos (aceptados por el coordinador)
1. `:replaces` en los metadatos, para que la proposición vieja deje de apoyar sin borrarse.
2. `reanchor!` acepta `:old`, para que DocumentView reemplace la fila que se está revisando.
3. Sostén lee las declaraciones tal como están escritas: el kernel no guarda `:reason` ni `:replaces` en la base viva.
4. Las anclas que vienen de `type-of` no se pueden re-anclar (`support/unsupported-node`).
5. «Miré» muestra la cuenta aunque sea 0/0/0.

## Límites
- Re-anclar al mismo bloque editado produce la misma ref, así que la e2e usa la sección que lo contiene.
- Sin git no hay comparación.
- `reanchor-form` escribe el nombre corto de la relación: falla si el archivo la importa con un alias.
