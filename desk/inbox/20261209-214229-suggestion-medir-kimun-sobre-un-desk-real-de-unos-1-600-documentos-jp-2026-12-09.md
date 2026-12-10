---
sldb:
  by: agent
  at: '2026-12-10T02:18:34Z'
  authority: generated
  via: save_document_payload
# unclear | suggestion
kind: suggestion
# e.g., other_repo
sender_project: deskops
# e.g., target_repo
target_project: kimun
# ISO 8601 timestamp
created_at: '2026-12-09T21:42:29'
# open | closed
status: closed
# project identity that acknowledged the note
acknowledged_by: kimun
# ISO 8601 timestamp, set when acknowledged
acknowledged_at: '2026-12-09T23:18:34'
# why the note was acknowledged; empty when no reason was given
ack_reason: 'Medido el 2026-12-09 (carga 1-3): kimun lee el desk de deskops tal cual
  (29.951 proposiciones, 0 errores). Tibio: declare read 0,63 s, consulta 0,59 s (sldb:
  0,3-0,4 s). Escala lineal (4,5x con 6,6x documentos). La medición destapó y se arreglaron
  dos fallas del resident (db518314, de47a997). Tabla en runs/subagents/2026-12-09-desk-deskops-escala/REPORT.md'
# conversation thread/message the note came from, e.g. #hilo/1234
---

# Medir kimun sobre un desk real de unos 1.600 documentos (JP, 2026-12-09)

_Describe the incoming message with enough evidence to triage._

Pedido de la sesión coordinadora de SLDB_1, aprobado por JP el 2026-12-09: descongelar kimun solo para medir si aguanta un desk real del tamaño de los de SLDB_1. Es solo una medición: no abre tareas nuevas de migración (E2-E4 siguen congeladas).
Qué medir: los mismos pasos de scripts/bench/desk_budget.py (cold_local, resident_first, resident_warm, query_warm, edit_read, edit_query), pero sobre el desk de deskops (origin/main de jpcosec/deskops, unos 1.600 documentos entre desk/ y .sldb/) en vez del desk propio de kimun (328 archivos). El desk se saca con git archive a un mktemp -d bajo /dev/shm: nunca sobre el checkout de trabajo de deskops, y nada de lo medido se escribe de vuelta.
Qué entregar: una tabla con los seis pasos en los dos desks (328 y ~1.600), la carga de la máquina en el momento, y si kimun escala lineal o peor con el número de documentos. Si kimun no puede leer el desk de deskops tal cual (falta kimun.include.edn u otra declaración), anotar qué falta y detenerse: no improvisar la declaración.
Para comparar: sldb con el residente arma el board de ese desk en unos 0,3-0,4 s tibio. Medir con la máquina tranquila (hoy johanes tiene carga 26).
