# REFORMULACION

- **Propósito:** renombrar tres bricks para que su nombre describa lo que hacen: `base` pasa a `kernel` (choca con el término base de Polylith), `projection` pasa a `versioned-write` (escribe archivos con versión, candado y mezcla; no es el modelo de un documento) y `query` pasa a `datom-mapping` (traduce el grafo a datos de Datomic).
- **Resultado:** sin cambios de comportamiento. No quedan menciones a los nombres viejos como brick en código ni en docs vigentes, y `poly check`, `bb lint`, `bb arch` y la suite completa están en verde.
- **Repo:** kimun (`/home/jp/proyectos/kimun`).
- **Límites:** dentro, los directorios, namespaces, deps y projects de los tres componentes, más sus menciones en código, scripts, declaraciones y docs. Fuera, funciones, formatos guardados, comandos, `def-projection`, el vocabulario de proyecciones, otros bricks, runs, desk y drafts.

# AMBIGUEDADES

1. "Dentro: directorios, namespaces, deps y projects de esos tres componentes". No se indica qué archivos o projects son. Obligaría a inventar la lista de projects afectados.
2. "toda mención en código, scripts, declaraciones y docs vigentes". "Vigentes" no define si entran el historial, la auditoría del 2026-12-25 ni `docs/v2/19-polylith.md`, que figura como referencia. Obligaría a inventar un criterio de vigencia.
3. "Revisar a mano las menciones sueltas en docs y docstrings" y "reemplaza solo nombres completos". No se define cómo distinguir `projection` como brick de `projection` como palabra común, ni dónde está el límite de un nombre completo. Obligaría a decidir caso por caso.
4. Validation pide "scripts/check_poly.sh" y Done When pide "poly check". No se sabe si son el mismo gate. Obligaría a elegir uno.
5. "la suite completa en verde" frente a Validation, que solo lista "scripts/test_jvm.sh". No se define qué abarca la suite completa.
6. "formatos guardados" queda fuera, pero no se dice si los namespaces persistidos en datos o en referencias cuentan como menciones a reemplazar. Obligaría a inventar la frontera.

# DRY-RUN

- **Lecturas:** listar directorios, namespaces, deps y projects de `base`, `projection` y `query`. Buscar los nombres completos en código, scripts, declaraciones y docs. Leer `docs/v2/19-polylith.md`.
- **Cambios previstos:** un script que mueva los directorios con `git mv` y reemplace namespace, ruta y dependencia. Después, revisión manual de docs y docstrings. Por último, comprobar que el diff contiene solo cambios de nombre.
- **Dependencias:** el script depende de la lista exacta de ocurrencias. La revisión manual depende del criterio de vigencia (ambigüedad 2). Las validaciones dependen de que `bb` y los scripts existan en el repo.
- **Validaciones futuras:** `scripts/test_jvm.sh`, `bb lint`, `bb arch`, `scripts/check_poly.sh`, `poly check`, la suite completa y una búsqueda final de los nombres viejos.

# FUTURO

- Un humano decide si los formatos guardados con nombres viejos se migran o se mantienen (ambigüedad 6).
- Un humano fija el criterio de vigencia de docs e historial (ambigüedades 2 y 3).
- Un humano define qué es la suite completa y si `check_poly.sh` y `poly check` son el mismo gate (ambigüedades 4 y 5).
- Un ejecutor futuro aplica el script, la revisión manual y las validaciones, y hace el commit según las convenciones del repo.
