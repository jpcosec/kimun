---
estado: vigente
posee: modelo físico del código: componentes, bases y projects
fuentes: [workspace.edn, deps.edn, components/*/deps.edn, bases/*/deps.edn, projects/*/deps.edn]
al: 2026-12-26
---

# 19 — Modelo Polylith del repo

> Cómo se organiza el código y cómo se agrega una pieza. Sigue la guía de Polylith
> (<https://polylith.gitbook.io/polylith>), sin nada encima: no hay capas ni anillos entre bricks
> (JP, 2026-12-23). Qué hay y quién usa a quién no se repite aquí: lo dice `poly`.

```sh
clojure -M:poly info              # bricks, projects y qué cambió desde el último punto estable
clojure -M:poly deps brick:rdf    # de quién depende un brick y quién depende de él
```

## Las piezas

- **Componente** (`components/<nombre>/`): código con un nombre que dice qué es: una parte del
  dominio, algo de infraestructura o la integración con un tercero. Se usa solo por su interface.
- **Interface:** `kimun.<nombre>.interface`, o `kimun.<nombre>.interface.<sub>` si tiene varias, nunca
  las dos formas. Son funciones que pasan a la implementación. Si dan ganas de partir la interface, lo
  que hay que partir es el componente.
  El grupo de funciones que un componente ofrece a una sesión (`{:name :catalog :fns}`) es su
  `interface.sdk`. `sdk` define y compone los grupos sin conocer ninguno, cada base nombra los suyos
  (hoy `kimun.service.sdk`; `test-sdk` tiene el de los tests de componentes) y `project-session` recibe el compuesto en la opción `:sdk`.
- **Base** (`bases/<nombre>/`): el puente a una API pública (`cli`, `service`, `http`, `mcp`), o la entrada de un proceso (`code-worker`, el que arranca
  `code eval`). Lee la
  entrada, delega en componentes y responde. Ningún componente la requiere. `service` requiere a `http` y
  `mcp`, los adaptadores que enciende y que reciben de él el SDK. `cli` es solo el cliente: no lleva
  componentes del dominio ni corre comandos.
- **Project** (`projects/<nombre>/deps.edn`): lo que se despliega. Es la lista de bricks que lleva,
  con `:local/root`, y no tiene código. Ahí se decide si algo va o no va, por ejemplo un lector de PDF.
  De `projects/cli` sale el jar del cliente (Babashka) y de `projects/service` el del servicio (JVM);
  `projects/kimun` los lleva todos y tiene los tests de todo el repo.
- **Development** (`:dev` y `:test` del `deps.edn` raíz): un REPL con todo el código,
  `development/src/dev/kimun.clj`.

Un componente no declara de qué otros componentes depende: eso lo lee `poly` del código. Sí declara
sus librerías, en su `deps.edn`. Los paquetes de datos de quien usa kimun (`pkg.edn`: ontologías,
lectores, vistas) no son bricks: los carga el componente `pkg` al correr.

## Cómo se agrega un brick

1. `clojure -M:poly create component name:<nombre>`, con su `src`, `test` y `deps.edn`. Sin
   `deps.edn`, `poly` no lo ve.
2. Sus librerías en ese `deps.edn` (las que solo usa el test, en el alias `:test`); la versión, en
   `versions.edn`.
3. Sumarlo a los projects que lo lleven y a `:dev`/`:test` del `deps.edn` raíz. Mientras se corra en
   Babashka, también a `:paths` de `bb.edn` (`bb lint` avisa si falta).
4. Validar: docstring en todo var público, tests, `poly check`, `bb lint` y `poly test`.

## Herramientas

- **`clojure -M:poly check`** verifica interfaces, ciclos y projects. CI lo corre con
  `scripts/check_poly.sh`, donde un aviso también falla.
- **`clojure -M:poly test`** corre solo los tests de lo que cambió desde el tag `stable-main` y de lo
  que depende de eso. CI mueve ese tag cuando `main` queda en verde: antes, `git fetch --tags --force`.
  Los tests corren desde el project `kimun`, en un proceso aparte (`workspace.edn`).
  Si `main` recibe otra versión de `.github/workflows/` mientras corre el CI de un commit anterior, GitHub
  puede rechazar el tag de ese commit (visto una vez, 2026-12-24, run 51619362017). Lo mueve el CI siguiente;
  si no viene otro, a mano: `git tag -f stable-main SHA && git push -f origin stable-main`.
- **`scripts/test_jvm.sh [FILTRO…]`** corre la suite completa en la JVM, repartida en procesos.
- **`bb test [FILTRO…]`** corre solo lo que corre en Babashka, el cliente y los scripts
  (`scripts/test_selection.clj` dice qué entra, por lo que cada test requiere).
- **`clojure -M:dev:test`** abre el REPL con todo el código.
- **`bb lint`** revisa lo que `poly` no cubre (`03`), entre otras cosas que un símbolo citado de otro
  brick sea de su interface; `bb arch`, lo de abajo; los dos corren en CI. `bb kondo`, clj-kondo.
- **`bb arch`** (`scripts/check_arch.clj`) verifica que kimun se lee a sí mismo sin ciclos y con cada
  archivo en su brick, y que ninguna interface define algo que nadie usa fuera de su brick. Las
  excepciones están en `scripts/arch_exceptions.edn`: las internas no crecen; las de consumidores de
  otro repo pueden crecer, con consumidor y razón. Un paquete que cambia su `:sha256` sube su
  `:version`. La base de la comparación es la merge-base con `origin/main`, o, si
  `HEAD` ya está ahí, el commit de `KIMUN_ARCH_BASE` (en CI, `main` antes del push) o el primer padre; mientras la base no tenga el archivo de excepciones, las listas actuales son el
  corte inicial. Sin git o sin historia, falla y dice con qué comando se arregla.

La receta de la máquina compartida está en `docs/operacion-agentes.md`.
