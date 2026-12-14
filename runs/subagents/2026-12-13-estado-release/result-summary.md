# `docs/v2/05-estado.md`: la primera release ya está publicada

No commit. Un documento: `docs/v2/05-estado.md` (nota fechada nueva, +12 líneas).

## La contradicción que se corrige

La nota del **2026-11-16** de `05` afirma «kimun está en rearquitectura y **no hay release
publicada**». Hoy hay dos:

```
v2.0.0-alpha.2  Latest  publicado 2026-12-13T06:46:07Z  assets=6
v2.0.0-alpha.1          publicado 2026-12-12T22:57:06Z
```

## La nota (primera del archivo, estilo de las demás notas fechadas)

> **Nota 2026-12-13: la primera release está publicada.** `v2.0.0-alpha.2` salió el 2026-12-13
> (`gh release view v2.0.0-alpha.2`), con los cinco bundles por plataforma y sus pods;
> `v2.0.0-alpha.1` había salido el 2026-12-12 y quedó superada. Las dos salieron con el flujo de
> `.github/workflows/release.yml` (tag `v*` → matriz de pods → `bb lint`/`test`/`oracle` →
> aprobación del entorno `release` → `softprops`); desde el 2026-12-13 ese flujo corre además
> `python/tests`, paso que **alpha.2 no tuvo** porque se publicó antes. Así que la nota del
> 2026-11-16 que dice «no hay release publicada» queda como historia: el proyecto sigue en
> rearquitectura, pero ya entrega un bundle ejecutable, y el envoltorio Python (`18` §6,
> `python/kimun/`) viaja en ese árbol con su propio gate en CI.
>
> El `python/` que la nota del 2026-11-16 da por borrado es el adaptador viejo, no éste: el de
> hoy se escribió el 2026-12-13 y sólo habla con el CLI y con `serve`.

Dos precisiones que el texto evita:

- **no se atribuye a alpha.2 un gate que no tuvo**: el paso de `python/tests` se añadió al flujo
  hoy, y alpha.2 salió antes (`2026-12-13T06:46Z`);
- **`python/`** aparece en la nota del 2026-11-16 como borrado; el directorio de hoy es otra
  cosa (el envoltorio de `18 §6`), así que la nota lo dice en vez de dejar la trampa.

La nota del 2026-11-16 no se toca: es historia fechada y ahora tiene una nota posterior que la
sitúa.

## Validación

| check | result |
|---|---|
| `gh release view v2.0.0-alpha.2` | `published=2026-12-13T06:46:07Z`, `prerelease=false`, `assets=6` |
| `grep -rn "no hay release\|sin release" docs/v2/*.md README.md` | sólo la línea histórica del 2026-11-16 (ya anotada) |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| `deskops doctor --root .` | `Desk is healthy, with 2 alert(s)` |

Log: `validation.log`.
