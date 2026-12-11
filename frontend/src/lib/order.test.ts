import { describe, expect, it } from 'vitest'
import { moveAfter } from './order'

const item = (id: string) => ({ id })
const ids = (items: { id: string }[]) => items.map((entry) => entry.id)

describe('moveAfter', () => {
  const items = [item('a'), item('b'), item('c'), item('d')]

  it('moves an item to the top', () => {
    expect(ids(moveAfter(items, 'c', null))).toEqual(['c', 'a', 'b', 'd'])
  })

  it('moves an item down after another', () => {
    expect(ids(moveAfter(items, 'a', 'c'))).toEqual(['b', 'c', 'a', 'd'])
  })

  it('moves an item up after another', () => {
    expect(ids(moveAfter(items, 'd', 'a'))).toEqual(['a', 'd', 'b', 'c'])
  })
})
