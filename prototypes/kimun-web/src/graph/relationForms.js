// Building the declarations of a relation drawn in the graph
// (docs/v2/drafts/diseno-vistas-y-grafo.md §2, need 4; §3.6): the endpoint
// forms, the relation list the name is checked against and the forms written
// with declare-add!. Pure: no React, no client.

import { readEdnTagged, refKind } from '../shell/refs.js'
import { relationName } from './toFlowElements.js'

export const DEFAULT_DESTINATION = 'kimun/notas.clj'

// A declaration file the dialog may write: one level under kimun/.
export function validDestination(path) {
  return typeof path === 'string' && /^kimun\/[^/]+\.clj$/.test(path)
}

const RESERVED = new Set(['nil', 'true', 'false'])

// Whether `name` reads as a plain (unqualified) Clojure symbol: no spaces,
// no namespace slash, no leading digit or colon, not nil/true/false.
export function isPlainSymbol(name) {
  if (typeof name !== 'string' || RESERVED.has(name)) return false
  if (!/^[\p{L}*+!_?<>=.-][\p{L}\p{N}*+!_?<>=.'#-]*$/u.test(name)) return false
  // "+1" or "-2x" read as numbers, "." alone and "..x" are not names.
  if (/^[+-]\d/.test(name) || name.startsWith('..') || name === '.') return false
  return true
}

// The EDN text of a value read by readEdnTagged.
export function printEdn(value) {
  if (value === null || value === undefined) return 'nil'
  if (Array.isArray(value)) return '[' + value.map(printEdn).join(' ') + ']'
  if (typeof value === 'string') return JSON.stringify(value)
  if (typeof value !== 'object') return String(value)
  if ('kw' in value) return ':' + value.kw
  if ('sym' in value) return value.sym
  if ('list' in value) return '(' + value.list.map(printEdn).join(' ') + ')'
  if ('map' in value) return '{' + value.map.map(([k, v]) => printEdn(k) + ' ' + printEdn(v)).join(' ') + '}'
  throw new Error('EDN: cannot print ' + JSON.stringify(value))
}

// The argument form of the graph node `id`: {form} or {error} saying why it
// cannot be connected. A term is its bare symbol; an anchor
// `at:<path>#[<locator>]` is `(at "<path>" <locator items>)`.
export function endpointForm(id) {
  const kind = refKind(id)
  if (kind === 'term') {
    return isPlainSymbol(id)
      ? { form: id }
      : { error: `El término «${id}» no es un símbolo de Clojure válido (sin espacios ni barras): no se puede conectar.` }
  }
  if (kind === 'anchor') {
    const body = id.slice(3)
    const i = body.indexOf('#[')
    const path = i < 0 ? body : body.slice(0, i)
    if (!path) return { error: `El anclaje «${id}» no nombra un archivo.` }
    if (i < 0) return { form: `(at ${JSON.stringify(path)})` }
    let locator
    try {
      locator = readEdnTagged(body.slice(i + 1))
    } catch {
      locator = null
    }
    if (!Array.isArray(locator)) return { error: `El localizador del anclaje «${id}» no se puede leer.` }
    return { form: ['(at', JSON.stringify(path), ...locator.map(printEdn)].join(' ') + ')' }
  }
  return { error: `Los nodos de clase «${kind}» todavía no se pueden conectar; solo términos y anclajes.` }
}

// The relations a name is checked against, one per bare name (after '/'):
// the declared ones (`(relations)`, keyed by qualified name) with their doc
// and file, plus the ones drawn in the view. Sorted by name.
export function relationOptions(declared, viewEdges = []) {
  const byName = new Map()
  for (const [qualified, info] of Object.entries(declared ?? {})) {
    const name = info?.name ?? relationName(qualified)
    if (!byName.has(name)) {
      byName.set(name, { name, relation: qualified, context: info?.context, doc: info?.doc, file: info?.at?.file })
    }
  }
  for (const e of viewEdges) {
    const qualified = e?.data?.relation ?? e?.relation
    if (!qualified) continue
    const name = relationName(qualified)
    if (!byName.has(name)) byName.set(name, { name, relation: qualified })
  }
  return [...byName.values()].sort((a, b) => a.name.localeCompare(b.name))
}

// The existing relation called exactly `name`, or undefined (a new one).
export function findRelation(options, name) {
  return options.find(o => o.name === name)
}

// The forms to append, in order: `(relation name "doc")` first when the
// relation is new, then `(name A B)`. {forms} or {error}.
export function buildRelationForms({ name, doc, isNew, source, target }) {
  const rel = (name ?? '').trim()
  if (!isPlainSymbol(rel)) {
    return { error: 'El nombre de la relación tiene que ser un símbolo de Clojure sin espacios ni barras.' }
  }
  const a = endpointForm(source)
  if (a.error) return { error: a.error }
  const b = endpointForm(target)
  if (b.error) return { error: b.error }
  const forms = []
  if (isNew) {
    const text = (doc ?? '').trim()
    if (!text) return { error: `«${rel}» es una relación nueva: escribe qué significa (su docstring).` }
    forms.push(`(relation ${rel} ${JSON.stringify(text)})`)
  }
  forms.push(`(${rel} ${a.form} ${b.form})`)
  return { forms }
}
