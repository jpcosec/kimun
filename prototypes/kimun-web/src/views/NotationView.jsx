import { useCallback, useEffect, useMemo, useState } from 'react'
import ELK from 'elkjs/lib/elk.bundled.js'
import { Badge } from '@astryxdesign/core/Badge'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { VStack } from '@astryxdesign/core/Layout'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Selector } from '@astryxdesign/core/Selector'
import { Text } from '@astryxdesign/core/Text'
import { useShell } from '../shell/ShellContext.js'
import { viewRequest } from '../graph/toFlowElements.js'
import { exportSvg } from '../notation/notation-svg.mjs'
import { sceneFor } from '../notation/notation.mjs'
import { lookedSummary, lostOnReturn, projectionLine } from '../projections/projectionText.js'
import '../notation/notation.css'

let elkInstance
function elk() {
  elkInstance ??= new ELK()
  return elkInstance
}

// The notations /api/view/export can turn into a specIR spec (export-spec in
// kimun.kernel.query.views); the others answer export/unsupported.
export const EXPORTABLE = ['statechart', 'uml-class', 'component', 'activity']

// What enters the drawing for reference `ref`: a declared view by name, the
// dotted hierarchy under the reference, or its neighbourhood (the same focus
// spec the graph view builds, with every edge between its nodes: a notation
// draws what it links, such as the transitions between states at the same
// distance from the focus).
export function notationRequest(ref, { scope = 'focus', depth = 1 } = {}) {
  if (!ref) return null
  if (ref.startsWith('view:')) return ref.slice(5)
  if (scope === 'hierarchy') return { hierarchy: ref.startsWith('term:') ? ref.slice(5) : ref }
  return viewRequest({ ref, baseSpec: null, controls: { depth, direction: 'both', allEdges: true }, query: '', touched: false })
}

// The notation a reference is drawn with until one is picked: `hierarchy` for
// a hierarchy (a declared view whose spec is one, or the hierarchy scope),
// `component` otherwise (kimun.lib.notation.notation/default-id).
export function defaultNotation(request, views = []) {
  const spec = typeof request === 'string' ? views.find(v => v.name === request)?.spec : request
  return spec && 'hierarchy' in spec ? 'hierarchy' : 'component'
}

// The "Miré: …" line of a drawn view: the :looked render-view answers, with
// the spec it drew (a declared view's spec comes from `views`) and how many
// edges the view had (the drawn lines, nest links aside, plus the skipped).
export function notationLooked(view, views = []) {
  if (!view?.looked) return null
  const spec = typeof view.spec === 'string' ? (views.find(v => v.name === view.spec)?.spec ?? {}) : (view.spec ?? {})
  const edges = (view.links ?? []).filter(l => l.order !== 0).length + (view.skipped ?? []).length
  return lookedSummary(view.looked, { spec, edges })
}

function fileName(ref, notation, ext) {
  const base = String(ref || 'vista').replace(/^[a-z]+:/, '').replace(/[^\w.-]+/g, '_').slice(0, 80) || 'vista'
  return `${base}.${notation}.${ext}`
}

function download(text, name, type) {
  const url = URL.createObjectURL(new Blob([text], { type }))
  const a = document.createElement('a')
  a.href = url
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

// The notation view (docs/v2/drafts/diseno-vistas-y-grafo.md §3.3, §3.5): the
// same view as the graph (a focus, `view:name` or a dotted hierarchy) drawn
// with a notation by the drawing modules migrated from graph_ui
// (src/notation/). /api/view resolves the notation (contract §11) and
// notation-svg.mjs lays it out with elkjs and draws the SVG. A click on a node
// opens its reference at the side, in its natural view.
export function NotationView({ ref, open }) {
  const { client } = useShell()
  const [catalog, setCatalog] = useState([])
  const [views, setViews] = useState(null)
  const [picked, setPicked] = useState(null)
  const [scope, setScope] = useState('focus')
  const [depth, setDepth] = useState(1)
  const [result, setResult] = useState(null)
  const [error, setError] = useState(null)
  const [exportError, setExportError] = useState(null)
  const [exportLost, setExportLost] = useState(null)
  const [loading, setLoading] = useState(false)

  // A new reference starts over: the picked notation and the scope go back
  // to their defaults.
  const [seenRef, setSeenRef] = useState(ref)
  if (seenRef !== ref) {
    setSeenRef(ref)
    setPicked(null)
    setScope('focus')
    setResult(null)
  }

  useEffect(() => {
    if (!client) return undefined
    const controller = new AbortController()
    client.notations(controller.signal).then(setCatalog, () => setCatalog([]))
    client.listViews(controller.signal).then(setViews, () => setViews([]))
    return () => controller.abort()
  }, [client])

  const isView = typeof ref === 'string' && ref.startsWith('view:')
  const request = useMemo(() => notationRequest(ref, { scope, depth }), [ref, scope, depth])
  const requestKey = JSON.stringify(request)
  // A declared view waits for the list of views to know its default.
  const notation = picked ?? (request === null || (isView && views === null) ? null : defaultNotation(request, views ?? []))

  useEffect(() => {
    if (!client || request === null || !notation) return undefined
    const controller = new AbortController()
    setLoading(true)
    setError(null)
    setExportError(null)
    setExportLost(null)
    client.renderView(request, notation, controller.signal)
      .then(async view => {
        const title = view.title || (typeof request === 'string' ? request : ref)
        const svg = await exportSvg(view, { elk: elk(), title })
        if (controller.signal.aborted) return
        const { notices } = sceneFor(view, { canvas: null })
        setResult({ view, svg, notices: notices ?? [] })
        setLoading(false)
      })
      .catch(err => {
        if (controller.signal.aborted) return
        setError(err)
        setResult(null)
        setLoading(false)
      })
    return () => controller.abort()
  }, [client, requestKey, notation]) // requestKey stands for request

  const onClick = useCallback(event => {
    const g = event.target.closest?.('.nv-node')
    const id = g?.getAttribute('data-id')
    if (!id) return
    const node = result?.view.nodes.find(n => n.id === id)
    if (!node || node.kind === 'group') return
    open(null, id, { where: 'side' })
  }, [open, result])

  const exportable = EXPORTABLE.includes(notation)
  const downloadYaml = async () => {
    setExportError(null)
    setExportLost(null)
    try {
      const { yaml, lost } = await client.exportSpec(request, notation)
      download(yaml, fileName(ref, notation, 'yaml'), 'application/yaml')
      setExportLost(lost)
    } catch (err) {
      setExportError(err)
    }
  }

  if (!ref) {
    return (
      <VStack gap={3} padding={4}>
        <EmptyState title="Elige qué dibujar" description="Abre un término, un documento o una vista declarada y elige «Ver como notación» en el grafo." />
      </VStack>
    )
  }

  const nodeCount = result?.view.nodes.length ?? 0
  const rules = projectionLine(result?.view.projection)
  const lostLine = lostOnReturn(exportLost)
  const looked = notationLooked(result?.view, views ?? [])

  return (
    <VStack gap={2} padding={3} className="kimun-shell-fill" data-testid="notation-view">
      <div className="kimun-graph-controls" data-testid="notation-controls">
        <Selector
          label="Notación"
          placeholder="Notación…"
          options={catalog.map(n => ({ value: n.id, label: n.title }))}
          value={notation}
          onChange={v => v && setPicked(v)}
          width={220}
          size="sm"
        />
        {!isView && (
          <SegmentedControl label="Qué entra" value={scope} onChange={setScope} size="sm">
            <SegmentedControlItem value="focus" label="Vecindad" />
            <SegmentedControlItem value="hierarchy" label="Jerarquía" />
          </SegmentedControl>
        )}
        {!isView && scope === 'focus' && (
          <SegmentedControl label="Profundidad" value={String(depth)} onChange={v => setDepth(Number(v))} size="sm">
            {[1, 2, 3, 4].map(d => <SegmentedControlItem key={d} value={String(d)} label={String(d)} />)}
          </SegmentedControl>
        )}
        <Badge label={`${nodeCount} nodos · ${result?.view.links.length ?? 0} links`} variant={loading ? 'neutral' : 'info'} />
        <Button
          label="Descargar SVG"
          size="sm"
          variant="secondary"
          isDisabled={!result}
          onClick={() => download(result.svg, fileName(ref, notation, 'svg'), 'image/svg+xml')}
        />
        <Button
          label="Descargar spec YAML"
          size="sm"
          variant="secondary"
          isDisabled={!result || !exportable}
          tooltip={exportable ? undefined : `La notación ${notation ?? ''} no se exporta a specIR (solo ${EXPORTABLE.join(', ')})`}
          onClick={downloadYaml}
        />
      </div>
      {error && (
        <Banner status="error" title="No se pudo dibujar la vista con esta notación" description={error.message} data-testid="notation-error" />
      )}
      {exportError && (
        <Banner status="error" title="No se pudo exportar el spec" description={exportError.message} />
      )}
      {result?.notices.map(n => <Banner key={n} status="warning" title={n} />)}
      {rules && (
        <Text type="supporting" color="secondary" data-testid="notation-projection">{rules}</Text>
      )}
      {looked && (
        <Text type="supporting" color="secondary" data-testid="notation-looked">{looked}</Text>
      )}
      {lostLine && (
        <Text type="supporting" color="secondary" data-testid="notation-export-lost">{lostLine}</Text>
      )}
      {result && nodeCount === 0 && <EmptyState title="La vista no tiene nodos" description="Prueba con más profundidad u otra referencia." />}
      {result && nodeCount > 0 && (
        <div
          className="kimun-notation-canvas"
          data-testid="notation-canvas"
          onClick={onClick}
          // The SVG comes from exportSvg, which escapes every label and id.
          dangerouslySetInnerHTML={{ __html: result.svg }}
        />
      )}
    </VStack>
  )
}
