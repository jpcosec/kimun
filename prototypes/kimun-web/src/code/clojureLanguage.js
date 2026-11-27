import { createCodeLanguage } from '@astryxdesign/core/CodeBlock'
import { tokenizeClojure } from './clojureHighlight.js'

const TYPE_MAP = {
  comment: 'comment',
  string: 'string',
  char: 'string',
  keyword: 'keyword',
  number: 'number',
  literal: 'constant',
  delimiter: 'punctuation',
  prefix: 'operator',
  symbol: 'variable',
}

function tokenizeForAstryx(code) {
  const text = String(code ?? '')
  const rawTokens = tokenizeClojure(text)
  const lineOffsets = [0]
  for (let i = 0; i < text.length; i++) {
    if (text[i] === '\n') lineOffsets.push(i + 1)
  }
  const out = []
  for (const tok of rawTokens) {
    if (tok.type === 'whitespace') continue
    const lineStart = lineOffsets[tok.line - 1] ?? 0
    const start = lineStart + (tok.column - 1)
    const end = start + tok.value.length
    let mapped = TYPE_MAP[tok.type]
    if (tok.type === 'symbol') {
      if (['ns', 'defn', 'defn-', 'defmacro', 'def', 'defonce', 'defprotocol', 'defrecord',
           'let', 'fn', 'if', 'when', 'cond', 'case', 'do', 'loop', 'recur', 'try', 'catch',
           'def-relation', 'relation', 'def-type', 'type-of', 'def-plugin', 'def-command',
           'assert-prop', 'q', 'd-q', 'd-pull'].includes(tok.value)) {
        mapped = 'keyword'
      }
    }
    if (mapped) out.push({ type: mapped, start, end })
  }
  return out
}

export const clojureLanguage = createCodeLanguage({
  name: 'Clojure',
  identifiers: ['clojure', 'clj', 'cljc', 'cljs', 'edn'],
  fileExtensions: ['clj', 'cljc', 'cljs', 'edn'],
  tokenize: tokenizeForAstryx,
})
