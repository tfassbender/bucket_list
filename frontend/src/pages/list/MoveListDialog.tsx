import { useState, type FormEvent } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { queryKeys } from '../../api/queryKeys'
import { listsApi, spacesApi } from '../../api/spaces'
import type { ListDetail } from '../../api/types'
import { Dialog, DialogText } from '../../components/Dialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { spaceName } from '../home/spaceName'

interface MoveListDialogProps {
  spaceId: string
  listId: string
  onMoved: (moved: ListDetail) => void
  onClose: () => void
}

export function MoveListDialog({ spaceId, listId, onMoved, onClose }: MoveListDialogProps) {
  const { t } = useTranslation()
  const spaces = useQuery({ queryKey: queryKeys.spaces, queryFn: spacesApi.list })
  const targets = (spaces.data ?? []).filter((space) => space.id !== spaceId)
  const [targetId, setTargetId] = useState('')
  const [error, setError] = useState<unknown>(null)
  const selected = targetId || targets[0]?.id || ''

  async function submit(event: FormEvent) {
    event.preventDefault()
    try {
      onMoved(await listsApi.move(spaceId, listId, selected))
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <Dialog title={t('list.moveTitle')} onClose={onClose}>
      {spaces.data && targets.length === 0 ? (
        <DialogText>{t('list.moveNoTarget')}</DialogText>
      ) : (
        <form className={ui.panel} onSubmit={submit}>
          <div className={ui.field}>
            <label className={ui.fieldLabel} htmlFor="move-list-target">{t('list.moveTarget')}</label>
            <select id="move-list-target" className={ui.input} value={selected}
              onChange={(event) => setTargetId(event.target.value)} data-testid="move-list-target">
              {targets.map((space) => <option key={space.id} value={space.id}>{spaceName(space, t)}</option>)}
            </select>
          </div>
          <ErrorMessage error={error} />
          <div className={ui.formActions}>
            <button type="button" className={ui.button} onClick={onClose}>{t('common.cancel')}</button>
            <button type="submit" className={ui.primary} disabled={!selected} data-testid="move-list-submit">
              {t('list.move')}
            </button>
          </div>
        </form>
      )}
    </Dialog>
  )
}
