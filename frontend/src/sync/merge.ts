/**
 * Three-way merge for a 409 VERSION_CONFLICT (see doc/sync.md): `base` is what the user started editing,
 * `mine` their draft, `theirs` the current server state. Fields changed only by one side are merged
 * automatically; a field changed by both sides to different values is a conflict.
 */
export interface MergeResult<T> {
  merged: T
  conflicts: (keyof T)[]
}

export function mergeChanges<T extends object>(base: T, mine: T, theirs: T): MergeResult<T> {
  const fields = Object.keys(base) as (keyof T)[]
  const merged = { ...theirs }
  const conflicts: (keyof T)[] = []
  for (const field of fields) {
    const mineChanged = !sameValue(mine[field], base[field])
    if (!mineChanged) continue
    const theirsChanged = !sameValue(theirs[field], base[field])
    if (theirsChanged && !sameValue(mine[field], theirs[field])) conflicts.push(field)
    merged[field] = mine[field]
  }
  return { merged, conflicts }
}

/** Value equality for the simple field types of the forms (strings, null, string arrays). */
export function sameValue(a: unknown, b: unknown): boolean {
  if (Array.isArray(a) && Array.isArray(b)) {
    return a.length === b.length && a.every((value, index) => sameValue(value, b[index]))
  }
  return a === b
}

export function sameFields<T extends object>(a: T, b: T): boolean {
  return (Object.keys(a) as (keyof T)[]).every((field) => sameValue(a[field], b[field]))
}
