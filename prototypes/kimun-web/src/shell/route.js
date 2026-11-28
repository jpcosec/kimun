// The shell's address: the open panels and the active one, in the URL hash.
//
// Grammar (task-web-navegacion-por-referencias, DECISIONES):
//   '#/' + panels joined by '|', each '<viewId>/<encodeURIComponent(ref)>',
//   then an optional '?a=<index>' at the very end for the active panel
//   (absent means 0). encodeURIComponent escapes '|', '/' and '?' inside a
//   ref, so the separators can never appear in one.
// Example: '#/ide/doc%3AREADME.md|graph/RingZeroNamespace?a=1'.
// The modal is not part of the address.

export const MAX_PANELS = 3

function clampIndex(index, length) {
  if (!Number.isInteger(index) || index < 0) return 0
  return Math.min(index, Math.max(0, length - 1))
}

function decodeRef(text) {
  try {
    return decodeURIComponent(text)
  } catch {
    return null
  }
}

// '#/ide/doc%3Ax|graph/T?a=1' -> {panels: [{view, ref}], active}. A hash that
// is empty or malformed yields no panels; a malformed panel is dropped.
export function parseRoute(hash = '') {
  let body = hash.startsWith('#') ? hash.slice(1) : hash
  if (!body.startsWith('/')) return { panels: [], active: 0 }
  body = body.slice(1)
  let active = 0
  const q = body.lastIndexOf('?')
  if (q >= 0) {
    const match = /^a=(\d+)$/.exec(body.slice(q + 1))
    if (match) active = Number(match[1])
    body = body.slice(0, q)
  }
  const panels = []
  for (const part of body === '' ? [] : body.split('|')) {
    const slash = part.indexOf('/')
    const view = slash < 0 ? part : part.slice(0, slash)
    const ref = slash < 0 ? '' : decodeRef(part.slice(slash + 1))
    if (!/^[A-Za-z][\w-]*$/.test(view) || ref === null) continue
    panels.push({ view, ref })
  }
  const kept = panels.slice(0, MAX_PANELS)
  return { panels: kept, active: clampIndex(active, kept.length) }
}

// The inverse of parseRoute for a well-formed state.
export function serializeRoute({ panels, active = 0 }) {
  const body = panels.map(p => p.view + '/' + encodeURIComponent(p.ref ?? '')).join('|')
  const index = clampIndex(active, panels.length)
  return '#/' + body + (index > 0 ? '?a=' + index : '')
}

// Opens view `view` on `ref`: 'here' replaces the active panel, 'side' adds a
// panel after the active one and makes it active. With MAX_PANELS open, a
// panel opened at the side replaces the active panel (coordinator, binding).
export function openPanel(state, view, ref, where = 'here') {
  const panels = state.panels.slice()
  const active = clampIndex(state.active, panels.length)
  const panel = { view, ref: ref ?? '' }
  if (panels.length === 0) return { panels: [panel], active: 0 }
  if (where === 'side' && panels.length < MAX_PANELS) {
    panels.splice(active + 1, 0, panel)
    return { panels, active: active + 1 }
  }
  panels[active] = panel
  return { panels, active }
}

// Closes panel `index`; the last remaining panel is never closed.
export function closePanel(state, index) {
  if (state.panels.length <= 1 || index < 0 || index >= state.panels.length) return state
  const panels = state.panels.filter((_, i) => i !== index)
  let active = state.active
  if (index < active || (index === active && active === panels.length)) active -= 1
  return { panels, active: clampIndex(active, panels.length) }
}

export function setActivePanel(state, index) {
  return { panels: state.panels, active: clampIndex(index, state.panels.length) }
}
