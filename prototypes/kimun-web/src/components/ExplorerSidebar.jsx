import { useMemo, useState } from 'react'
import { demoNodes, groups } from '../demo.js'
import { Icon } from './Icon.jsx'

function fold(text) {
  return text.toLocaleLowerCase('es').normalize('NFD').replace(/\p{Diacritic}/gu, '')
}

export function ExplorerSidebar({ descriptions, selectedNodeId, onSelectNode, inputRef, files }) {
  const [query, setQuery] = useState('')
  const term = fold(query.trim())
  const nodes = useMemo(() => files
    ? files.map(file => ({ id: file.path, title: file.path, path: file.path, group: 'project' }))
    : demoNodes, [files])
  const sections = files ? [{ id: 'project', label: 'Archivos' }] : groups

  const rows = useMemo(() => {
    const titles = new Map(nodes.map(node => [
      node.id,
      descriptions.get(node.id)?.title || node.title,
    ]))
    const visible = new Set()
    let count = 0
    for (const node of nodes) {
      const title = titles.get(node.id)
      if (term && !fold(title + ' ' + node.path).includes(term)) continue
      visible.add(node.id)
      count++
    }
    return { titles, visible, count }
  }, [descriptions, nodes, term])

  return (
    <aside className="sidebar" aria-label="Explorador de documentos">
      <div className="brand">
        <img src="/kimun.svg" alt="" width="34" height="34" />
        <span>kimun<span className="brand-period">.</span></span>
      </div>
      <div className="sidebar-body">
        <div className="workspace">
          <span className="workspace-symbol"><Icon name="box" /></span>
          <div><strong>{files ? "Proyecto Kimun" : "Espacio de demo"}</strong><small>{files ? "Solo lectura" : "Grafo de conocimiento"}</small></div>
        </div>
        <label className="search">
          <Icon name="search" />
          <input
            ref={inputRef}
            id="search"
            type="search"
            placeholder="Buscar…"
            autoComplete="off"
            aria-label="Buscar documento"
            value={query}
            onChange={event => setQuery(event.target.value)}
          />
          <kbd>Ctrl K</kbd>
        </label>
        <div className="explorer-title">Explorador <span id="explorer-count">{rows.count}</span></div>
        <nav id="document-list" aria-label={files ? "Archivos del proyecto" : "Documentos de demo"}>
          {sections.map(group => {
            const groupNodes = nodes.filter(node => node.group === group.id && rows.visible.has(node.id))
            return (
              <div key={group.id} className="nav-group" hidden={groupNodes.length === 0}>
                <h2><Icon name="folder-open" />{group.label}</h2>
                {groupNodes.map(node => (
                  <button
                    key={node.id}
                    type="button"
                    className="nav-document"
                    title={rows.titles.get(node.id)}
                    aria-current={node.id === selectedNodeId ? 'true' : 'false'}
                    onClick={() => onSelectNode(node.id)}
                  >
                    <Icon name="file-text" />
                    <span>{rows.titles.get(node.id)}</span>
                  </button>
                ))}
              </div>
            )
          })}
        </nav>
        <p className="empty-search" hidden={rows.count > 0}>Sin documentos para esa búsqueda.</p>
      </div>
      <div className="sidebar-foot"><Icon name="lock-keyhole" /><span>Espacio privado</span></div>
    </aside>
  )
}
