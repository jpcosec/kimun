import { useEffect, useMemo, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { CodeBlock, Code } from '@astryxdesign/core/CodeBlock'
import { Divider } from '@astryxdesign/core/Divider'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Icon } from '@astryxdesign/core/Icon'
import {
  Layout,
  LayoutContent,
  LayoutPanel,
  HStack,
  VStack,
  StackItem,
} from '@astryxdesign/core/Layout'
import { List, ListItem } from '@astryxdesign/core/List'
import { MetadataList, MetadataListItem } from '@astryxdesign/core/MetadataList'
import { ResizeHandle, useResizable } from '@astryxdesign/core/Resizable'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Switch } from '@astryxdesign/core/Switch'
import { TabList, Tab } from '@astryxdesign/core/TabList'
import { Text, Heading } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { TextInput } from '@astryxdesign/core/TextInput'
import { Toolbar } from '@astryxdesign/core/Toolbar'
import { TreeList } from '@astryxdesign/core/TreeList'
import {
  FolderIcon,
  DocumentTextIcon,
  CodeBracketIcon,
  PlayIcon,
  PencilSquareIcon,
} from '@heroicons/react/24/outline'
import { highlightedLines, lineRangeText } from '../code/clojureHighlight.js'
import { clojureLanguage } from '../code/clojureLanguage.js'
import { anchorBadge, anchorRange } from '../services/kimunClient.js'
import { formatAnchorTitle, formatLocator } from '../services/authoringService.js'

const STATUS_META = {
  resolved: { label: 'Resuelto', variant: 'success' },
  anchored: { label: 'Vigente', variant: 'success' },
  mutated: { label: 'Cambió', variant: 'warning' },
  ambiguous: { label: 'Ambiguo', variant: 'warning' },
  missing: { label: 'Sin coincidencia', variant: 'error' },
  unsupported: { label: 'Sin soporte', variant: 'neutral' },
  unknown: { label: 'Desconocido', variant: 'neutral' },
}

const REPL_PRESETS = [
  { label: 'Resumen BD', code: '(summary)' },
  { label: 'Tipos', code: '(types)' },
  { label: 'Validar tipos', code: '(check-types)' },
  { label: 'Datalog :entity/types', code: '(q [:find ?id ?t :where [?e :entity/id ?id] [?e :entity/types ?t]])' },
  { label: 'Catálogo SDK', code: '(sdk-catalog)' },
]

function matchesKindFilter(file, filter) {
  if (filter === 'clojure') return file.kind === 'clojure'
  if (filter === 'markdown') return file.kind === 'markdown'
  if (filter === 'governed') return file.path.startsWith('kimun/')
  return true
}

function buildFileTree(files, selectedPath, filterText, onSelectFile) {
  const root = { dirs: new Map(), files: [] }
  const expandThreshold = filterText.trim().length > 0 || files.length <= 60
  const capped = files.slice(0, 260)

  for (const file of capped) {
    const parts = file.path.split('/')
    let node = root
    for (let i = 0; i < parts.length - 1; i++) {
      const seg = parts[i]
      if (!node.dirs.has(seg)) {
        node.dirs.set(seg, {
          name: seg,
          path: parts.slice(0, i + 1).join('/'),
          dirs: new Map(),
          files: [],
        })
      }
      node = node.dirs.get(seg)
    }
    node.files.push(file)
  }

  function toTreeItems(dirNode) {
    const dirItems = Array.from(dirNode.dirs.values())
      .sort((a, b) => a.name.localeCompare(b.name))
      .map(sub => {
        const containsSelected = selectedPath?.startsWith(sub.path + '/')
        return {
          id: 'dir:' + sub.path,
          label: <Text maxLines={1} weight="medium">{sub.name}</Text>,
          startContent: <Icon icon={FolderIcon} size="xsm" />,
          isExpanded: Boolean(expandThreshold || containsSelected),
          children: toTreeItems(sub),
        }
      })

    const fileItems = dirNode.files
      .sort((a, b) => a.path.localeCompare(b.path))
      .map(file => {
        const name = file.path.split('/').pop()
        return {
          id: file.path,
          label: <Text maxLines={1}>{name}</Text>,
          startContent: (
            <Icon
              icon={file.kind === 'clojure' ? CodeBracketIcon : DocumentTextIcon}
              size="xsm"
            />
          ),
          isSelected: file.path === selectedPath,
          onClick: () => onSelectFile(file.path),
        }
      })

    return [...dirItems, ...fileItems]
  }

  return toTreeItems(root)
}

function astNodesToTree(compact) {
  const nodes = compact?.nodes ?? []
  return nodes.map((node, index) => {
    const [s, e] = Array.isArray(node.lines) ? node.lines : [0, 0]
    const spanText = `L${s + 1}–${e}`
    const title = node.kind === 'compacted-run'
      ? `Compactado (${node.count}× ${node['block-kind']})`
      : node.title
        ? `${node.kind}: ${node.title}`
        : String(node.kind)
    return {
      id: `ast-${index}`,
      label: <Text maxLines={1}>{title}</Text>,
      endContent: <Badge label={spanText} variant="neutral" />,
    }
  })
}

export function IdeWorkspace({
  client,
  health,
  files,
  selectedPath,
  onSelectPath,
  highlightRange,
  onHighlightRange,
  initialReplCode,
  onOpenAuthor,
  onOpenGraph,
}) {
  const [search, setSearch] = useState('')
  const [kindFilter, setKindFilter] = useState('all')
  const [centerTab, setCenterTab] = useState('code')
  const [fileData, setFileData] = useState(null)
  const [fileError, setFileError] = useState(null)
  const [anchors, setAnchors] = useState([])
  const [selectedAnchorIdx, setSelectedAnchorIdx] = useState(0)
  const [astCompact, setAstCompact] = useState(null)
  const [aboutProps, setAboutProps] = useState(null)

  const [replCode, setReplCode] = useState(initialReplCode || '(summary)')
  const [replWrite, setReplWrite] = useState(Boolean(health?.writable))
  const [replBusy, setReplBusy] = useState(false)
  const [replHistory, setReplHistory] = useState([])

  const leftPane = useResizable({ defaultSize: 270, minSize: 200, maxSize: 420 })
  const rightPane = useResizable({ defaultSize: 290, minSize: 220, maxSize: 440 })
  const replPane = useResizable({ direction: 'vertical', defaultSize: 210, minSize: 120, maxSize: 420 })

  useEffect(() => {
    if (initialReplCode) setReplCode(initialReplCode)
  }, [initialReplCode])

  const filteredFiles = useMemo(() => {
    const term = search.trim().toLowerCase()
    return (files ?? []).filter(file => {
      if (!matchesKindFilter(file, kindFilter)) return false
      if (term && !file.path.toLowerCase().includes(term)) return false
      return true
    })
  }, [files, search, kindFilter])

  const treeItems = useMemo(
    () => buildFileTree(filteredFiles, selectedPath, search, path => {
      onSelectPath(path)
      onHighlightRange(null)
    }),
    [filteredFiles, selectedPath, search, onSelectPath, onHighlightRange],
  )

  useEffect(() => {
    if (!selectedPath) {
      setFileData(null)
      setAnchors([])
      setAstCompact(null)
      setAboutProps(null)
      return undefined
    }
    const controller = new AbortController()
    setFileError(null)
    setAstCompact(null)
    setAboutProps(null)
    Promise.all([
      client.readFile(selectedPath, controller.signal),
      client.listAnchors(selectedPath, { signal: controller.signal }),
    ]).then(([f, ancs]) => {
      if (controller.signal.aborted) return
      setFileData(f)
      setAnchors(ancs ?? [])
      setSelectedAnchorIdx(0)
    }).catch(err => {
      if (!controller.signal.aborted) setFileError(err.message)
    })

    Promise.all([
      client.evalSexpr(`(compact-ast ${JSON.stringify(selectedPath)})`, { signal: controller.signal }).catch(() => null),
      client.evalSexpr(`(about-path ${JSON.stringify(selectedPath)})`, { signal: controller.signal }).catch(() => null),
    ]).then(([compactEnv, aboutEnv]) => {
      if (controller.signal.aborted) return
      setAstCompact(compactEnv?.value ?? null)
      setAboutProps(aboutEnv?.value ?? null)
    })
    return () => controller.abort()
  }, [client, selectedPath])

  useEffect(() => {
    if (highlightRange && anchors.length) {
      const idx = anchors.findIndex(item => {
        const r = anchorRange(item, fileData)
        return r && r[0] === highlightRange[0] && r[1] === highlightRange[1]
      })
      if (idx >= 0) {
        setSelectedAnchorIdx(idx)
        setCenterTab('anchors')
      }
    }
  }, [highlightRange, anchors, fileData])

  const activeAnchor = anchors[selectedAnchorIdx]
  const activeRange = highlightRange
    ?? (centerTab === 'anchors' && activeAnchor ? anchorRange(activeAnchor, fileData) : undefined)
  const activeLines = activeRange
    ? highlightedLines(activeRange[0], activeRange[1], fileData?.line_count)
    : []

  async function runRepl(exprText) {
    const code = (exprText ?? replCode).trim()
    if (!code || replBusy) return
    setReplBusy(true)
    try {
      const res = await client.evalSexpr(code, { write: Boolean(replWrite && health?.writable) })
      setReplHistory(prev => [
        { id: Date.now() + Math.random(), code, ok: true, result: res },
        ...prev.slice(0, 19),
      ])
    } catch (err) {
      setReplHistory(prev => [
        { id: Date.now() + Math.random(), code, ok: false, error: err.message },
        ...prev.slice(0, 19),
      ])
    } finally {
      setReplBusy(false)
    }
  }

  return (
    <Layout
      height="fill"
      start={(
        <>
          <LayoutPanel
            resizable={leftPane.props}
            hasDivider
            padding={3}
            label="Explorador de archivos"
          >
            <VStack gap={3}>
              <TextInput
                label="Buscar archivo"
                isLabelHidden
                placeholder="Filtrar ruta…"
                startIcon="search"
                hasClear
                value={search}
                onChange={setSearch}
                size="sm"
              />
              <SegmentedControl
                label="Filtro de archivos"
                value={kindFilter}
                onChange={setKindFilter}
                size="sm"
                layout="fill"
              >
                <SegmentedControlItem value="all" label="Todos" />
                <SegmentedControlItem value="clojure" label="Clj" />
                <SegmentedControlItem value="governed" label="kimun/" />
                <SegmentedControlItem value="markdown" label="Md" />
              </SegmentedControl>
              <Text type="supporting" color="secondary">
                {filteredFiles.length > 260
                  ? `Mostrando 260 de ${filteredFiles.length} archivos (filtra para acotar)`
                  : `${filteredFiles.length} archivos`}
              </Text>
              <TreeList
                density="compact"
                items={treeItems}
                aria-label="Árbol de archivos del proyecto"
              />
            </VStack>
          </LayoutPanel>
          <ResizeHandle direction="horizontal" hasDivider resizable={leftPane.props} label="Redimensionar explorador" />
        </>
      )}
      content={(
        <LayoutContent padding={3}>
          <VStack gap={3} className="kimun-shell-fill">
            <div className="kimun-scroll" style={{ flex: 1 }}>
              {fileError && (
                <Card padding={3}>
                  <Text color="error">{fileError}</Text>
                </Card>
              )}
              {!selectedPath && !fileError && (
                <EmptyState
                  title="Selecciona un archivo del explorador"
                  description="Explora código Clojure, Markdown, anclajes declarados y AST compactado o ejecuta S-expressions abajo."
                />
              )}
              {selectedPath && fileData && (
                <VStack gap={3}>
                  <Toolbar
                    label="Acciones del archivo"
                    size="sm"
                    startContent={(
                      <HStack gap={2} vAlign="center">
                        <Heading level={2}>{fileData.path}</Heading>
                        <Badge label={fileData.kind} variant={fileData.kind === 'clojure' ? 'blue' : 'neutral'} />
                        {activeLines.length > 0 && (
                          <Badge label={lineRangeText(activeLines[0], activeLines[activeLines.length - 1])} variant="info" />
                        )}
                      </HStack>
                    )}
                    endContent={(
                      <TabList value={centerTab} onChange={setCenterTab} size="sm">
                        <Tab value="code" label="Código & AST" />
                        <Tab value="anchors" label={`Anchorings (${anchors.length})`} />
                        <Tab value="about" label="Proposiciones" />
                      </TabList>
                    )}
                  />

                  <CodeBlock
                    code={fileData.content}
                    language={fileData.kind === 'clojure' ? clojureLanguage : fileData.kind === 'markdown' ? 'markdown' : 'plaintext'}
                    title={fileData.path}
                    hasLineNumbers
                    highlightLines={activeLines}
                    width="100%"
                    maxHeight="40dvh"
                    size="sm"
                    data-testid="ide-code-viewer"
                  />

                  {centerTab === 'code' && astCompact && (
                    <Card padding={3}>
                      <VStack gap={2}>
                        <HStack gap={2} vAlign="center">
                          <Heading level={3}>AST Compactado</Heading>
                          <Badge
                            label={`${astCompact['compacted-nodes'] ?? 0} / ${astCompact['original-blocks'] ?? 0} nodos`}
                            variant="info"
                          />
                        </HStack>
                        <TreeList density="compact" items={astNodesToTree(astCompact)} />
                      </VStack>
                    </Card>
                  )}

                  {centerTab === 'anchors' && (
                    <Card padding={3}>
                      <VStack gap={3}>
                        {anchors.length === 0 ? (
                          <EmptyState
                            isCompact
                            title="Sin anclajes declarados"
                            description="Este archivo no tiene declaraciones (at ...) en kimun/*.clj."
                          />
                        ) : (
                          <>
                            <List hasDividers>
                              {anchors.map((item, idx) => {
                                const badge = anchorBadge(item)
                                const meta = STATUS_META[badge] ?? STATUS_META.unknown
                                return (
                                  <ListItem
                                    key={`${item.proposition}:${item.role}:${idx}`}
                                    label={formatAnchorTitle(item)}
                                    description={item['declared-at'] ? `${item['declared-at'].file}:${item['declared-at'].line}` : undefined}
                                    endContent={<Badge label={meta.label} variant={meta.variant} />}
                                    isSelected={idx === selectedAnchorIdx}
                                    onClick={() => {
                                      setSelectedAnchorIdx(idx)
                                      onHighlightRange(null)
                                    }}
                                  />
                                )
                              })}
                            </List>
                            {activeAnchor && (
                              <CodeBlock
                                code={JSON.stringify(activeAnchor.anchor ?? null, null, 2)}
                                language="json"
                                title={`Localizador · ${formatLocator(activeAnchor.anchor?.locator)}`}
                                width="100%"
                                size="sm"
                              />
                            )}
                          </>
                        )}
                      </VStack>
                    </Card>
                  )}

                  {centerTab === 'about' && (
                    <Card padding={3}>
                      <CodeBlock
                        code={JSON.stringify(aboutProps ?? { results: [] }, null, 2)}
                        language="json"
                        title="Proposiciones asociadas (about-path)"
                        width="100%"
                        maxHeight="260px"
                        size="sm"
                      />
                    </Card>
                  )}
                </VStack>
              )}
            </div>

            <ResizeHandle
              direction="vertical"
              isReversed
              hasDivider
              resizable={replPane.props}
              label="Redimensionar consola S-expression"
            />
            <div style={{ height: replPane.size, minHeight: 120, overflow: 'auto' }} data-testid="repl-console">
              <VStack gap={2}>
                <Toolbar
                  label="Consola Clojure S-expressions"
                  size="sm"
                  startContent={(
                    <HStack gap={1} vAlign="center">
                      <Text weight="semibold">Consola S-expr</Text>
                      {REPL_PRESETS.map(preset => (
                        <Button
                          key={preset.label}
                          label={preset.label}
                          size="sm"
                          variant="ghost"
                          onClick={() => {
                            setReplCode(preset.code)
                            runRepl(preset.code)
                          }}
                        />
                      ))}
                    </HStack>
                  )}
                  endContent={(
                    <HStack gap={2} vAlign="center">
                      <Switch
                        label="Escritura"
                        size="sm"
                        value={Boolean(replWrite && health?.writable)}
                        isDisabled={!health?.writable}
                        onChange={setReplWrite}
                      />
                      <Button
                        label={replBusy ? 'Evaluando…' : 'Evaluar'}
                        variant="primary"
                        size="sm"
                        isLoading={replBusy}
                        icon={<Icon icon={PlayIcon} size="sm" />}
                        onClick={() => runRepl()}
                      />
                    </HStack>
                  )}
                />
                <TextArea
                  label="Expresión S-expr"
                  isLabelHidden
                  placeholder="(q [:find ?e ?t :where [?e :entity/types ?t]]) o (decompose-doc &quot;README.md&quot;)"
                  rows={2}
                  width="100%"
                  className="kimun-mono-textarea"
                  value={replCode}
                  onChange={setReplCode}
                  data-testid="repl-input"
                />
                {replHistory.map(entry => (
                  <Card key={entry.id} padding={2}>
                    <VStack gap={1}>
                      <HStack gap={2} vAlign="center">
                        <Badge label={entry.ok ? 'OK' : 'Error'} variant={entry.ok ? 'success' : 'error'} />
                        <Code>{entry.code}</Code>
                      </HStack>
                      <CodeBlock
                        code={entry.ok ? JSON.stringify(entry.result?.value ?? entry.result, null, 2) : entry.error}
                        language={entry.ok ? 'json' : 'plaintext'}
                        width="100%"
                        maxHeight="160px"
                        size="sm"
                      />
                    </VStack>
                  </Card>
                ))}
              </VStack>
            </div>
          </VStack>
        </LayoutContent>
      )}
      end={(
        <>
          <ResizeHandle direction="horizontal" isReversed hasDivider resizable={rightPane.props} label="Redimensionar inspector" />
          <LayoutPanel resizable={rightPane.props} hasDivider padding={3} label="Inspector de archivo">
            <VStack gap={3}>
              <Heading level={3}>Propiedades</Heading>
              {fileData ? (
                <>
                  <MetadataList>
                    <MetadataListItem label="Ruta"><Code>{fileData.path}</Code></MetadataListItem>
                    <MetadataListItem label="Clase">{fileData.kind}</MetadataListItem>
                    <MetadataListItem label="Líneas">{fileData.line_count}</MetadataListItem>
                    <MetadataListItem label="Anclajes">{anchors.length}</MetadataListItem>
                    {astCompact && (
                      <MetadataListItem label="AST">
                        {astCompact['compacted-nodes']} / {astCompact['original-blocks']} bloques
                      </MetadataListItem>
                    )}
                  </MetadataList>
                  <Divider />
                  <VStack gap={2}>
                    <Button
                      label="Abrir en Autoría"
                      variant="primary"
                      size="sm"
                      icon={<Icon icon={PencilSquareIcon} size="sm" />}
                      onClick={() => onOpenAuthor(fileData.path)}
                    />
                    <Button
                      label="Ver nodos en Grafo BD"
                      variant="secondary"
                      size="sm"
                      onClick={onOpenGraph}
                    />
                  </VStack>
                </>
              ) : (
                <Text type="supporting" color="secondary">
                  Selecciona un archivo para inspeccionar su metadata, anclajes y AST compactado.
                </Text>
              )}
            </VStack>
          </LayoutPanel>
        </>
      )}
    />
  )
}
