/**
 * Tokenización Clojure y utilidades de líneas para la vista de código.
 *
 * El módulo es puro: no toca el DOM ni depende de React. Los rangos de línea
 * que recibe y devuelve `highlightedLines` son inclusivos y empiezan en 1.
 */

const COLLECTION_DELIMITERS = new Set(['(', ')', '[', ']', '{', '}'])
const PREFIX_CHARS = new Set(["'", '`', '~', '@', '^'])
const LITERALS = new Set(['true', 'false', 'nil'])

function normalizeSource(source) {
  return String(source ?? '').replace(/\r\n?/g, '\n')
}

function isWhitespace(character) {
  return character !== undefined && /\s/.test(character)
}

function isTerminator(character) {
  return character === undefined ||
    isWhitespace(character) ||
    character === ',' ||
    character === '"' ||
    character === ';' ||
    COLLECTION_DELIMITERS.has(character) ||
    PREFIX_CHARS.has(character)
}

function isDigit(character) {
  return character !== undefined && character >= '0' && character <= '9'
}

function scanString(text, start) {
  let index = start + 1
  while (index < text.length) {
    if (text[index] === '\\') {
      index += 2
      continue
    }
    if (text[index] === '"') return index + 1
    index++
  }
  return text.length
}

function scanWhile(text, start, predicate) {
  let index = start
  while (index < text.length && predicate(text[index], index)) index++
  return index
}

function toLineNumber(value) {
  const number = Number(value)
  return Number.isFinite(number) ? Math.trunc(number) : undefined
}

/** Divide la fuente en líneas, sin conservar el salto final vacío. */
export function splitSourceLines(source) {
  const text = normalizeSource(source)
  if (text === '') return ['']
  return text.replace(/\n$/, '').split('\n')
}

/**
 * Devuelve tokens planos con `type`, `value`, `line` y `column` (base 1).
 * Tipos: whitespace, comment, string, char, keyword, number, literal,
 * delimiter, prefix y symbol.
 */
export function tokenizeClojure(source) {
  const text = normalizeSource(source)
  const tokens = []
  let index = 0
  let line = 1
  let column = 1

  function push(type, value) {
    tokens.push({ type, value, line, column })
  }

  function advance(value) {
    for (const character of value) {
      if (character === '\n') {
        line++
        column = 1
      } else {
        column++
      }
    }
    index += value.length
  }

  while (index < text.length) {
    const character = text[index]
    const next = text[index + 1]

    if (character === '\n') {
      push('whitespace', '\n')
      advance('\n')
      continue
    }

    if (isWhitespace(character) || character === ',') {
      const end = scanWhile(text, index + 1, value => value !== '\n' && (isWhitespace(value) || value === ','))
      const value = text.slice(index, end)
      push('whitespace', value)
      advance(value)
      continue
    }

    if (character === ';') {
      const end = scanWhile(text, index, value => value !== '\n')
      const value = text.slice(index, end)
      push('comment', value)
      advance(value)
      continue
    }

    if (character === '"') {
      const end = scanString(text, index)
      const value = text.slice(index, end)
      push('string', value)
      advance(value)
      continue
    }

    if (character === '\\') {
      const end = /[A-Za-z0-9]/.test(next ?? '')
        ? scanWhile(text, index + 1, value => /[A-Za-z0-9]/.test(value))
        : Math.min(index + 2, text.length)
      const value = text.slice(index, end)
      push('char', value)
      advance(value)
      continue
    }

    if (character === '#') {
      if (next === '{' || next === '(') {
        const value = text.slice(index, index + 2)
        push('delimiter', value)
        advance(value)
        continue
      }
      if (next === '"') {
        const end = scanString(text, index + 1)
        const value = text.slice(index, end)
        push('string', value)
        advance(value)
        continue
      }
      if (next === '_' || next === "'" || next === '?' || next === '!') {
        let end = index + 2
        if (next === '?' && text[end] === '@') end++
        if (next === '!') end = scanWhile(text, end, value => value !== '\n')
        const value = text.slice(index, end)
        push(next === '!' ? 'comment' : 'prefix', value)
        advance(value)
        continue
      }
      if (next === ':') {
        const end = scanWhile(text, index + 2, value => !isTerminator(value))
        const value = text.slice(index, end)
        push('keyword', value)
        advance(value)
        continue
      }
      push('prefix', '#')
      advance('#')
      continue
    }

    if (character === ':') {
      const end = scanWhile(text, index + 1, value => value === ':' || !isTerminator(value))
      const value = text.slice(index, end)
      push('keyword', value)
      advance(value)
      continue
    }

    if (isDigit(character) || ((character === '+' || character === '-') && isDigit(next))) {
      const end = scanWhile(text, index + 1, value => !isTerminator(value))
      const value = text.slice(index, end)
      push('number', value)
      advance(value)
      continue
    }

    if (COLLECTION_DELIMITERS.has(character)) {
      push('delimiter', character)
      advance(character)
      continue
    }

    if (PREFIX_CHARS.has(character)) {
      push('prefix', character)
      advance(character)
      continue
    }

    const end = scanWhile(text, index + 1, value => !isTerminator(value))
    const value = text.slice(index, end)
    push(LITERALS.has(value) ? 'literal' : 'symbol', value)
    advance(value)
  }

  return tokens
}

/** Agrupa los tokens por línea, con numeración base 1. */
export function tokenizeClojureLines(source) {
  const lines = splitSourceLines(source).map((text, index) => ({
    number: index + 1,
    text,
    tokens: [],
  }))

  for (const token of tokenizeClojure(source)) {
    const parts = token.value.split('\n')
    parts.forEach((part, offset) => {
      const target = lines[token.line - 1 + offset]
      if (target && part) target.tokens.push({ type: token.type, value: part })
    })
  }

  return lines
}

/** Números de línea base 1 para una cantidad de líneas. */
export function lineNumbers(total) {
  const count = Math.max(0, toLineNumber(total) ?? 0)
  return Array.from({ length: count }, (_, index) => index + 1)
}

/**
 * Calcula las líneas incluidas en un rango inclusivo [start, end] base 1.
 * Acepta un par, un arreglo o un objeto `{start, end}` y recorta al total.
 */
export function highlightedLines(start, end, total) {
  let first
  let last

  if (Array.isArray(start)) {
    first = toLineNumber(start[0])
    last = toLineNumber(start[1] ?? start[0])
  } else if (start && typeof start === 'object') {
    first = toLineNumber(start.start)
    last = toLineNumber(start.end ?? start.start)
  } else {
    first = toLineNumber(start)
    last = toLineNumber(end ?? start)
  }

  if (first === undefined) return []
  if (last === undefined) last = first
  if (first > last) [first, last] = [last, first]

  first = Math.max(1, first)
  const limit = toLineNumber(total)
  if (limit !== undefined) last = Math.min(last, limit)
  if (last < first) return []

  return Array.from({ length: last - first + 1 }, (_, index) => first + index)
}

/** Devuelve las líneas con una marca booleana `highlighted`. */
export function highlightClojure(source, start, end) {
  const lines = tokenizeClojureLines(source)
  const highlighted = new Set(highlightedLines(start, end, lines.length))
  return lines.map(line => ({ ...line, highlighted: highlighted.has(line.number) }))
}

export function isLineHighlighted(line, start, end) {
  const number = toLineNumber(line)
  if (number === undefined) return false
  return highlightedLines(start, end).includes(number)
}

export function lineRangeText(start, end) {
  const [first] = highlightedLines(start, end)
  const range = highlightedLines(start, end)
  if (!range.length) return ''
  const last = range[range.length - 1]
  return first === last ? 'Línea ' + first : 'Líneas ' + first + '–' + last
}
