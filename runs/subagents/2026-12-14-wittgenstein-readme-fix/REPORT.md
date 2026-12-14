# `wittgenstein_manifest_test`: la aserción del README sigue a alpha.2

Corte del 2026-12-14, sobre `c88f25fa` (ahead 1 de `origin/main`). La suite completa fallaba en
`exclusions-and-markdown-doc-match-manifest` (`test/kimun/wittgenstein_manifest_test.cljc:95`)
porque exigía el texto «no published release» del README, que ya no es cierto: `v2.0.0-alpha.2`
se publicó el 2026-12-13 (`8e290bad`, `05-estado.md`).

La aserción se cambió por las dos frases vigentes del README:
«still being re-architected» y «v2.0.0-alpha.2» (Status e Install). El cambio está en
`c88f25fa` (aún sin subir) y este commit añade la evidencia.

## Diff

```
-    (is (str/includes? readme "no published release"))
+    ;; 2026-12-14: alpha.2 is published while the re-architecture continues
+    (is (str/includes? readme "still being re-architected"))
+    (is (str/includes? readme "v2.0.0-alpha.2"))
```

## Validación

- RAM: 14 GiB disponibles (> 3 GiB).
- `flock /tmp/kimun-bb.lock env KIMUN_POD=… bb test kimun.wittgenstein-manifest-test` →
  **4 tests, 746 assertions, 0 failures, 0 errors** (1 namespace, 47 ms).
