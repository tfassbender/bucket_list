import { describe, expect, it } from 'vitest'
import type { BucketList, Item } from '../api/types'
import { listChanges, mergeChanges, NO_CHANGES } from './changes'

const ME = 'tobias'
const EVA = 'eva'

function item(id: string, version = 1, updatedBy = ME, createdBy = ME): Item {
  return { id, version, updatedBy, createdBy } as Item
}

function list(items: Item[], version = 1, updatedBy = ME): BucketList {
  return { id: 'l', version, updatedBy, items } as BucketList
}

describe('listChanges', () => {
  it('reports nothing for my own changes', () => {
    const before = list([item('a'), item('b')])
    const after = list([item('a', 2), item('b'), item('c')], 2)
    expect(listChanges(before, after, ME)).toEqual(NO_CHANGES)
  })

  it('reports new and edited items of others with their authors', () => {
    const before = list([item('a'), item('b')])
    const after = list([item('a', 2, EVA), item('b'), item('c', 1, EVA, EVA)])
    expect(listChanges(before, after, ME)).toEqual({ changedIds: ['a', 'c'], authors: [EVA], unknownAuthor: false })
  })

  it('reports list field changes, deletions and moves', () => {
    expect(listChanges(list([item('a')]), list([item('a')], 2, EVA), ME).authors).toEqual([EVA])
    expect(listChanges(list([item('a'), item('b')]), list([item('a')]), ME).unknownAuthor).toBe(true)
    expect(listChanges(list([item('a'), item('b')]), list([item('b'), item('a')]), ME).unknownAuthor).toBe(true)
  })
})

describe('mergeChanges', () => {
  it('keeps each id and author once', () => {
    const a = { changedIds: ['x'], authors: [EVA], unknownAuthor: false }
    const b = { changedIds: ['x', 'y'], authors: [EVA], unknownAuthor: true }
    expect(mergeChanges(a, b)).toEqual({ changedIds: ['x', 'y'], authors: [EVA], unknownAuthor: true })
  })
})
