---
estado: vigente
posee: mapa de fuentes y principios de trabajo de la documentación
fuentes: [bitacora.md (2026-12-21)]
al: 2026-12-21
---

# Docs

## Dónde mirar

- `docs/v2/README.md`: tabla de autoridad, orden de lectura e índice de la dirección vigente.
  **Empieza ahí.**
- `docs/v2/05-estado.md`: estado y decisiones.
- `docs/operacion-agentes.md`: cómo se trabaja (máquina, ejecutores, desk, validación y cierre).
- `bitacora.md` (raíz): análisis, cambios y planificación en curso.
- `docs/guia-wiki.md`: cómo declarar una wiki en Markdown y preguntar qué se contradice.
- `docs/faq.md`: alcance y cómo leer «desk» aquí.

## Fuente única: el qué

Kimun está en etapa experimental: los hechos mutan. Estos principios no dicen cuántos bricks hay ni
qué está implementado: dicen **dónde se mira** para saberlo. El cómo (deskops, sldb, specIR) ya existe.

### Una sola fuente de verdad por hecho

**Solo hay una fuente de verdad, y se busca desde lo más cercano a la realidad hacia lo más
abstracto**: código > test > manifiesto > declaración > doc normativo > borrador > prosa. La fuente
de un hecho es el artefacto más cercano a la realidad que puede comprobarlo. **Si algo está dicho en
dos lugares, uno de los dos sobra: el otro lo referencia y no lo repite.** Lo que se deriva se
genera o se enlaza, nunca se copia.

| Clase de hecho | Fuente única (hoy) | Derivados |
|---|---|---|
| Estructura física: qué bricks hay y quién usa a quién | el código, leído por `poly` (`clojure -M:poly info`, `deps`) | tablas de componentes, conteos |
| Qué bricks lleva cada artefacto | `projects/*/deps.edn` | el jar, los classpaths |
| Librerías de cada brick | su `deps.edn`; la versión, `versions.edn` | — |
| Reglas ejecutables (las decisiones que se hacen cumplir) | `poly check`, `scripts/check_code.clj`, `bb arch`, `bb kondo`, tests | listas de reglas en docs: se citan por id, no se copian |
| Estado de lo implementado | tests y gates (`bb test`, `bb lint`, `bb arch`, `poly check`) y git | «qué hay hoy»: se enlaza al comando que lo reproduce |
| Trabajo pendiente | `desk/` (`deskops list tasks`, drawer) | backlogs en docs |
| Principios y palabras del dueño | `docs/v2/principios.md`, `00-nucleo.md`, `drafts/sesion-*.md` (citas textuales) | resúmenes |
| Contratos de superficie (CLI, envelope, consumidores) | `docs/v2/` `02`, `04`, `06`, `13`, `18` | `tests/promises.md` enlaza promesa → test |
| Diseño no decidido | `docs/v2/drafts/` (no autoritativo por definición) | — |
| Análisis, cambios y planificación en curso | `bitacora.md` | — |
| Evidencia (salidas y análisis con fecha) | `runs/` | — |

Cuando un hecho cambia de dueño (por ejemplo, un `deps.edn` pasa a ser una proyección de una
declaración), solo cambia la columna «fuente única» de esta tabla.

### Principios de trabajo

1. **Una sola fuente de verdad por hecho**, la más cercana a la realidad que lo pueda comprobar.
2. **Referenciar, no repetir.** Si un hecho está dicho en dos lugares, se deja en la fuente y el otro
   lugar lo enlaza; un doc no repite lo que ya dice un manifiesto, un test o el desk.
3. **Cifras, listas y estados no se escriben a mano**: se omiten, o se anotan con el comando que las
   reproduce y la fecha (`ls components | wc -l`, al 2026-12-21).
4. **Todo doc declara su estado** en sus primeras líneas (cabecera de abajo): `vigente`, `borrador`
   o `generado`. Un `borrador` no se cita como autoridad.
5. **Lo transitorio va a la bitácora**: análisis, cambios y planes. Los docs guardan lo que dura.
6. **Prueba de mutación:** «si cambia X, ¿cuántos lugares toco?». La respuesta debe ser uno.
7. **Aquí no hay histórico ni legacy.** Lo que deja de ser verdad se borra: persiste en git y se
   referencia por commit. Si sigue en el repo es ruido, porque quien lee no sabe si vale.
8. **Una puerta de entrada por intención:** quien llega elige por lo que va a hacer.

### Dónde va un hecho nuevo

- ¿Una máquina puede comprobarlo? → código, manifiesto o test; el doc lo enlaza.
- ¿Lo decidió el dueño? → `principios.md` o `00-nucleo.md`, con fecha y cita textual.
- ¿Es diseño sin decidir? → `docs/v2/drafts/`.
- ¿Es trabajo por hacer? → desk.
- ¿Es análisis, cambio o plan en curso? → `bitacora.md`.
- ¿Es evidencia? → `runs/`.

### Cabecera de un doc

```yaml
---
estado: vigente | borrador | generado
posee: <clase de hecho de la tabla>
fuentes: [<rutas o comandos de los que se deriva>]   # obligatorio si estado = generado
al: <fecha en que se comprobó el estado>
---
```

Kimun ya lee frontmatter (`docs/v2/04-superficie-markdown.md`): con esta cabecera, la tabla de
autoridad de `docs/v2/README.md` puede pasar a ser una consulta sobre los propios documentos en
lugar de una tabla escrita a mano. Mientras eso no exista, ese README mantiene la tabla, con la
columna `estado`.
