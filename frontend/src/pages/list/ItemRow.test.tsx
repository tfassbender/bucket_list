import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { Item } from '../../api/types'
import { renderWithProviders } from '../../test/render'
import { ItemRow } from './ItemRow'

const item: Item = {
  id: 'i1', title: 'Polarlichter sehen', notes: null, done: false, doneAt: null, doneBy: null, tags: ['Natur'],
  targetDate: null, link: null, location: null, images: [], version: 1, createdBy: 'u1', createdAt: '2026-01-01T00:00:00Z',
  updatedBy: 'u1', updatedAt: '2026-01-01T00:00:00Z',
}

describe('ItemRow', () => {
  it('links to the item and allows checking off in read-only mode, but not deleting', async () => {
    const onToggleDone = vi.fn()
    renderWithProviders(<ItemRow item={item} href="/x" editing={false} onToggleDone={onToggleDone} onDelete={vi.fn()} />)
    expect(screen.getByTestId('item-link-row')).toHaveAttribute('href', '/x')
    expect(screen.queryByTestId('item-delete')).not.toBeInTheDocument()
    expect(screen.getByText('Natur')).toBeInTheDocument()
    await userEvent.click(screen.getByTestId('item-checkbox'))
    expect(onToggleDone).toHaveBeenCalledOnce()
  })

  it('offers check-off and delete in edit mode', async () => {
    const onToggleDone = vi.fn()
    const onDelete = vi.fn()
    renderWithProviders(<ItemRow item={item} href="/x" editing onToggleDone={onToggleDone} onDelete={onDelete} />)
    await userEvent.click(screen.getByRole('button', { name: '„Polarlichter sehen“ abhaken' }))
    await userEvent.click(screen.getByTestId('item-delete'))
    expect(onToggleDone).toHaveBeenCalledOnce()
    expect(onDelete).toHaveBeenCalledOnce()
  })
})
