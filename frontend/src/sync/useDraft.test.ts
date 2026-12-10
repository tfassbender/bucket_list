import { describe, expect, it } from 'vitest'
import { rebase } from './useDraft'

describe('rebase after a save', () => {
  const sent = { title: 'Island ', notes: 'a', tags: ['x'] }

  it('keeps what the user typed while the save was running', () => {
    const current = { ...sent, title: 'Island im' }
    expect(rebase(current, sent, sent)).toEqual(current)
  })

  it('takes merged values for fields the user did not touch since sending', () => {
    const stored = { ...sent, notes: 'from Eva' }
    const current = { ...sent, title: 'Island im' }
    expect(rebase(current, sent, stored)).toEqual({ title: 'Island im', notes: 'from Eva', tags: ['x'] })
  })
})
