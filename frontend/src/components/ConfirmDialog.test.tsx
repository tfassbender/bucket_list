import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import { ConfirmDialog } from './ConfirmDialog'

const props = { title: 'Liste löschen?', message: 'Weg damit', confirmLabel: 'Löschen' }

describe('ConfirmDialog', () => {
  it('runs the action and closes', async () => {
    const onConfirm = vi.fn().mockResolvedValue(undefined)
    const onClose = vi.fn()
    render(<ConfirmDialog {...props} onConfirm={onConfirm} onClose={onClose} />)
    expect(screen.getByRole('dialog', { name: 'Liste löschen?' })).toBeInTheDocument()
    await userEvent.click(screen.getByTestId('confirm-dialog-confirm'))
    expect(onConfirm).toHaveBeenCalledOnce()
    await waitFor(() => expect(onClose).toHaveBeenCalledOnce())
  })

  it('stays open and shows the translated error when the action fails', async () => {
    const onClose = vi.fn()
    const onConfirm = vi.fn().mockRejectedValue(new ApiError(404, 'LIST_NOT_FOUND', null))
    render(<ConfirmDialog {...props} onConfirm={onConfirm} onClose={onClose} />)
    await userEvent.click(screen.getByTestId('confirm-dialog-confirm'))
    expect(await screen.findByRole('alert')).toHaveTextContent('Diese Liste gibt es nicht mehr.')
    expect(onClose).not.toHaveBeenCalled()
  })
})
