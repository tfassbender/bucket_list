import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { addTag, TagEditor } from './TagEditor'

describe('addTag', () => {
  it('trims, strips a leading # and ignores duplicates regardless of case', () => {
    expect(addTag(['Europe'], '  #Weekend ')).toEqual(['Europe', 'Weekend'])
    expect(addTag(['Europe'], 'europe')).toEqual(['Europe'])
    expect(addTag(['Europe'], '   ')).toEqual(['Europe'])
  })
})

describe('TagEditor', () => {
  it('adds a tag on Enter and removes one with its button', async () => {
    const onChange = vi.fn()
    render(<TagEditor id="tags" tags={['Europe']} onChange={onChange} />)
    await userEvent.type(screen.getByTestId('item-form-tags'), 'Beach{Enter}')
    expect(onChange).toHaveBeenCalledWith(['Europe', 'Beach'])
    await userEvent.click(screen.getByRole('button', { name: 'Tag Europe entfernen' }))
    expect(onChange).toHaveBeenLastCalledWith([])
  })
})
