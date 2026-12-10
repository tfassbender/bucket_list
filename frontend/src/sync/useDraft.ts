import { useCallback, useEffect, useState } from 'react'
import { sameFields, sameValue } from './merge'

/**
 * A form draft on top of server data. While the draft is unchanged it follows new server versions;
 * once the user typed something it is never overwritten (doc/sync.md, "Never overwrite what the user is typing").
 * [base] is the state the draft is based on and [baseVersion] its server version, sent as `baseVersion`.
 */
export function useDraft<T extends object>(serverValue: T, serverVersion: number) {
  const [base, setBase] = useState<T>(serverValue)
  const [baseVersion, setBaseVersion] = useState(serverVersion)
  const [draft, setDraft] = useState<T>(serverValue)
  const dirty = !sameFields(draft, base)

  // Only a new server *version* replaces the draft. The same version with differently normalized
  // fields (e.g. trimmed by the server after an autosave) must not eat what the user is typing.
  useEffect(() => {
    if (!dirty && serverVersion !== baseVersion) {
      setBase(serverValue)
      setBaseVersion(serverVersion)
      setDraft(serverValue)
    }
  }, [serverValue, serverVersion, baseVersion, dirty])

  const update = useCallback(<K extends keyof T>(field: K, value: T[K]) => {
    setDraft((current) => ({ ...current, [field]: value }))
  }, [])

  /** Start over from the given server state (e.g. "take theirs"). */
  const reset = useCallback((value: T, version: number) => {
    setBase(value)
    setBaseVersion(version)
    setDraft(value)
  }, [])

  /**
   * [sent] was saved as [stored] (equal to [sent] unless it was merged with someone else's changes).
   * Typing that happened while the request was running is kept; untouched fields take the stored value.
   */
  const markSaved = useCallback((sent: T, stored: T, version: number) => {
    setBase(stored)
    setBaseVersion(version)
    setDraft((current) => rebase(current, sent, stored))
  }, [])

  return { base, baseVersion, draft, dirty, update, reset, markSaved }
}

export function rebase<T extends object>(current: T, sent: T, stored: T): T {
  const result = { ...current }
  for (const field of Object.keys(current) as (keyof T)[]) {
    if (sameValue(current[field], sent[field])) result[field] = stored[field]
  }
  return result
}
