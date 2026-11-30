// References in the browser: the kinds of kimun.kernel.base.ref, the labels the
// bridge's resolve-ref returns, and the anchor locator read back from EDN so a
// view can find the anchor an `at:` reference names.

const PREFIXES = [
  ['term:', 'term'],
  ['at:', 'anchor'],
  ['doc:', 'doc'],
  ['files:', 'files'],
  ['generated:', 'generated'],
  ['prop:', 'proposition'],
  ['rel:', 'relation'],
  ['view:', 'view'],
]

export const REF_KINDS = ['term', 'anchor', 'doc', 'files', 'generated', 'proposition', 'relation', 'view']

// The kind of reference string `ref`, as kimun.kernel.base.ref/parse; null for an
// empty reference (a view opened on nothing).
export function refKind(ref) {
  if (typeof ref !== 'string' || ref.trim() === '') return null
  const hit = PREFIXES.find(([p]) => ref.startsWith(p))
  return hit ? hit[1] : 'term'
}

// The path a doc:, at: or generated: reference names, else null.
export function refPath(ref) {
  const kind = refKind(ref)
  if (kind === 'doc') return ref.slice(4)
  if (kind === 'generated') return ref.slice('generated:'.length)
  if (kind === 'anchor') {
    const body = ref.slice(3)
    const i = body.indexOf('#[')
    return i < 0 ? body : body.slice(0, i)
  }
  return null
}

export const ORIGIN_META = {
  source: { label: 'fuente', variant: 'blue' },
  own: { label: 'propio', variant: 'purple' },
  generated: { label: 'generado', variant: 'teal' },
}

export const STATUS_META = {
  resolved: { label: 'vigente', variant: 'success' },
  changed: { label: 'cambiado', variant: 'warning' },
  missing: { label: 'roto', variant: 'error' },
}

// ---- A small EDN reader, enough for anchor locators -----------------------
// Keywords read as their name (":paragraph" -> "paragraph"), the way the
// bridge's JSON carries them, so a parsed locator compares with the JSON one.
// With `tagged`, nothing is lost: a keyword reads as {kw: name}, a symbol as
// {sym: name}, a map as {map: [[k, v], ...]} and a list as {list: [...]}, so
// the value prints back as the same EDN (readEdnTagged).

function readEdn(text, { tagged = false } = {}) {
  let i = 0
  const ws = () => {
    while (i < text.length && /[\s,]/.test(text[i])) i++
  }
  function atom() {
    const start = i
    while (i < text.length && !/[\s,\[\]{}()"]/.test(text[i])) i++
    const tok = text.slice(start, i)
    if (tok === '') throw new Error('EDN: unexpected ' + JSON.stringify(text[i]))
    if (tok === 'nil') return null
    if (tok === 'true') return true
    if (tok === 'false') return false
    if (/^[-+]?\d+(\.\d+)?$/.test(tok)) return Number(tok)
    if (tagged) return tok.startsWith(':') ? { kw: tok.slice(1) } : { sym: tok }
    return tok.startsWith(':') ? tok.slice(1) : tok
  }
  function string() {
    i++
    let out = ''
    while (i < text.length && text[i] !== '"') {
      if (text[i] === '\\') {
        i++
        const c = text[i]
        out += c === 'n' ? '\n' : c === 't' ? '\t' : c
      } else {
        out += text[i]
      }
      i++
    }
    if (text[i] !== '"') throw new Error('EDN: unterminated string')
    i++
    return out
  }
  function seq(close) {
    i++
    const items = []
    for (;;) {
      ws()
      if (i >= text.length) throw new Error('EDN: unterminated collection')
      if (text[i] === close) {
        i++
        return items
      }
      items.push(value())
    }
  }
  function value() {
    ws()
    const c = text[i]
    if (c === '[') return seq(']')
    if (c === '(') return tagged ? { list: seq(')') } : seq(')')
    if (c === '{') {
      const items = seq('}')
      if (items.length % 2) throw new Error('EDN: odd map')
      if (tagged) {
        const entries = []
        for (let k = 0; k < items.length; k += 2) entries.push([items[k], items[k + 1]])
        return { map: entries }
      }
      const map = {}
      for (let k = 0; k < items.length; k += 2) map[String(items[k])] = items[k + 1]
      return map
    }
    if (c === '"') return string()
    return atom()
  }
  const v = value()
  ws()
  if (i !== text.length) throw new Error('EDN: trailing input')
  return v
}

// The EDN `text` read without losing keywords, symbols, map keys or lists
// (see readEdn's `tagged`); throws on text that does not read.
export function readEdnTagged(text) {
  return readEdn(text, { tagged: true })
}

// {path, locator} of an `at:` reference (locator [] when it has none); null
// when `ref` is not an anchor or its locator does not read.
export function parseAnchorRef(ref) {
  if (refKind(ref) !== 'anchor') return null
  const body = ref.slice(3)
  const i = body.indexOf('#[')
  if (i < 0) return { path: body, locator: [] }
  try {
    const locator = readEdn(body.slice(i + 1))
    return Array.isArray(locator) ? { path: body.slice(0, i), locator } : null
  } catch {
    return null
  }
}

export function sameLocator(left, right) {
  if (left === right) return true
  if (Array.isArray(left) || Array.isArray(right)) {
    return Array.isArray(left) && Array.isArray(right) && left.length === right.length
      && left.every((item, index) => sameLocator(item, right[index]))
  }
  if (!left || !right || typeof left !== 'object' || typeof right !== 'object') return false
  const keys = Object.keys(left)
  return keys.length === Object.keys(right).length
    && keys.every(key => Object.hasOwn(right, key) && sameLocator(left[key], right[key]))
}

// ---- Rendering a JSON locator back to an `at:` reference ------------------
// JSON loses the keyword/string distinction. Map keys are keywords; the value
// of :type and :kind is a keyword (`{:type :paragraph :n 1}`); every other
// string stays a string. Other locator vocabularies may not round-trip.

const KEYWORD_VALUED = new Set(['type', 'kind'])

function ednOf(value, key) {
  if (value === null || value === undefined) return 'nil'
  if (Array.isArray(value)) return '[' + value.map(v => ednOf(v)).join(' ') + ']'
  if (typeof value === 'object') {
    return '{' + Object.entries(value).map(([k, v]) => ':' + k + ' ' + ednOf(v, k)).join(', ') + '}'
  }
  if (typeof value === 'string') return KEYWORD_VALUED.has(key) ? ':' + value : JSON.stringify(value)
  return String(value)
}

export function anchorRef(path, locator) {
  if (!path) return ''
  return Array.isArray(locator) && locator.length ? 'at:' + path + '#' + ednOf(locator) : 'at:' + path
}
