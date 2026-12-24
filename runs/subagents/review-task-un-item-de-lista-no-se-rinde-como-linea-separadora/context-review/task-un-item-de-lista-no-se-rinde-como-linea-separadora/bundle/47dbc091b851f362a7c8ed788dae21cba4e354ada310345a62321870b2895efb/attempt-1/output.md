**REFORMULACION**
- **Propósito:** que un ítem de lista cuyo primer bloque son guiones o una línea separadora (por ejemplo `- --`) no se lea después como línea separadora.
- **Resultado:** en `render-item`, si el marcador y la primera línea juntos se clasifican como separadora, el texto se escapa y la separadora se escribe como `***`. Los casos fijos de `roundtrip_test` (simples y anidados) y la semilla 1798085140795 pasan la ida y vuelta.
- **Repo:** kimun, rama `fix/item-separador`, `components/markdown`.
- **Límites:** no se toca el parser ni el resto del formato canónico. El cierre exige tests y commit.

**AMBIGUEDADES**
1. «si marcador y primera línea juntos se clasifican como separadora»: no define el clasificador ni la regla. Obligaría a inventar la detección.
2. «el texto se escapa»: no dice qué escape aplicar. Obligaría a inventar la sintaxis.
3. «la suite falla a veces» y la semilla 1798085140795: no dan causa ni pasos de reproducción. Obligaría a suponer el origen del fallo intermitente.
4. «Casos fijos, simples y anidados»: no enumera los casos. Obligaría a inventarlos.
5. «desk/inbox/20261224-011054-alert-render-de-markdown-…md»: la nota referenciada no viene en el input. Obligaría a suponer su contenido.
6. «ON=bb scripts/test_jvm.sh»: no explica qué cambia `ON`. Obligaría a suponer el efecto.
7. «files: []» con «render-item» y «roundtrip_test»: no dan rutas de archivo. Obligaría a buscarlas.

**DRY-RUN** (hipotético, sin ejecutar)
- **Lecturas:** el TaskDoc; la nota de inbox (no provista); el código de `components/markdown` con `render-item` y `roundtrip_test`.
- **Cambios previstos:** en `render-item`, detectar marcador más primera línea como separadora; en ese caso, escapar el texto y emitir `***`; añadir casos fijos simples y anidados y la semilla 1798085140795 en `roundtrip_test`.
- **Dependencias:** rama `fix/item-separador`; parser sin cambios.
- **Validaciones futuras:** `clojure -M:poly check`; `bb lint`; `scripts/test_jvm.sh kimun.markdown`; `ON=bb scripts/test_jvm.sh kimun.markdown`; después, commit.

**FUTURO**
- Un humano o un nodo de diseño debe fijar la regla exacta de detección y de escape.
- Un humano debe confirmar que la nota de inbox describe este mismo fallo.
- Un humano debe decidir qué cubre la variante `ON=bb`.
- Un ejecutor futuro produce los resultados de tests y el commit.
