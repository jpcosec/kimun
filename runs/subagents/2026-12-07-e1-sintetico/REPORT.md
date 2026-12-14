# E1 sobre un desk sintético (2026-12-07)

Reemplaza la corrida del mismo día que leyó el desk real de deskops (regla: `docs/v2/03` §5, datos sintéticos y nunca archivos de trabajo). Sin volcados.

## 1. Cómo se genera el corpus

`scripts/deskops_synthetic_desk.py` crea en `/dev/shm` un repo temporal, con `HOME` aislado. El paquete deskops se copia con `git archive HEAD deskops`, para que `deskops init` no enlace el `.sldb` real: el test verifica `links: []`.

Los documentos los escribe la propia librería:
- con sus verbos: `init`, `add pill|atom|task|materialization|repository|role|runtime-profile|inbox-note`, `atoms crossroad`, `edit task`, `message send`, `review record` y `review dispose`;
- donde no hay verbo, con sldb sobre los modelos reales: RunDoc y ViewDoc con `sldb docs create`/`render`, y el tag que el validador de ReviewDoc quita, con `sldb docs replace`.

Casos borde incluidos:
- referencia a un documento que no existe;
- campo opcional ausente;
- frontmatter multilínea con una línea en blanco;
- tag que el validador normaliza;
- archivo fuera de las listas de `store.yaml`;
- RelationDoc;
- tarea con `depends_on`, `atoms` y `references`.

## 2. Resultado

- **Por clase:** los 24 modelos coinciden en clase, identidad y tipo. Pill, Run y RuntimeProfile tienen cada uno un archivo de más en kimun, que está fuera de las listas de `store.yaml`: kimun lee por glob.
- **Por arista:**
  - coinciden enteras: `composes`, `contains`, `has_section` (22 clases), `current_node`, `atoms`, `supersedes`, las de ciclo de vida, `relation_type`, `subject` y los `tagged_as` propios;
  - `depends_on`, sldb/kimun 2/3;
  - `references`, 1/3;
  - `task_id` y `role_id`, 0/2;
  - `tagged_as` de ReviewDoc, 1/2.

## 3. Diferencias por categoría

38 en total:
- 23 fuera de perfil;
- 11 artefactos de sldb;
- 4 huecos de lector;
- 0 bugs de kimun;
- 0 sin explicar.

## 4. Hueco de lector

El Board lista los rituales por ruta (`desk/rituals/phase.md`), pero el id del documento es `ritual-phase`. `board.clj` reduce la ruta a `phase`, así que la proposición no nombra al ritual. Resolver una ruta al id del documento es parte de portar el código de deskops (E4); hasta entonces queda clasificado como `edge_target_by_file_stem`.

## Tests

- `tests/test_deskops_compare.py`: 27 pasan.
- `kimun.deskops-readers-test`: 1 test, 34 aserciones, 0 fallas.
