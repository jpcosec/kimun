import { describe, expect, it } from 'vitest'
import { act, fireEvent, render, screen } from '@testing-library/react'
import { Theme } from '@astryxdesign/core/theme'
import { themes, defaultThemeSlug } from '../../astryx-themes.js'
import { createKimunClient } from '../../services/kimunClient.js'
import { ShellContext } from '../../shell/ShellContext.js'
import { RefLink } from '../RefLink.jsx'

function clientWith(values) {
  let n = 0
  return createKimunClient('', async url => {
    const ref = new URL('http://x' + url).searchParams.get('ref')
    n += 1
    const value = typeof values[ref] === 'function' ? values[ref](n) : values[ref]
    return { ok: true, status: 200, json: async () => ({ ok: true, data: { value } }) }
  })
}

function renderLink(client, refId, opens) {
  return render(
    <Theme theme={themes[defaultThemeSlug]} mode="light">
      <ShellContext.Provider value={{ client, open: (...args) => opens.push(args) }}>
        <RefLink refId={refId} />
      </ShellContext.Provider>
    </Theme>,
  )
}

describe('RefLink', () => {
  it('shows label, origin and anchor status, and opens here, at the side or in a modal', async () => {
    const opens = []
    const ref = 'at:docs/guia.md#[{:defn "f"}]'
    const client = clientWith({ [ref]: { ref, kind: 'anchor', label: 'docs/guia.md f', origin: 'source', status: 'changed' } })
    renderLink(client, ref, opens)
    expect(await screen.findByText('docs/guia.md f')).toBeTruthy()
    expect(screen.getByText('fuente')).toBeTruthy()
    expect(screen.getByText('cambiado')).toBeTruthy()
    fireEvent.click(screen.getByText('docs/guia.md f'))
    fireEvent.click(screen.getByRole('button', { name: 'Abrir al lado' }))
    fireEvent.click(screen.getByRole('button', { name: 'Abrir en modal' }))
    expect(opens).toEqual([
      [null, ref, { where: 'here' }],
      [null, ref, { where: 'side' }],
      [null, ref, { where: 'modal' }],
    ])
  })

  it('shows no status for a term and resolves again after a save', async () => {
    const client = clientWith({ T: n => ({ ref: 'T', kind: 'term', label: 'T', origin: n === 1 ? 'own' : 'generated', status: 'missing' }) })
    renderLink(client, 'T', [])
    expect(await screen.findByText('propio')).toBeTruthy()
    expect(screen.queryByText('roto')).toBeNull()
    await act(async () => { client.emitSaved() })
    expect(await screen.findByText('generado')).toBeTruthy()
  })
})
