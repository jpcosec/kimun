import { useMemo, useState } from 'react'
import { demoNodes } from '../demo.js'
import { toFlowElements } from '../graph/toFlowElements.js'
import { GraphCanvas } from './GraphCanvas.jsx'
import { Icon } from './Icon.jsx'

function countLabel(count, singular, plural) {
  return count + ' ' + (count === 1 ? singular : plural)
}

function Connection({ label, id, direction, onOpenNode }) {
  return (
    <button
      type="button"
      className="connection-chip"
      title={(direction === 'out' ? 'Enlace saliente a ' : 'Enlace entrante desde ') + label}
      onClick={() => onOpenNode(id)}
    >
      <Icon name={direction === 'out' ? 'arrow-up-right' : 'arrow-down-left'} />
      <span>{label}</span>
    </button>
  )
}

export function GraphPane({ descriptions, selectedNodeId, onOpenNode }) {
  const [neighborhood, setNeighborhood] = useState(false)

  const elements = useMemo(() => toFlowElements({
    nodes: demoNodes,
    descriptions,
    selectedId: selectedNodeId,
    neighborhood,
  }), [descriptions, selectedNodeId, neighborhood])

  const outgoing = descriptions?.get(selectedNodeId)?.references ?? []
  const incoming = demoNodes
    .filter(node => descriptions?.get(node.id)?.references.includes(selectedNodeId))
    .map(node => node.id)
  const connections = [
    ...outgoing.map(id => ({ id, label: descriptions.get(id).title, direction: 'out' })),
    ...incoming.map(id => ({ id, label: descriptions.get(id).title, direction: 'in' })),
  ]

  return (
    <section className="graph-pane" aria-labelledby="graph-title">
      <div className="graph-header">
        <div>
          <h1 id="graph-title">Grafo del espacio</h1>
          <p id="graph-count">
            {countLabel(elements.nodes.length, 'nodo', 'nodos')} · {countLabel(elements.edges.length, 'enlace', 'enlaces')}
          </p>
        </div>
        <button
          type="button"
          className="neighborhood"
          id="neighborhood"
          aria-pressed={neighborhood}
          onClick={() => setNeighborhood(value => !value)}
        >
          <Icon name="circle-dot" /> Vecindad
        </button>
      </div>
      <GraphCanvas nodes={elements.nodes} edges={elements.edges} onSelectNode={onOpenNode} />
      <section className="connections" aria-labelledby="connections-title">
        <div className="connections-heading">
          <h2 id="connections-title">Conexiones</h2>
          <span id="connections-count">{countLabel(connections.length, 'conexión', 'conexiones')}</span>
        </div>
        <div id="connections-list" className="connections-list">
          {connections.length
            ? connections.map(connection => (
              <Connection key={connection.direction + ':' + connection.id} {...connection} onOpenNode={onOpenNode} />
            ))
            : <p>Este documento aún no tiene conexiones.</p>}
        </div>
      </section>
    </section>
  )
}
