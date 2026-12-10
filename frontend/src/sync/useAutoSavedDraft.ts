import { useCallback, useEffect, useRef, useState } from 'react'
import { useDraft } from './useDraft'
import { useVersionedSave } from './useVersionedSave'

export type SaveStatus = 'idle' | 'pending' | 'saving' | 'saved' | 'error'

interface Options<E extends { version: number; updatedBy: string }, F extends object> {
  serverFields: F
  serverVersion: number
  /** Sends the fields with the given base version, stores the result in the cache and returns it. */
  send: (fields: F, baseVersion: number) => Promise<E>
  toFields: (entity: E) => F
  /** Autosave waits while this is false (e.g. an empty title while the user retypes it). */
  canSave: (fields: F) => boolean
  delayMs?: number
}

/**
 * A form draft that saves itself (doc/sync.md): a short pause after typing, when the tab is hidden and
 * when the form goes away. Saves never overlap, and conflicts pause autosaving until the dialog is answered.
 */
export function useAutoSavedDraft<E extends { version: number; updatedBy: string }, F extends object>(options: Options<E, F>) {
  const draft = useDraft(options.serverFields, options.serverVersion)
  const versioned = useVersionedSave<E, F>({ send: options.send, toFields: options.toFields })
  const [status, setStatus] = useState<SaveStatus>('idle')
  const [error, setError] = useState<unknown>(null)
  const inFlight = useRef<Promise<boolean> | null>(null)
  // The latest render's values, so the stable flush() never works on a stale draft.
  const live = useRef({ draft, versioned })
  live.current = { draft, versioned }

  const saveOnce = useCallback(async (): Promise<boolean> => {
    const { draft: current, versioned: saver } = live.current
    if (!current.dirty) return true
    if (saver.conflict) return false
    const sent = current.draft
    setStatus('saving')
    try {
      const saved = await saver.save(current.base, sent, current.baseVersion)
      if (!saved) {
        setStatus('idle')
        return false
      }
      current.markSaved(sent, saved.fields, saved.entity.version)
      setError(null)
      setStatus('saved')
      return true
    } catch (caught) {
      setError(caught)
      setStatus('error')
      return false
    }
  }, [])

  /** Saves now (waiting for a running save first). Resolves to true when nothing is left unsaved. */
  const flush = useCallback(async (): Promise<boolean> => {
    while (inFlight.current) await inFlight.current
    const run = saveOnce()
    inFlight.current = run
    try {
      return await run
    } finally {
      inFlight.current = null
    }
  }, [saveOnce])

  useDebouncedSave(draft.draft, draft.dirty && !versioned.conflict && options.canSave(draft.draft),
    options.delayMs ?? 800, flush, setStatus)
  useFlushWhenLeaving(flush)

  async function keepMine(): Promise<void> {
    const sent = live.current.draft.draft
    setStatus('saving')
    try {
      const saved = await versioned.keepMine(sent)
      if (saved) live.current.draft.markSaved(sent, saved.fields, saved.entity.version)
      setError(null)
      setStatus('saved')
    } catch (caught) {
      setError(caught)
      setStatus('error')
    }
  }

  function takeTheirs() {
    if (!versioned.conflict) return
    draft.reset(versioned.conflict.theirs, versioned.conflict.theirsVersion)
    versioned.dismissConflict()
  }

  return {
    draft: draft.draft, dirty: draft.dirty, update: draft.update, status, error, flush,
    conflict: versioned.conflict, keepMine, takeTheirs, dismissConflict: versioned.dismissConflict,
  }
}

function useDebouncedSave(value: unknown, enabled: boolean, delayMs: number, flush: () => Promise<boolean>,
  setStatus: (status: SaveStatus) => void) {
  useEffect(() => {
    if (!enabled) return
    setStatus('pending')
    const timer = window.setTimeout(() => void flush(), delayMs)
    return () => window.clearTimeout(timer)
  }, [value, enabled, delayMs, flush, setStatus])
}

/** Mobile browsers may freeze a hidden tab before a timer fires, so hiding and leaving save at once. */
function useFlushWhenLeaving(flush: () => Promise<boolean>) {
  useEffect(() => {
    const onVisibilityChange = () => {
      if (document.visibilityState === 'hidden') void flush()
    }
    const onPageHide = () => void flush()
    document.addEventListener('visibilitychange', onVisibilityChange)
    window.addEventListener('pagehide', onPageHide)
    return () => {
      document.removeEventListener('visibilitychange', onVisibilityChange)
      window.removeEventListener('pagehide', onPageHide)
      void flush()
    }
  }, [flush])
}
