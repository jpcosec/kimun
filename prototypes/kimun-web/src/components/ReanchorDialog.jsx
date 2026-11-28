import { useMemo, useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog, DialogHeader } from '@astryxdesign/core/Dialog'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { anchorTargets } from '../documents/documentModel.js'

// Review a node whose anchor changed or broke (docs/v2/principios.md,
// principle 7): pick a block of the document being read as its new anchor and
// say why. kimun declares a new proposition with the relation of the old one,
// signed with the reason and the proposition it stands in for; the old
// declaration stays written.
export function ReanchorDialog({ client, doc, oldRef, nodes, onClose, onDone }) {
  const targets = useMemo(() => anchorTargets(doc), [doc])
  const [node, setNode] = useState(nodes[0] ?? '')
  const [at, setAt] = useState('')
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const canSubmit = Boolean(node && at && reason.trim()) && !busy

  async function submit() {
    setBusy(true)
    setError(null)
    try {
      const value = await client.reanchor({ node, at, reason: reason.trim(), old: oldRef })
      onDone(value)
    } catch (err) {
      setError(err.message)
    } finally {
      setBusy(false)
    }
  }

  const close = open => { if (!open) onClose() }
  return (
    <Dialog isOpen onOpenChange={close} width="min(680px, 92vw)" purpose="form">
      <DialogHeader title="Anclar de nuevo" onOpenChange={close} />
      <VStack gap={3} data-testid="reanchor-dialog">
        <Text type="supporting" color="secondary">
          El ancla <code>{oldRef}</code> ya no está como estaba. Elige el bloque de este documento donde ahora se
          apoya y di por qué; la declaración vieja queda escrita.
        </Text>
        {nodes.length > 1 && (
          <label className="kimun-field">
            <Text type="supporting" weight="semibold">Nodo</Text>
            <select value={node} onChange={e => setNode(e.target.value)} data-testid="reanchor-node">
              {nodes.map(n => <option key={n} value={n}>{n}</option>)}
            </select>
          </label>
        )}
        {nodes.length === 1 && <Text type="supporting">Nodo: <code>{node}</code></Text>}
        <label className="kimun-field">
          <Text type="supporting" weight="semibold">Ancla nueva</Text>
          <select value={at} onChange={e => setAt(e.target.value)} data-testid="reanchor-target" aria-label="Ancla nueva">
            <option value="">Elige un bloque…</option>
            {targets.map(t => <option key={t.at} value={t.at}>{t.label}</option>)}
          </select>
        </label>
        <TextArea label="Motivo" value={reason} onChange={setReason} rows={2} placeholder="El párrafo pasó a la introducción." />
        {error && <Banner status="error" title="No se pudo anclar de nuevo" description={error} />}
        <HStack gap={2} hAlign="end">
          <Button label="Cancelar" variant="secondary" onClick={onClose} />
          <Button label="Anclar" variant="primary" isDisabled={!canSubmit} isLoading={busy} onClick={submit} />
        </HStack>
      </VStack>
    </Dialog>
  )
}
