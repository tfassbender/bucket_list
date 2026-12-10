import { useState } from 'react'
import { isApiError } from '../api/client'
import { mergeChanges } from './merge'

/** A versioned entity as the server returns it in a 409 body (`current`). */
interface Versioned {
  version: number
  updatedBy: string
}

export interface Conflict<F> {
  theirs: F
  theirsVersion: number
  changedBy: string
}

/** A successful save: the stored entity and the fields that were sent for it. */
export interface Saved<E, F> {
  entity: E
  fields: F
}

interface Options<E extends Versioned, F> {
  /** Sends the fields with the given base version and returns the saved entity. */
  send: (fields: F, baseVersion: number) => Promise<E>
  toFields: (entity: E) => F
}

/**
 * Saves a draft with optimistic locking. On 409 it merges automatically when the user's changes and the
 * other person's changes touch different fields; otherwise it exposes a [Conflict] for the dialog and
 * returns `null`.
 */
export function useVersionedSave<E extends Versioned, F extends object>({ send, toFields }: Options<E, F>) {
  const [conflict, setConflict] = useState<Conflict<F> | null>(null)

  async function save(base: F, draft: F, baseVersion: number): Promise<Saved<E, F> | null> {
    try {
      return { entity: await send(draft, baseVersion), fields: draft }
    } catch (error) {
      const current = conflictCurrent<E>(error)
      if (!current) throw error
      const theirs = toFields(current)
      const { merged, conflicts } = mergeChanges(base, draft, theirs)
      if (conflicts.length === 0) return { entity: await send(merged, current.version), fields: merged }
      setConflict({ theirs, theirsVersion: current.version, changedBy: current.updatedBy })
      return null
    }
  }

  /** "Keep mine": overwrite with the user's current draft on top of the newer version. */
  async function keepMine(draft: F): Promise<Saved<E, F> | null> {
    if (!conflict) return null
    setConflict(null)
    return { entity: await send(draft, conflict.theirsVersion), fields: draft }
  }

  return { save, conflict, keepMine, dismissConflict: () => setConflict(null) }
}

function conflictCurrent<E>(error: unknown): E | null {
  if (!isApiError(error, 409) || error.code !== 'VERSION_CONFLICT') return null
  const body = error.body as { current?: E } | null
  return body?.current ?? null
}
