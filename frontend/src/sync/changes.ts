import type { BucketList, Item } from '../api/types'

/**
 * What someone else changed between two versions of the data (doc/sync.md, "Changed-meanwhile banner").
 * [authors] are user ids; deletions and moves carry no author, so they only set [unknownAuthor].
 */
export interface Changes {
  changedIds: string[]
  authors: string[]
  unknownAuthor: boolean
}

export const NO_CHANGES: Changes = { changedIds: [], authors: [], unknownAuthor: false }

export function hasChanges(changes: Changes): boolean {
  return changes.changedIds.length > 0 || changes.authors.length > 0 || changes.unknownAuthor
}

/** Adds newer findings to what the banner already shows. */
export function mergeChanges(a: Changes, b: Changes): Changes {
  return {
    changedIds: [...new Set([...a.changedIds, ...b.changedIds])],
    authors: [...new Set([...a.authors, ...b.authors])],
    unknownAuthor: a.unknownAuthor || b.unknownAuthor,
  }
}

/** A change of one item by someone other than [me]: new (by its creator) or a higher version. */
export function itemChanges(before: Item | undefined, after: Item, me: string): Changes {
  if (!before) {
    return after.createdBy === me ? NO_CHANGES : { changedIds: [after.id], authors: [after.createdBy], unknownAuthor: false }
  }
  if (after.version <= before.version || after.updatedBy === me) return NO_CHANGES
  return { changedIds: [after.id], authors: [after.updatedBy], unknownAuthor: false }
}

export function listChanges(before: BucketList, after: BucketList, me: string): Changes {
  const beforeItems = new Map(before.items.map((item) => [item.id, item]))
  let changes = NO_CHANGES
  if (after.version > before.version && after.updatedBy !== me) {
    changes = { ...changes, authors: [after.updatedBy] }
  }
  for (const item of after.items) changes = mergeChanges(changes, itemChanges(beforeItems.get(item.id), item, me))

  const afterIds = new Set(after.items.map((item) => item.id))
  const removed = before.items.some((item) => !afterIds.has(item.id))
  const moved = !sameOrder(before.items.filter((item) => afterIds.has(item.id)), after.items.filter((item) => beforeItems.has(item.id)))
  return removed || moved ? { ...changes, unknownAuthor: true } : changes
}

function sameOrder(a: Item[], b: Item[]): boolean {
  return a.length === b.length && a.every((item, index) => item.id === b[index].id)
}
