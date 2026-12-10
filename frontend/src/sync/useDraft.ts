import { useCallback, useEffect, useState } from 'react'
import { sameFields } from './merge'

/**
 * A form draft on top of server data. While the draft is unchanged it follows refetched server data;
 * once the user typed something it is never overwritten (doc/sync.md, "Never overwrite what the user is typing").
 * [baseVersion] is the server version the draft is based on, sent as `baseVersion` when saving.
 */
export function useDraft<T extends object>(serverValue: T, serverVersion: number) {
  const [base, setBase] = useState<T>(serverValue)
  const [baseVersion, setBaseVersion] = useState(serverVersion)
  const [draft, setDraft] = useState<T>(serverValue)
  const dirty = !sameFields(draft, base)

  useEffect(() => {
    if (!dirty && (serverVersion !== baseVersion || !sameFields(serverValue, base))) {
      setBase(serverValue)
      setBaseVersion(serverVersion)
      setDraft(serverValue)
    }
  }, [serverValue, serverVersion, base, baseVersion, dirty])

  const update = useCallback(<K extends keyof T>(field: K, value: T[K]) => {
    setDraft((current) => ({ ...current, [field]: value }))
  }, [])

  /** Start over from the given server state (after saving or "take theirs"). */
  const reset = useCallback((value: T, version: number) => {
    setBase(value)
    setBaseVersion(version)
    setDraft(value)
  }, [])

  return { base, baseVersion, draft, dirty, update, reset }
}
