import { describe, expect, it } from 'vitest'
import type { Item } from '../../api/types'
import { moveItemAfter } from './listCache'

const item = (id: string) => ({ id }) as Item
const ids = (items: Item[]) => items.map((entry) => entry.id)

describe('moveItemAfter', () => {
  const items = [item('a'), item('b'), item('c'), item('d')]

  it('moves an item to the top', () => {
    expect(ids(moveItemAfter(items, 'c', null))).toEqual(['c', 'a', 'b', 'd'])
  })

  it('moves an item down after another', () => {
    expect(ids(moveItemAfter(items, 'a', 'c'))).toEqual(['b', 'c', 'a', 'd'])
  })

  it('moves an item up after another', () => {
    expect(ids(moveItemAfter(items, 'd', 'a'))).toEqual(['a', 'd', 'b', 'c'])
  })
})
