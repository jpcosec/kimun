import { useCallback, useEffect, useMemo, useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { CodeBlock, Code } from '@astryxdesign/core/CodeBlock'
import { Divider } from '@astryxdesign/core/Divider'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import {
  Layout,
  LayoutContent,
  LayoutPanel,
  HStack,
  VStack,
} from '@astryxdesign/core/Layout'
import { List, ListItem } from '@astryxdesign/core/List'
import { MetadataList, MetadataListItem } from '@astryxdesign/core/MetadataList'
import { ResizeHandle, useResizable } from '@astryxdesign/core/Resizable'
import { SegmentedControl, SegmentedControlItem } from '@astryxdesign/core/SegmentedControl'
import { Selector } from '@astryxdesign/core/Selector'
import { Switch } from '@astryxdesign/core/Switch'
import { TabList, Tab } from '@astryxdesign/core/TabList'
import { Text, Heading } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { TextInput } from '@astryxdesign/core/TextInput'
import { useToast } from '@astryxdesign/core/Toast'
import { Toolbar } from '@astryxdesign/core/Toolbar'
import {
  RichTextEditor,
  RichTextEditorToolbar,
  markdownToEditorStateJSON,
  editorStateJSONToMarkdown,
} from '@astryxdesign/richtext'
import { clojureLanguage } from '../code/clojureLanguage.js'
import {
  buildTypeOfForm,
  formatLocator,
  insertBlockAfter,
  moveBlock,
  removeBlock,
  updateBlockContent,
} from '../services/authoringService.js'

const PROSE_KINDS = new Set(['paragraph', 'quote', 'list'])

// Where a clash sits in the version that was read: `base-from`/`base-to` are
// 0-based, end exclusive; equal values mean both sides inserted there.
export function conflictRange(c) {
  const from = Number(c?.['base-from'] ?? 0)
  const to = Number(c?.['base-to'] ?? from)
  if (to <= from) return `Inserción antes de la línea ${from + 1} de la versión que abriste`
  if (to === from + 1) return `Línea ${from + 1} de la versión que abriste`
  return `Líneas ${from + 1}–${to} de la versión que abriste`
}

function BlockRichEditor({ cacheKey, label, initialMarkdown, writable, onMarkdownChange }) {
  const defaultValue = useMemo(() => {
    try {
      return { ok: true, json: markdownToEditorStateJSON(initialMarkdown || '') }
    } catch {
      return { ok: false, json: null }
    }
  }, [cacheKey])

  if (!defaultValue.ok) {
    return (
      <TextArea
        label={label}
        rows={8}
        width="100%"
        value={initialMarkdown}
        isReadOnly={!writable}
        onChange={onMarkdownChange}
      />
    )
  }

  return (
    <RichTextEditor
      key={cacheKey}
      label={label}
      defaultValue={defaultValue.json}
      toolbar={<RichTextEditorToolbar />}
      width="100%"
      minHeight="10rem"
      isReadOnly={!writable}
      onChange={editorState => {
        try {
          const md = editorStateJSONToMarkdown(JSON.stringify(editorState.toJSON()))
          onMarkdownChange(md)
        } catch {
          // Keep previous block markdown if transient editor serialization throws.
        }
      }}
    />
  )
}

export function AuthorWorkspace({
  client,
  health,
  files,
  selectedPath,
  onSelectPath,
  onDataChanged,
}) {
  const showToast = useToast()
  const writable = Boolean(health?.writable)

  const [doc, setDoc] = useState(null)
  const [blocks, setBlocks] = useState([])
  const [fullContent, setFullContent] = useState('')
  const [activeBlockId, setActiveBlockId] = useState(null)
  const [leftTab, setLeftTab] = useState('blocks')
  const [editScope, setEditScope] = useState('blocks')
  const [mdMode, setMdMode] = useState('richtext')
  const [richSeedVersion, setRichSeedVersion] = useState(0)
  const [dirty, setDirty] = useState(false)
  const [saving, setSaving] = useState(false)
  const [loadError, setLoadError] = useState(null)
  const [conflict, setConflict] = useState(null)
  const [mergedNotice, setMergedNotice] = useState(false)

  const [registeredTypes, setRegisteredTypes] = useState([])
  const [typeName, setTypeName] = useState('')
  const [targetDeclFile, setTargetDeclFile] = useState('kimun/types.clj')
  const [targetDocstring, setTargetDocstring] = useState(false)
  const [declaring, setDeclaring] = useState(false)

  const leftPane = useResizable({ defaultSize: 320, minSize: 250, maxSize: 480 })

  const loadDocument = useCallback((path, signal) => {
    if (!path) {
      setDoc(null)
      setBlocks([])
      setFullContent('')
      setDirty(false)
      return Promise.resolve()
    }
    setLoadError(null)
    setConflict(null)
    setMergedNotice(false)
    return Promise.all([
      client.getAuthorDocument(path, signal),
      client.getTypes(signal).catch(() => null),
    ]).then(([authorDoc, typesPayload]) => {
      if (signal?.aborted) return
      setDoc(authorDoc)
      const nextBlocks = authorDoc?.blocks ?? []
      setBlocks(nextBlocks)
      setFullContent(authorDoc?.content ?? '')
      setActiveBlockId(prev => (nextBlocks.some(b => b.id === prev) ? prev : nextBlocks[0]?.id ?? null))
      setRichSeedVersion(v => v + 1)
      setTargetDocstring(false)
      setDirty(false)
      const tNames = Object.keys(typesPayload?.types ?? {}).sort()
      setRegisteredTypes(tNames)
      if (!typeName && tNames.length) setTypeName(tNames[0])
    }).catch(err => {
      if (!signal?.aborted) setLoadError(err.message)
    })
  }, [client])

  useEffect(() => {
    const controller = new AbortController()
    loadDocument(selectedPath, controller.signal)
    return () => controller.abort()
  }, [selectedPath, loadDocument])

  const fileOptions = useMemo(() => {
    const list = (files ?? []).filter(f => f.kind === 'clojure' || f.kind === 'markdown' || f.path === selectedPath)
    return list.slice(0, 300).map(f => ({
      value: f.path,
      label: f.path,
      description: f.kind,
    }))
  }, [files, selectedPath])

  const activeBlock = useMemo(
    () => blocks.find(b => b.id === activeBlockId) ?? blocks[0] ?? null,
    [blocks, activeBlockId],
  )

  const typeOptions = useMemo(
    () => registeredTypes.map(name => ({ value: name, label: name })),
    [registeredTypes],
  )

  const previewDeclForm = useMemo(() => {
    if (!selectedPath || !typeName.trim()) return ''
    try {
      return buildTypeOfForm(selectedPath, activeBlock, typeName.trim(), { targetDocstring })
    } catch {
      return ''
    }
  }, [selectedPath, activeBlock, typeName, targetDocstring])

  function handleBlockChange(id, nextText) {
    setBlocks(prev => updateBlockContent(prev, id, nextText))
    setDirty(true)
  }

  function handleAddBlock() {
    const newId = 'b-new-' + Date.now()
    const isClj = doc?.kind === 'clojure'
    const newBlock = {
      id: newId,
      index: blocks.length,
      kind: isClj ? 'code' : 'paragraph',
      title: isClj ? 'Nueva forma' : 'Nuevo párrafo',
      locator: [],
      content: isClj ? '; Nueva forma Clojure\n' : 'Nuevo contenido.',
      types: [],
      anchors: [],
      'valid?': true,
    }
    setBlocks(prev => insertBlockAfter(prev, activeBlock?.id, newBlock))
    setActiveBlockId(newId)
    setRichSeedVersion(v => v + 1)
    setDirty(true)
  }

  async function handleSave() {
    if (!selectedPath || !writable || saving) return
    setSaving(true)
    try {
      const payload = editScope === 'full'
        ? { content: fullContent }
        : { blocks: blocks.map(b => ({ id: b.id, content: b.content })) }
      // The hash and text read with the document (the response carries the
      // new ones): a change made elsewhere on disk is merged, not refused.
      payload.expectedHash = doc?.['content-hash']
      payload.base = doc?.content
      const updated = await client.saveAuthorDocument(selectedPath, payload)
      setConflict(null)
      setMergedNotice(Boolean(updated?.merged))
      setDoc(updated)
      setBlocks(updated?.blocks ?? [])
      setFullContent(updated?.content ?? '')
      setRichSeedVersion(v => v + 1)
      setDirty(false)
      onDataChanged?.()
      showToast({ body: `Guardado ${selectedPath} (${updated?.['line-count'] ?? 0} líneas)`, isAutoHide: true })
    } catch (err) {
      if (err.code === 'authoring/conflict') {
        // Keep the draft as is: only a confirmed reload replaces it.
        setConflict(err.data ?? {})
      } else {
        showToast({ type: 'error', body: err.message, isAutoHide: true })
      }
    } finally {
      setSaving(false)
    }
  }

  function handleConflictReload() {
    if (!selectedPath) return
    if (!window.confirm('Recargar descarta tu borrador y trae la versión del disco. ¿Continuar?')) return
    loadDocument(selectedPath)
  }

  async function handleDeclareType() {
    if (!selectedPath || !writable || declaring) return
    let form
    try {
      form = buildTypeOfForm(selectedPath, activeBlock, typeName, { targetDocstring })
    } catch (err) {
      showToast({ type: 'error', body: err.message, isAutoHide: true })
      return
    }
    setDeclaring(true)
    try {
      const res = await client.addDeclaration({
        to: targetDeclFile.trim() || 'kimun/types.clj',
        form,
      })
      await loadDocument(selectedPath)
      onDataChanged?.()
      showToast({
        body: res?.added
          ? `Declaración agregada en ${res.file}`
          : 'La declaración ya existía en el proyecto',
        isAutoHide: true,
      })
    } catch (err) {
      showToast({ type: 'error', body: err.message, isAutoHide: true })
    } finally {
      setDeclaring(false)
    }
  }

  const isProseMarkdown = doc?.kind === 'markdown' && PROSE_KINDS.has(activeBlock?.kind)

  return (
    <Layout
      height="fill"
      start={(
        <>
          <LayoutPanel resizable={leftPane.props} hasDivider padding={3} label="Bloques y propiedades">
            <VStack gap={3}>
              <Selector
                label="Documento a editar"
                hasSearch
                searchPlaceholder="Buscar archivo…"
                placeholder="Elige un archivo…"
                options={fileOptions}
                value={selectedPath ?? null}
                onChange={val => val && onSelectPath(val)}
                width="100%"
                size="sm"
              />

              <TabList value={leftTab} onChange={setLeftTab} layout="fill" size="sm">
                <Tab value="blocks" label={`Bloques (${blocks.length})`} />
                <Tab value="properties" label="Propiedades & Tipos" />
              </TabList>

              {leftTab === 'blocks' && (
                <VStack gap={2}>
                  <HStack gap={2}>
                    <Button
                      label="+ Bloque"
                      size="sm"
                      variant="secondary"
                      isDisabled={!doc || !writable}
                      onClick={handleAddBlock}
                    />
                    <Button
                      label="↑"
                      size="sm"
                      variant="ghost"
                      isDisabled={!activeBlock || !writable}
                      onClick={() => { setBlocks(prev => moveBlock(prev, activeBlock.id, -1)); setDirty(true) }}
                    />
                    <Button
                      label="↓"
                      size="sm"
                      variant="ghost"
                      isDisabled={!activeBlock || !writable}
                      onClick={() => { setBlocks(prev => moveBlock(prev, activeBlock.id, 1)); setDirty(true) }}
                    />
                    <Button
                      label="Quitar"
                      size="sm"
                      variant="ghost"
                      isDisabled={!activeBlock || blocks.length <= 1 || !writable}
                      onClick={() => {
                        const next = removeBlock(blocks, activeBlock.id)
                        setBlocks(next)
                        setActiveBlockId(next[0]?.id ?? null)
                        setDirty(true)
                      }}
                    />
                  </HStack>

                  {blocks.length === 0 ? (
                    <Text type="supporting" color="secondary">Sin bloques detectados.</Text>
                  ) : (
                    <List hasDividers density="compact">
                      {blocks.map(block => {
                        const [s, e] = Array.isArray(block.lines) ? block.lines : [0, 0]
                        const blockTypes = block.types ?? []
                        return (
                          <ListItem
                            key={block.id}
                            label={block.title || block.kind}
                            description={`${block.kind} · L${s + 1}–${e}`}
                            endContent={(
                              <HStack gap={1}>
                                {blockTypes.map((bt, idx) => (
                                  <Badge
                                    key={idx}
                                    label={bt.type}
                                    variant={bt['valid?'] !== false ? 'success' : 'error'}
                                  />
                                ))}
                              </HStack>
                            )}
                            isSelected={block.id === activeBlock?.id}
                            onClick={() => setActiveBlockId(block.id)}
                          />
                        )
                      })}
                    </List>
                  )}
                </VStack>
              )}

              {leftTab === 'properties' && (
                <VStack gap={3}>
                  {activeBlock ? (
                    <>
                      <MetadataList>
                        <MetadataListItem label="Bloque">{activeBlock.title || activeBlock.kind}</MetadataListItem>
                        <MetadataListItem label="Clase">{activeBlock.kind}</MetadataListItem>
                        <MetadataListItem label="Localizador"><Code>{formatLocator(activeBlock.locator)}</Code></MetadataListItem>
                        {activeBlock['docstring-locator'] && (
                          <MetadataListItem label="Docstring"><Code>{formatLocator(activeBlock['docstring-locator'])}</Code></MetadataListItem>
                        )}
                      </MetadataList>

                      {(activeBlock.types ?? []).length > 0 && (
                        <VStack gap={1}>
                          <Text weight="semibold" type="supporting">Tipos asignados</Text>
                          {activeBlock.types.map((t, i) => (
                            <Card key={i} padding={2}>
                              <VStack gap={1}>
                                <HStack gap={2} vAlign="center">
                                  <Badge label={t.type} variant={t['valid?'] !== false ? 'success' : 'error'} />
                                  <Text type="supporting">{t['target-kind']}</Text>
                                </HStack>
                                {Array.isArray(t.errors) && t.errors.length > 0 && (
                                  <Text type="supporting" color="error">{t.errors.join('; ')}</Text>
                                )}
                              </VStack>
                            </Card>
                          ))}
                        </VStack>
                      )}

                      <Divider />
                      <Heading level={4}>Tipar en Kimun</Heading>
                      {typeOptions.length > 0 && (
                        <Selector
                          label="Tipos declarados"
                          placeholder="Elegir tipo registrado…"
                          options={typeOptions}
                          value={registeredTypes.includes(typeName) ? typeName : null}
                          onChange={val => val && setTypeName(val)}
                          width="100%"
                          size="sm"
                        />
                      )}
                      <TextInput
                        label="Nombre del tipo (def-type)"
                        value={typeName}
                        onChange={setTypeName}
                        placeholder="Ej: KernelDocstring"
                        width="100%"
                        size="sm"
                      />
                      {activeBlock['docstring-locator'] && (
                        <Switch
                          label="Tipar su docstring (:docstring / :ns-docstring)"
                          value={targetDocstring}
                          onChange={setTargetDocstring}
                          size="sm"
                        />
                      )}
                      <TextInput
                        label="Archivo destino (kimun/*.clj)"
                        value={targetDeclFile}
                        onChange={setTargetDeclFile}
                        width="100%"
                        size="sm"
                      />
                      {previewDeclForm && (
                        <CodeBlock code={previewDeclForm} language={clojureLanguage} width="100%" size="sm" />
                      )}
                      <Button
                        label={declaring ? 'Declarando…' : 'Declarar tipo'}
                        variant="primary"
                        size="sm"
                        isLoading={declaring}
                        isDisabled={!writable || !typeName.trim()}
                        onClick={handleDeclareType}
                      />
                    </>
                  ) : (
                    <Text type="supporting" color="secondary">Elige un bloque o archivo para inspeccionar su localizador.</Text>
                  )}
                </VStack>
              )}
            </VStack>
          </LayoutPanel>
          <ResizeHandle direction="horizontal" hasDivider resizable={leftPane.props} label="Redimensionar panel de bloques" />
        </>
      )}
      content={(
        <LayoutContent padding={3}>
          <VStack gap={3} className="kimun-shell-fill">
            <Toolbar
              label="Barra de autoría"
              size="sm"
              startContent={(
                <HStack gap={2} vAlign="center">
                  <Heading level={2}>{selectedPath || 'Autoría estructural'}</Heading>
                  {dirty && <Badge label="Sin guardar" variant="warning" />}
                  {!writable && <Badge label="Solo lectura" variant="neutral" />}
                </HStack>
              )}
              endContent={(
                <HStack gap={2} vAlign="center">
                  <SegmentedControl
                    label="Modo de edición"
                    value={editScope}
                    onChange={setEditScope}
                    size="sm"
                  >
                    <SegmentedControlItem value="blocks" label="Por bloques" />
                    <SegmentedControlItem value="full" label="Fuente completa" />
                  </SegmentedControl>
                  <Button
                    label="Recargar"
                    size="sm"
                    variant="secondary"
                    isDisabled={!selectedPath}
                    onClick={() => loadDocument(selectedPath)}
                  />
                  <Button
                    label={saving ? 'Guardando…' : 'Guardar cambios'}
                    size="sm"
                    variant="primary"
                    isLoading={saving}
                    isDisabled={!selectedPath || !writable}
                    onClick={handleSave}
                  />
                </HStack>
              )}
            />

            {loadError && <Text color="error">{loadError}</Text>}
            {mergedNotice && !conflict && (
              <div data-testid="save-merged">
                <Banner
                  status="info"
                  title="Se conservaron cambios hechos fuera de este editor"
                  description="El archivo había cambiado en otras líneas; se guardó tu cambio junto con esos."
                  isDismissable
                  onDismiss={() => setMergedNotice(false)}
                />
              </div>
            )}
            {conflict && (
              <div data-testid="save-conflict">
                <Banner
                  status="warning"
                  role="alert"
                  title={conflict.conflicts?.length
                    ? 'Tu cambio y uno hecho fuera de este editor tocan las mismas líneas'
                    : 'El archivo cambió en disco desde que lo abriste'}
                  description="No se guardó nada. Tu borrador sigue aquí; Recargar lo reemplaza por la versión del disco."
                  endContent={<Button label="Recargar" size="sm" variant="secondary" onClick={handleConflictReload} />}
                />
                {conflict.conflicts?.length > 0 && (
                  <VStack gap={2} data-testid="save-conflict-list" style={{ marginTop: 8 }}>
                    {conflict.conflicts.map((c, i) => (
                      <div key={i} data-testid="save-conflict-item">
                        <Card padding={2}>
                          <VStack gap={1}>
                            <Text type="supporting" color="secondary">{conflictRange(c)}</Text>
                            <CodeBlock code={(c.ours ?? []).join('\n')} title="Tu versión" width="100%" size="sm" />
                            <CodeBlock code={(c.theirs ?? []).join('\n')} title="En el disco" width="100%" size="sm" />
                          </VStack>
                        </Card>
                      </div>
                    ))}
                  </VStack>
                )}
              </div>
            )}
            {!selectedPath && (
              <EmptyState
                title="Selecciona un documento para editar"
                description="El servicio de autoría descompone Markdown (bloques + RichText) y Clojure (ns, defn, def, docstrings) manteniendo sus anclajes."
              />
            )}

            {selectedPath && doc && editScope === 'full' && (
              <div className="kimun-scroll" style={{ flex: 1 }}>
                <TextArea
                  label="Fuente completa"
                  rows={22}
                  width="100%"
                  className="kimun-mono-textarea"
                  value={fullContent}
                  isReadOnly={!writable}
                  onChange={val => {
                    setFullContent(val)
                    setDirty(true)
                  }}
                />
              </div>
            )}

            {selectedPath && doc && editScope === 'blocks' && activeBlock && (
              <div className="kimun-scroll" style={{ flex: 1 }}>
                <VStack gap={3}>
                  <HStack gap={2} vAlign="center">
                    <Badge label={activeBlock.kind} variant="blue" />
                    <Text weight="semibold">{activeBlock.title}</Text>
                    <Code>{formatLocator(activeBlock.locator)}</Code>
                    {isProseMarkdown && (
                      <SegmentedControl
                        label="Editor de bloque Markdown"
                        value={mdMode}
                        onChange={val => {
                          setMdMode(val)
                          setRichSeedVersion(v => v + 1)
                        }}
                        size="sm"
                      >
                        <SegmentedControlItem value="richtext" label="RichText" />
                        <SegmentedControlItem value="markdown" label="Markdown" />
                      </SegmentedControl>
                    )}
                  </HStack>

                  {isProseMarkdown && mdMode === 'richtext' ? (
                    <BlockRichEditor
                      cacheKey={`${selectedPath}:${activeBlock.id}:${richSeedVersion}`}
                      label={activeBlock.title || 'Bloque Markdown'}
                      initialMarkdown={activeBlock.content}
                      writable={writable}
                      onMarkdownChange={nextMd => handleBlockChange(activeBlock.id, nextMd)}
                    />
                  ) : (
                    <TextArea
                      label={`Contenido de ${activeBlock.title || activeBlock.kind}`}
                      rows={12}
                      width="100%"
                      className="kimun-mono-textarea"
                      value={activeBlock.content}
                      isReadOnly={!writable}
                      onChange={val => handleBlockChange(activeBlock.id, val)}
                      data-testid="block-editor-textarea"
                    />
                  )}

                  {doc.kind === 'clojure' && (
                    <CodeBlock
                      code={activeBlock.content}
                      language={clojureLanguage}
                      title="Vista previa Clojure"
                      hasLineNumbers
                      width="100%"
                      size="sm"
                    />
                  )}
                </VStack>
              </div>
            )}
          </VStack>
        </LayoutContent>
      )}
    />
  )
}
