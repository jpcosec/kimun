import { useCallback, useEffect, useMemo, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog, DialogHeader } from '@astryxdesign/core/Dialog'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { TextInput } from '@astryxdesign/core/TextInput'
import {
  DEFAULT_DESTINATION,
  buildRelationForms,
  endpointForm,
  findRelation,
  relationOptions,
  validDestination,
} from '../graph/relationForms.js'

const MAX_SUGGESTIONS = 8

// Declares (R A B) between two graph nodes (docs/v2/drafts/diseno-vistas-y-grafo.md
// §2, §3.6): a free relation name, completed from the declared ones; a new
// one asks for its docstring and is declared first with `relation`. Every
// write is a declare-add! guarded by the hash of the destination read when
// the dialog opened (none when the file does not exist yet); a 409 keeps the
// dialog open until Recargar reads the hash again.
export function RelationDialog({ client, source, target, viewEdges, onClose, onDone }) {
  const [name, setName] = useState('')
  const [doc, setDoc] = useState('')
  const [dest, setDest] = useState(DEFAULT_DESTINATION)
  const [destTouched, setDestTouched] = useState(false)
  const [declared, setDeclared] = useState(null)
  const [relationsError, setRelationsError] = useState(null)
  // {status: 'loading'|'ready'|'missing'|'error', hash?, message?} of `dest`.
  const [file, setFile] = useState({ status: 'loading' })
  const [conflict, setConflict] = useState(null)
  const [error, setError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [busy, setBusy] = useState(false)

  const loadRelations = useCallback(() => {
    client.evalSexpr('(relations)')
      .then(data => { setDeclared(data.value ?? {}); setRelationsError(null) })
      .catch(err => { setDeclared({}); setRelationsError(err.message) })
  }, [client])
  useEffect(() => { loadRelations() }, [loadRelations])

  const loadHash = useCallback(path => {
    if (!validDestination(path)) {
      setFile({ status: 'error', message: 'El destino tiene que ser un archivo kimun/<nombre>.clj (un solo nivel).' })
      return () => {}
    }
    let live = true
    setFile({ status: 'loading' })
    client.getAuthorDocument(path)
      .then(value => { if (live) setFile({ status: 'ready', hash: value['content-hash'] }) })
      .catch(err => {
        if (!live) return
        if (err.code === 'file/not-found') setFile({ status: 'missing' })
        else setFile({ status: 'error', message: err.message })
      })
    return () => { live = false }
  }, [client])
  useEffect(() => loadHash(dest), [dest, loadHash])

  const options = useMemo(() => relationOptions(declared ?? {}, viewEdges), [declared, viewEdges])
  const trimmed = name.trim()
  const existing = trimmed ? findRelation(options, trimmed) : undefined
  const isNew = Boolean(trimmed) && !existing
  const suggestions = useMemo(
    () => options.filter(o => o.name.includes(trimmed) && o.name !== trimmed).slice(0, MAX_SUGGESTIONS),
    [options, trimmed],
  )

  // An existing relation is used in the file (the context) that declares it;
  // the destination follows it until the user edits the destination.
  useEffect(() => {
    if (!destTouched && existing?.file && validDestination(existing.file)) setDest(existing.file)
    else if (!destTouched && !existing) setDest(DEFAULT_DESTINATION)
  }, [existing, destTouched])

  const endpoints = [endpointForm(source), endpointForm(target)]
  const endpointError = endpoints.find(e => e.error)?.error
  const built = endpointError ? { error: endpointError } : buildRelationForms({ name: trimmed, doc, isNew, source, target })
  const foreign = existing?.file && existing.file !== dest
  const canSubmit = !busy && !conflict && declared !== null && !built.error
    && (file.status === 'ready' || file.status === 'missing')

  const submit = async () => {
    if (!canSubmit) return
    setBusy(true)
    setError(null)
    setNotice(null)
    let hash = file.status === 'ready' ? file.hash : undefined
    let wrote = false
    try {
      let last
      for (const form of built.forms) {
        last = await client.addDeclaration({ to: dest, form, expectedHash: hash })
        hash = last['content-hash'] ?? hash
        wrote = wrote || last.added
      }
      if (!last.added) {
        setNotice('La proposición ya estaba declarada; no se escribió nada.')
        setFile({ status: hash ? 'ready' : 'missing', hash })
        return
      }
      onDone({ file: dest, relation: trimmed })
    } catch (err) {
      if (wrote) {
        // The relation went in before the proposition failed: it now exists.
        setFile({ status: 'ready', hash })
        loadRelations()
      }
      if (err.status === 409 || err.code === 'authoring/conflict') setConflict(err.message)
      else setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const reload = () => {
    setConflict(null)
    loadHash(dest)
  }

  return (
    <Dialog isOpen onOpenChange={open => { if (!open) onClose() }} width="min(640px, 92vw)" purpose="form">
      <DialogHeader title="Relacionar dos nodos" onOpenChange={open => { if (!open) onClose() }} />
      <VStack gap={3} data-testid="relation-dialog">
        <Text type="supporting" color="secondary">
          Se declara <code>({trimmed || 'relación'} A B)</code> con A = <code>{source}</code> y B = <code>{target}</code>.
        </Text>
        {endpointError && (
          <Banner status="error" title="No se puede conectar" description={endpointError} />
        )}
        <TextInput
          label="Relación"
          value={name}
          onChange={setName}
          placeholder="explica, depende-de…"
          hasAutoFocus
          autoComplete="off"
          description={existing
            ? `Existente${existing.context ? ' en ' + existing.context : ''}${existing.doc ? ': ' + existing.doc : ''}`
            : isNew ? 'Relación nueva: se declara primero con (relation …).' : undefined}
        />
        {suggestions.length > 0 && (
          <HStack gap={1} wrap="wrap" data-testid="relation-suggestions">
            {suggestions.map(o => (
              <Button key={o.name} label={o.name} size="sm" variant="ghost" onClick={() => setName(o.name)} />
            ))}
          </HStack>
        )}
        {relationsError && <Text type="supporting" color="error">No se pudieron leer las relaciones: {relationsError}</Text>}
        {isNew && (
          <TextArea
            label="Qué significa (docstring)"
            value={doc}
            onChange={setDoc}
            rows={2}
            placeholder="A explica B."
          />
        )}
        <TextInput
          label="Archivo destino"
          value={dest}
          onChange={v => { setDest(v); setDestTouched(true); setConflict(null) }}
          description={file.status === 'missing' ? 'No existe: se crea con su (ns …).' : 'Un archivo kimun/<nombre>.clj.'}
          status={file.status === 'error' ? { type: 'error', message: file.message } : undefined}
        />
        {foreign && (
          <Text type="supporting" color="secondary">
            {existing.name} está declarada en {existing.file}; en otro archivo solo se puede usar si su ns la
            requiere con (:require [{existing.context} :refer [{existing.name}]]).
          </Text>
        )}
        {!endpointError && built.error && trimmed && <Text type="supporting" color="secondary">{built.error}</Text>}
        {conflict && (
          <div data-testid="relation-conflict">
            <Banner
              status="warning"
              role="alert"
              title="El archivo destino cambió en disco"
              description={`No se escribió nada (${conflict}). Recargar vuelve a leer el archivo; después puedes reintentar.`}
              endContent={<Button label="Recargar" size="sm" variant="secondary" onClick={reload} />}
            />
          </div>
        )}
        {error && <Banner status="error" title="No se pudo declarar" description={error} />}
        {notice && <Banner status="info" title={notice} />}
        <HStack gap={2} hAlign="end">
          <Button label="Cancelar" variant="secondary" onClick={onClose} />
          <Button label="Declarar" variant="primary" isDisabled={!canSubmit} isLoading={busy} onClick={submit} />
        </HStack>
      </VStack>
    </Dialog>
  )
}
