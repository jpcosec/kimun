import { defaultMarkdownParser } from 'prosemirror-markdown'
import { demoNodes } from './demo.js'

export const byId = new Map(demoNodes.map(node => [node.id, node]))
const byPath = new Map(demoNodes.map(node => [node.path, node.id]))

export function readMarkdown(markdown) {
  return defaultMarkdownParser.parse(markdown)
}

export function resolveLink(source, href) {
  if (!href || /^(?:[a-z][\w+.-]*:|\/\/|#|\?)/i.test(href)) return undefined
  try {
    const url = new URL(href, 'https://kimun.invalid/' + source.path)
    return byPath.get(decodeURIComponent(url.pathname.slice(1)))
  } catch {
    return undefined
  }
}

export function relativeLink(source, target) {
  const from = source.path.split('/').slice(0, -1)
  const to = target.path.split('/')
  while (from.length && from[0] === to[0]) {
    from.shift()
    to.shift()
  }
  return '../'.repeat(from.length) + to.join('/')
}

export function describe(node, doc) {
  let title = ''
  const references = new Set()
  doc.descendants(block => {
    if (!title && block.type.name === 'heading' && block.attrs.level === 1) title = block.textContent.trim()
    for (const mark of block.marks) {
      if (mark.type.name !== 'link') continue
      const linked = resolveLink(node, mark.attrs.href)
      if (linked && linked !== node.id) references.add(linked)
    }
  })
  return { title: title || node.title, references: [...references] }
}
