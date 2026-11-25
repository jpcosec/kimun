import { byId } from './model.js'
import { demoNodes, types } from './demo.js'
import { icon } from './icons.js'

const SVG = 'http://www.w3.org/2000/svg'
const stageWidth = 612
const stageHeight = 501

function elementsFor(node) {
  const element = document.createElement('button')
  element.type = 'button'
  element.className = 'graph-node'
  element.dataset.node = node.id
  element.dataset.type = node.type
  element.style.left = node.x + 'px'
  element.style.top = node.y + 'px'
  element.innerHTML = '<span class="node-icon">' + icon(types[node.type].icon) + '</span><span class="node-text"><strong></strong><small>' + types[node.type].label + '</small></span>'
  return { element, title: element.querySelector('strong') }
}

function edgePath(a, b, reciprocal) {
  const dx = b.x - a.x
  const dy = b.y - a.y
  const length = Math.hypot(dx, dy)
  const offset = reciprocal ? 12 : 0
  const bendX = -dy / length * offset
  const bendY = dx / length * offset
  const fromBox = 1 / Math.max(Math.abs(dx) / 89, Math.abs(dy) / 24)
  const toBox = 1 / Math.max(Math.abs(dx) / 94, Math.abs(dy) / 28)
  return [
    'M', a.x + dx * fromBox, a.y + dy * fromBox,
    'Q', (a.x + b.x) / 2 + bendX, (a.y + b.y) / 2 + bendY,
    b.x - dx * toBox, b.y - dy * toBox,
  ].join(' ')
}

export function mountGraph(openNode) {
  const canvas = document.querySelector('#graph-canvas')
  const focal = document.querySelector('#graph-focal')
  const stage = document.querySelector('#graph-stage')
  const edgeLayer = document.querySelector('#graph-edges')
  const nodeLayer = document.querySelector('#graph-nodes')
  const graphCount = document.querySelector('#graph-count')
  const connections = document.querySelector('#connections-list')
  const connectionCount = document.querySelector('#connections-count')
  const viewMode = document.querySelector('#neighborhood')
  const zoomIn = document.querySelector('#zoom-in')
  const zoomOut = document.querySelector('#zoom-out')
  const nodes = new Map(demoNodes.map(node => [node.id, elementsFor(node)]))
  let zoom = 1
  let baseScale = 1
  let panX = 0
  let panY = 0
  let neighborhood = false
  let current
  let drag
  let blockClick = false

  edgeLayer.innerHTML = '<defs>' +
    '<marker id="edge-normal" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse"><path d="M 1 1 L 8 5 L 1 9" fill="none" stroke="#a5a6b6" stroke-width="1.4"/></marker>' +
    '<marker id="edge-active" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6" markerHeight="6" orient="auto-start-reverse"><path d="M 1 1 L 8 5 L 1 9" fill="none" stroke="#8265e4" stroke-width="1.6"/></marker>' +
    '</defs>'
  const paths = document.createElementNS(SVG, 'g')
  edgeLayer.append(paths)

  for (const [id, { element }] of nodes) {
    element.addEventListener('click', () => { if (!blockClick) openNode(id) })
    nodeLayer.append(element)
  }

  function transform() {
    focal.style.transform = 'translate(' + panX + 'px, ' + panY + 'px)'
    stage.style.transform = 'translate(-50%, -50%) scale(' + (zoom * baseScale) + ')'
    zoomIn.disabled = zoom >= 2.5
    zoomOut.disabled = zoom <= 0.55
  }

  const observer = new ResizeObserver(([entry]) => {
    const { width, height } = entry.contentRect
    if (!width || !height) return
    baseScale = Math.max(0.48, Math.min((width - 24) / stageWidth, (height - 46) / stageHeight, 1.12))
    transform()
  })
  observer.observe(canvas)

  function setZoom(value, point) {
    const next = Math.min(2.5, Math.max(0.55, value))
    if (point) {
      const bounds = focal.getBoundingClientRect()
      const ratio = next / zoom
      panX += (point.clientX - bounds.left) * (1 - ratio)
      panY += (point.clientY - bounds.top) * (1 - ratio)
    }
    zoom = next
    transform()
  }

  zoomIn.addEventListener('click', () => setZoom(zoom * 1.22))
  zoomOut.addEventListener('click', () => setZoom(zoom / 1.22))
  document.querySelector('#fit-graph').addEventListener('click', () => {
    panX = 0
    panY = 0
    zoom = 1
    transform()
  })
  canvas.addEventListener('wheel', event => {
    if (event.target.closest('button')) return
    event.preventDefault()
    setZoom(zoom * Math.exp(-event.deltaY * 0.002), event)
  }, { passive: false })
  canvas.addEventListener('pointerdown', event => {
    if (event.button !== 0 || event.target.closest('button')) return
    drag = { id: event.pointerId, x: event.clientX - panX, y: event.clientY - panY }
    blockClick = false
    canvas.setPointerCapture(event.pointerId)
    canvas.classList.add('dragging')
  })
  canvas.addEventListener('pointermove', event => {
    if (drag?.id !== event.pointerId) return
    panX = event.clientX - drag.x
    panY = event.clientY - drag.y
    blockClick = true
    transform()
  })
  canvas.addEventListener('lostpointercapture', () => {
    drag = undefined
    canvas.classList.remove('dragging')
    requestAnimationFrame(() => { blockClick = false })
  })
  viewMode.addEventListener('click', () => {
    neighborhood = !neighborhood
    viewMode.setAttribute('aria-pressed', String(neighborhood))
    if (current) render(...current)
  })

  function connection(label, id, direction) {
    const chip = document.createElement('button')
    chip.type = 'button'
    chip.className = 'connection-chip'
    chip.innerHTML = icon(direction === 'out' ? 'arrow-up-right' : 'arrow-down-left') + '<span></span>'
    chip.querySelector('span:last-child').textContent = label
    chip.title = (direction === 'out' ? 'Enlace saliente a ' : 'Enlace entrante desde ') + label
    chip.addEventListener('click', () => openNode(id))
    return chip
  }

  function render(descriptions, selected) {
    current = [descriptions, selected]
    const outgoing = descriptions.get(selected).references
    const incoming = demoNodes.filter(node => descriptions.get(node.id).references.includes(selected)).map(node => node.id)
    const adjacent = new Set([selected, ...outgoing, ...incoming])
    const visible = id => !neighborhood || adjacent.has(id)
    for (const [id, { element, title }] of nodes) {
      const name = descriptions.get(id).title
      title.textContent = name
      element.title = name
      element.hidden = !visible(id)
      element.setAttribute('aria-current', id === selected ? 'true' : 'false')
      element.classList.toggle('is-neighbor', adjacent.has(id))
    }

    const edgeElements = []
    for (const a of demoNodes) {
      if (!visible(a.id)) continue
      for (const linked of descriptions.get(a.id).references) {
        if (!visible(linked)) continue
        const b = byId.get(linked)
        const active = selected === a.id || selected === b.id
        const edge = document.createElementNS(SVG, 'path')
        edge.setAttribute('d', edgePath(a, b, descriptions.get(b.id).references.includes(a.id)))
        edge.setAttribute('class', active ? 'graph-edge active' : 'graph-edge')
        edge.setAttribute('marker-end', active ? 'url(#edge-active)' : 'url(#edge-normal)')
        edgeElements.push(edge)
      }
    }
    paths.replaceChildren(...edgeElements)
    const nodeCount = neighborhood ? adjacent.size : demoNodes.length
    graphCount.textContent = nodeCount + (nodeCount === 1 ? ' nodo' : ' nodos') + ' · ' +
      edgeElements.length + (edgeElements.length === 1 ? ' enlace' : ' enlaces')
    const count = outgoing.length + incoming.length
    connectionCount.textContent = count + (count === 1 ? ' conexión' : ' conexiones')
    const chips = [
      ...outgoing.map(id => connection(descriptions.get(id).title, id, 'out')),
      ...incoming.map(id => connection(descriptions.get(id).title, id, 'in')),
    ]
    if (!chips.length) {
      const empty = document.createElement('p')
      empty.textContent = 'Este documento aún no tiene conexiones.'
      chips.push(empty)
    }
    connections.replaceChildren(...chips)
  }

  return { render }
}
