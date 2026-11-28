import { useEffect, useMemo, useRef, useState } from 'react'
import MarkdownIt from 'markdown-it'
import { Badge } from '@astryxdesign/core/Badge'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CodeBlock } from '@astryxdesign/core/CodeBlock'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { HoverCard } from '@astryxdesign/core/HoverCard'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Text, Heading } from '@astryxdesign/core/Text'
import { TextInput } from '@astryxdesign/core/TextInput'
import { RefLink } from '../components/RefLink.jsx'
import { RecipeOrigins } from '../components/RecipeOrigins.jsx'
import { ReanchorDialog } from '../components/ReanchorDialog.jsx'
import { clojureLanguage } from '../code/clojureLanguage.js'
import { normalizePreviews } from '../projections/blockProvenance.js'
import { documentEmptyReason, emptyReasonText } from '../projections/projectionText.js'
import { useShell } from '../shell/ShellContext.js'
import { provenanceLabel } from '../graph/provenance.js'
import { refKind, refPath } from '../shell/refs.js'
import {
  codeHighlightLines,
  filterFiles,
  groupByFolder,
  propositionsOf,
  resolveDocLink,
  rowRef,
  supportedNodes,
  unplacedAnchors,
  worstStatus,
} from '../documents/documentModel.js'

// markdown-it without raw HTML: a document's own HTML is shown as text.
const md = new MarkdownIt({ html: false, linkify: true })

// How many files the browser lists before asking for a narrower filter.
const BROWSER_LIMIT = 300

// ---- Browser ------------------------------------------------------------------

// The project's documents (/api/files through the shell) filtered by path and
// kind, grouped by folder; each one a link that opens it here.
function DocumentBrowser() {
  const { files } = useShell()
  const [query, setQuery] = useState('')
  const [kind, setKind] = useState('all')
  const matching = useMemo(() => filterFiles(files, query, kind), [files, query, kind])
  const groups = useMemo(() => groupByFolder(matching.slice(0, BROWSER_LIMIT)), [matching])
  return (
    <VStack gap={3} padding={4} data-testid="document-browser" className="kimun-scroll">
      <HStack gap={3} vAlign="end" wrap="wrap">
        <TextInput label="Filtrar por ruta" value={query} onChange={setQuery} placeholder="docs/ guia" autoComplete="off" />
        <SegmentedControl label="Tipo" value={kind} onChange={setKind} size="sm">
          <SegmentedControlItem value="all" label="Todos" />
          <SegmentedControlItem value="markdown" label="Markdown" />
          <SegmentedControlItem value="code" label="Código" />
        </SegmentedControl>
      </HStack>
      <Text type="supporting" color="secondary">
        {matching.length} documentos
        {matching.length > BROWSER_LIMIT ? ` · se muestran ${BROWSER_LIMIT}; afina el filtro` : ''}
      </Text>
      {groups.length === 0 && <EmptyState title="Ningún documento" description="Ningún archivo del proyecto coincide con el filtro." />}
      {groups.map(group => (
        <VStack key={group.folder} gap={1} data-testid="document-folder" data-folder={group.folder}>
          <Text weight="semibold">{group.folder === '' ? '(raíz)' : group.folder + '/'}</Text>
          {group.files.map(f => (
            <RefLink
              key={f.path}
              refId={'doc:' + f.path}
              label={f.path.slice(group.folder ? group.folder.length + 1 : 0)}
              resolve={false}
            />
          ))}
        </VStack>
      ))}
    </VStack>
  )
}

// ---- Propositions out of anchors -------------------------------------------------

function End({ end }) {
  return end.ref ? <RefLink refId={end.ref} hasActions={false} /> : <Text type="supporting">{end.label}</Text>
}

// What is said about the anchor rows `rows`: one line per proposition, its
// ends as links.
function AnchorPropositions({ rows }) {
  const props = propositionsOf(rows)
  return (
    <VStack gap={1} data-testid="anchor-propositions">
      {props.map(p => (
        <HStack key={p.id} gap={1} vAlign="center" wrap="wrap">
          <End end={p.a} />
          <Badge label={p.relation} variant="neutral" />
          <End end={p.b} />
          {provenanceLabel(p) && (
            <Text type="supporting" color="secondary" data-testid="anchor-provenance">{provenanceLabel(p)}</Text>
          )}
        </HStack>
      ))}
    </VStack>
  )
}

// The anchors no block shows (the whole file, the broken ones), each with
// its status (on its link) and what is said about it. A changed or broken one
// that supports a node offers to anchor it again (principle 7) when
// `onReanchor` is given (a writable bridge).
function MarkingList({ title, rows, onReanchor }) {
  if (!rows.length) return null
  const byRef = new Map()
  for (const row of rows) {
    const ref = rowRef(row)
    if (!byRef.has(ref)) byRef.set(ref, [])
    byRef.get(ref).push(row)
  }
  return (
    <VStack gap={2} data-testid="document-marking">
      <Text weight="semibold">{title}</Text>
      {[...byRef.entries()].map(([ref, list]) => {
        const status = worstStatus(list)
        // Rows already re-anchored (another proposition replaces them) are reviewed.
        const nodes = supportedNodes(list.filter(r => !r.replaced && !r.pending))
        return (
          <div key={ref} className="kimun-doc-mark" data-status={status}>
            <VStack gap={1}>
              <RefLink refId={ref} />
              {list.some(r => r.pending) && <Text type="supporting" color="secondary" data-testid="doc-pending">{PENDING_LABEL}</Text>}
              <AnchorPropositions rows={list} />
              {onReanchor && status !== 'resolved' && nodes.length > 0 && (
                <HStack gap={2}>
                  <Button label="Anclar de nuevo" size="sm" variant="secondary" onClick={() => onReanchor({ oldRef: ref, nodes })} />
                </HStack>
              )}
            </VStack>
          </div>
        )
      })}
    </VStack>
  )
}

// ---- Reader -------------------------------------------------------------------------

// A re-anchored anchor found now but different from the seen commit.
const PENDING_LABEL = 'pendiente de marcar como visto'

// The anchor of rows `rows` that a review can re-anchor: the first changed or
// broken one not yet replaced nor pending (a pending one only waits to be
// marked as seen), with the nodes it supports; null when none.
function reviewable(rows = []) {
  const off = rows.find(r => !r.replaced && !r.pending && worstStatus([r]) !== 'resolved' && r['other-ref'])
  if (!off) return null
  const ref = rowRef(off)
  return { oldRef: ref, nodes: supportedNodes(rows.filter(r => !r.replaced && rowRef(r) === ref)) }
}

function MarkdownBlock({ block, focused, onReanchor }) {
  const status = worstStatus(block.anchors)
  const pending = (block.anchors ?? []).some(r => r.pending)
  const review = onReanchor ? reviewable(block.anchors) : null
  const html = useMemo(
    () => (block.kind === 'frontmatter' ? null : md.render(block.content ?? '')),
    [block.kind, block.content],
  )
  const body = html === null
    ? <pre className="kimun-doc-frontmatter">{block.content}</pre>
    : <div dangerouslySetInnerHTML={{ __html: html }} />
  const className = 'kimun-doc-block' + (status ? ' is-anchored' : '') + (focused ? ' is-focused' : '')
  const element = (
    <div
      className={className}
      data-testid="doc-block"
      data-block-id={block.id}
      data-status={status ?? undefined}
      data-lines={block.lines?.join('-')}
      tabIndex={status ? 0 : undefined}
    >
      {body}
      {pending && <Text type="supporting" color="secondary" data-testid="doc-pending">{PENDING_LABEL}</Text>}
      {review && (
        <HStack gap={2}>
          <Button label="Anclar de nuevo" size="sm" variant="secondary" onClick={() => onReanchor(review)} />
        </HStack>
      )}
    </div>
  )
  if (!status) return element
  return (
    <HoverCard content={<AnchorPropositions rows={block.anchors} />} label="Proposiciones de este tramo" placement="end" delay={150} hideDelay={300}>
      {element}
    </HoverCard>
  )
}

function DocumentReader({ path, focusRef, open }) {
  const { client, health } = useShell()
  // {oldRef, nodes} while the re-anchor dialog is open.
  const [reanchoring, setReanchoring] = useState(null)
  const [doc, setDoc] = useState(null)
  const [error, setError] = useState(null)
  const [generated, setGenerated] = useState(false)
  const [version, setVersion] = useState(0)
  const articleRef = useRef(null)

  useEffect(() => client?.onSaved(() => setVersion(v => v + 1)), [client])

  useEffect(() => {
    if (!client || !path) return undefined
    const controller = new AbortController()
    setError(null)
    client.getAuthorDocument(path, controller.signal).then(
      value => { if (!controller.signal.aborted) setDoc(value) },
      err => { if (!controller.signal.aborted) { setDoc(null); setError(err) } },
    )
    // resolve-ref says whether a recipe declares this path (`generated`).
    client.resolveRefCached('doc:' + path).then(
      value => { if (!controller.signal.aborted) setGenerated(Boolean(value?.generated)) },
      () => { if (!controller.signal.aborted) setGenerated(false) },
    )
    return () => controller.abort()
  }, [client, path, version])

  const focusedBlock = useMemo(
    () => (focusRef ? doc?.blocks?.find(b => (b.anchors ?? []).some(r => rowRef(r) === focusRef))?.id : null),
    [doc, focusRef],
  )
  useEffect(() => {
    if (!focusedBlock) return
    articleRef.current?.querySelector(`[data-block-id="${focusedBlock}"]`)?.scrollIntoView?.({ block: 'center' })
  }, [focusedBlock])

  // Relative links move to the linked document; external ones open a tab.
  const onClick = event => {
    const a = event.target.closest?.('a[href]')
    if (!a) return
    const href = a.getAttribute('href')
    const target = resolveDocLink(path, href)
    if (target) {
      event.preventDefault()
      open(null, 'doc:' + target, { where: event.shiftKey ? 'side' : 'here' })
    } else if (/^https?:/i.test(href)) {
      event.preventDefault()
      window.open(href, '_blank', 'noopener')
    }
  }

  const isMarkdown = doc?.kind === 'markdown'
  const anchors = doc?.anchors ?? []
  const loose = isMarkdown ? unplacedAnchors(doc) : anchors
  // Principle 8: an empty marking says whether the file is not there or has
  // nothing anchored in it.
  const emptyReason = documentEmptyReason({ doc, error })
  const codeLines = !isMarkdown && doc
    ? codeHighlightLines(anchors, { kind: doc.kind, line_count: doc['line-count'] })
    : []

  return (
    <VStack gap={0} data-testid="document-reader" data-path={path} style={{ flex: 1, minHeight: 0 }}>
      <div className="kimun-doc-toolbar">
        <HStack gap={2} vAlign="center" wrap="wrap">
          <RefLink refId={'doc:' + path} />
          <Badge label={`${anchors.length} anclajes`} variant={anchors.length ? 'info' : 'neutral'} />
          <Button
            label="Nodos del marcado"
            size="sm"
            variant="secondary"
            onClick={() => open('graph', 'doc:' + path, { where: 'side' })}
          />
          {generated && (
            <Button
              label="Qué lo generó"
              size="sm"
              variant="secondary"
              onClick={() => open('document', 'generated:' + path, { where: 'side' })}
            />
          )}
          <Button label="Abrir en IDE" size="sm" variant="ghost" onClick={() => open('ide', 'doc:' + path, { where: 'here' })} />
          <Button label="Documentos" size="sm" variant="ghost" onClick={() => open('document', '', { where: 'here' })} />
        </HStack>
      </div>
      <div className="kimun-scroll kimun-doc-scroll" ref={articleRef}>
        {emptyReason === 'archivo-inexistente' && (
          <EmptyState title={emptyReasonText(emptyReason)} description={`No hay un archivo ${path} en el proyecto.`} data-testid="document-empty-reason" />
        )}
        {error && emptyReason !== 'archivo-inexistente' && <Banner status="error" title="No se pudo leer el documento" description={error.message} />}
        {!doc && !error && <Text color="secondary">Leyendo {path}…</Text>}
        {doc && (
          <VStack gap={4}>
            {emptyReason === 'sin-marcado' && (
              <Text color="secondary" data-testid="document-empty-reason">{emptyReasonText(emptyReason)}</Text>
            )}
            <MarkingList
              title={isMarkdown ? 'Marcado sin tramo (archivo entero o roto)' : 'Marcado'}
              rows={loose}
              onReanchor={isMarkdown && health?.writable ? setReanchoring : undefined}
            />
            {isMarkdown ? (
              <article className="kimun-doc-markdown" data-testid="document-markdown" onClick={onClick}>
                {doc.blocks.map(block => (
                  <MarkdownBlock
                    key={block.id}
                    block={block}
                    focused={block.id === focusedBlock}
                    onReanchor={health?.writable ? setReanchoring : undefined}
                  />
                ))}
              </article>
            ) : (
              <CodeBlock
                code={doc.content}
                language={doc.kind === 'clojure' ? clojureLanguage : 'plaintext'}
                title={doc.path}
                hasLineNumbers
                highlightLines={codeLines}
                width="100%"
                size="sm"
                data-testid="document-code"
              />
            )}
          </VStack>
        )}
      </div>
      {reanchoring && doc && (
        <ReanchorDialog
          client={client}
          doc={doc}
          oldRef={reanchoring.oldRef}
          nodes={reanchoring.nodes}
          onClose={() => setReanchoring(null)}
          onDone={() => setReanchoring(null)}
        />
      )}
    </VStack>
  )
}

// ---- What generated a file ------------------------------------------------------------

function GeneratedOrigins({ path, open }) {
  const { client } = useShell()
  const [recipe, setRecipe] = useState(undefined)
  const [error, setError] = useState(null)
  useEffect(() => {
    if (!client || !path) return undefined
    const controller = new AbortController()
    setError(null)
    setRecipe(undefined)
    client.listPreviews({ path, signal: controller.signal }).then(
      files => { if (!controller.signal.aborted) setRecipe(normalizePreviews(files ?? []).find(f => f.path === path) ?? null) },
      err => { if (!controller.signal.aborted) setError(err) },
    )
    return () => controller.abort()
  }, [client, path])
  return (
    <VStack gap={3} padding={4} className="kimun-scroll" data-testid="document-generated">
      <HStack gap={2} vAlign="center" wrap="wrap">
        <Heading level={3}>Qué lo generó</Heading>
        <Button label="Leer el archivo" size="sm" variant="ghost" onClick={() => open('document', 'doc:' + path, { where: 'here' })} />
      </HStack>
      {error && <Banner status="error" title="No se pudo previsualizar la receta" description={error.message} />}
      {recipe === undefined && !error && <Text color="secondary">Corriendo la receta de {path}…</Text>}
      {recipe === null && <EmptyState title="Sin receta" description={`Ninguna receta declara ${path}.`} />}
      {recipe && <RecipeOrigins recipe={recipe} onOpenOrigin={ref => open('document', ref, { where: 'here' })} />}
    </VStack>
  )
}

// The document view (docs/v2/drafts/diseno-vistas-y-grafo.md §3.5): with no
// reference, the browser; a doc: or at: reference reads the file with its
// marking highlighted (an at: one centres its block); a generated: one shows
// the recipe and the origin of each block.
export function DocumentView({ ref, open }) {
  const kind = refKind(ref)
  if (kind === 'generated') return <GeneratedOrigins path={refPath(ref)} open={open} />
  if (kind === 'doc' || kind === 'anchor') {
    return <DocumentReader path={refPath(ref)} focusRef={kind === 'anchor' ? ref : null} open={open} />
  }
  return <DocumentBrowser />
}
