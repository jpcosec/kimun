import { defaultMarkdownParser } from 'prosemirror-markdown'
import { demoNodes } from './demo.js'

const prefix = 'kimun:demo:2:'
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

export async function makeVersion(nodeId, markdown, parent, date = new Date().toISOString()) {
  const input = new TextEncoder().encode(JSON.stringify([nodeId, parent, markdown]))
  const digest = await crypto.subtle.digest('SHA-256', input)
  const id = Array.from(new Uint8Array(digest), byte => byte.toString(16).padStart(2, '0')).join('')
  return { id, parent, date, markdown }
}

function readVersions(nodeId, fallback) {
  const stored = JSON.parse(localStorage.getItem(prefix + nodeId + ':versions'))
  return stored?.length ? stored : fallback
}

export function persistDraft(nodeId, markdown) {
  localStorage.setItem(prefix + nodeId + ':draft', markdown)
}

export function commitVersion(nodeId, markdown, fallback) {
  async function commit() {
    const versions = readVersions(nodeId, fallback)
    if (versions[0].markdown === markdown) return versions
    const version = await makeVersion(nodeId, markdown, versions[0].id)
    const updated = [version, ...versions]
    localStorage.setItem(prefix + nodeId + ':versions', JSON.stringify(updated))
    return updated
  }

  return navigator.locks ? navigator.locks.request(prefix + nodeId, commit) : commit()
}

export async function loadWorkspace() {
  const entries = await Promise.all(demoNodes.map(async node => {
    const seed = []
    if (node.previous) {
      seed.push(await makeVersion(node.id, node.previous, null, '2026-11-19T18:00:00Z'))
    }
    seed.unshift(await makeVersion(node.id, node.initial, seed[0]?.id ?? null, '2026-11-24T18:00:00Z'))
    try {
      const versions = readVersions(node.id, seed)
      const markdown = localStorage.getItem(prefix + node.id + ':draft') ?? versions[0].markdown
      return [node.id, { markdown, versions }]
    } catch {
      return [node.id, { markdown: node.initial, versions: seed }]
    }
  }))
  return new Map(entries)
}
