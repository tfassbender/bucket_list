import { describe, expect, it } from 'vitest'
import { mergeChanges } from './merge'

const base = { title: 'Lisbon', notes: '', tags: ['Europe'] }

describe('mergeChanges', () => {
  it('merges changes to different fields automatically', () => {
    const mine = { ...base, notes: 'In spring' }
    const theirs = { ...base, title: 'Lisbon & Porto' }
    expect(mergeChanges(base, mine, theirs)).toEqual({
      merged: { title: 'Lisbon & Porto', notes: 'In spring', tags: ['Europe'] },
      conflicts: [],
    })
  })

  it('reports a field changed by both sides to different values', () => {
    const mine = { ...base, title: 'Lisboa' }
    const theirs = { ...base, title: 'Lisbon & Porto' }
    expect(mergeChanges(base, mine, theirs).conflicts).toEqual(['title'])
  })

  it('is no conflict when both sides made the same change', () => {
    const mine = { ...base, tags: ['Europe', 'Weekend'] }
    const theirs = { ...base, tags: ['Europe', 'Weekend'] }
    expect(mergeChanges(base, mine, theirs).conflicts).toEqual([])
  })

  it('keeps their value for fields the user did not touch', () => {
    const theirs = { ...base, tags: [] }
    expect(mergeChanges(base, base, theirs).merged.tags).toEqual([])
  })
})
