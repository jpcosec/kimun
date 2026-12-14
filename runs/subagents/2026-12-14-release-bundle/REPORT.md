# El bundle linux-amd64 se construye, arranca sin `bb` y es determinista

Corte del 2026-12-14. Verificación real de la instalación local que afirman README y `08`:
`bb release --local-bb --platforms linux-amd64 --out /tmp/dist-kimun` (exit 0, 27,9 MB,
`SHA256SUMS`), descomprimido en `/tmp`:

- `MANIFEST.edn` registra `:pod {:bin "pod-kimun-treesitter" :sha256 "65ec9f2e…"
  :origin :local-build :pinned false :smoked true}`.
- Con `PATH=/usr/bin:/bin` (sin `bb`), `bin/kimun --version` responde el envelope de kimun
  (`2.0.0-alpha.1`, bb `1.13.219`, git `f377f199`).
- En un proyecto temporal con `(at "docs/spec.md" ["Spec" "Cache"])`, el `declare anchors` del
  bundle resuelve el ancla (`:files 1, :anchors 1, :opened 1, :by-status {:resolved 1}`): el pod
  empaquetado lee Markdown.
- Dos corridas de `bb release --local-bb` dan el tar.gz con el mismo sha256
  `72415d96439c37b6463b7d2a376fc723735d8d2f997bf9dc45af71295365b3b5`.

También se probó `--without-pod`: el bundle (sha256 `a437dc3c…`) declara `:pod nil` en
`MANIFEST.edn`, su `lib/` no lleva pod, y `declare anchors` sobre Markdown falla con
`markdown/parser-unavailable` (exit 5), como dice `08 §4`.

## Validación

- `bundle.txt`: salidas de release, MANIFEST, launcher sin bb, ancla con el pod, los dos sha256 iguales y el bundle `--without-pod`. Sin cambios de código.
