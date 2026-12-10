import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { ListDetail } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ConflictDialog } from '../../components/ConflictDialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import { ListFieldsEditor } from '../../components/ListFieldsEditor'
import ui from '../../components/ui.module.css'
import { setCurrentSpaceId } from '../../lib/currentSpace'
import { MoveListDialog } from './MoveListDialog'
import type { useListSettings } from './useListSettings'
import styles from './ListPage.module.css'

interface ListSettingsPanelProps {
  detail: ListDetail
  settings: ReturnType<typeof useListSettings>
}

type OpenDialog = 'move' | 'delete' | null

/** Edit mode: the list's own fields plus moving and deleting the list. */
export function ListSettingsPanel({ detail, settings }: ListSettingsPanelProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const [error, setError] = useState<unknown>(null)
  const { spaceId, list } = detail

  function onMoved(moved: ListDetail) {
    void queryClient.invalidateQueries({ queryKey: queryKeys.spaces })
    setCurrentSpaceId(moved.spaceId)
    navigate(`/spaces/${moved.spaceId}/lists/${moved.list.id}`, { replace: true })
  }

  async function deleteList() {
    await listsApi.remove(spaceId, list.id)
    queryClient.removeQueries({ queryKey: queryKeys.list(spaceId, list.id) })
    navigate('/', { replace: true })
  }

  const changedBy = settings.conflict ? detail.people[settings.conflict.changedBy] ?? t('common.someone') : ''
  return (
    <section className={ui.panel}>
      <ListFieldsEditor value={settings.draft} onChange={settings.update} />
      <ErrorMessage error={error} />
      <div className={styles.listActions}>
        <button type="button" className={ui.button} onClick={() => setDialog('move')} data-testid="list-move">
          <Icon name="right-left" /> {t('list.move')}
        </button>
        <button type="button" className={ui.danger} onClick={() => setDialog('delete')} data-testid="list-delete">
          <Icon name="fa-regular fa-trash-can" /> {t('list.delete')}
        </button>
      </div>
      {dialog === 'move' && (
        <MoveListDialog spaceId={spaceId} listId={list.id} onMoved={onMoved} onClose={() => setDialog(null)} />
      )}
      {dialog === 'delete' && (
        <ConfirmDialog title={t('list.deleteTitle')} message={t('list.deleteMessage', { title: list.title })}
          confirmLabel={t('common.delete')} onConfirm={deleteList} onClose={() => setDialog(null)} />
      )}
      {settings.conflict && (
        <ConflictDialog changedBy={changedBy} onKeepMine={() => settings.keepMine().catch(setError)}
          onTakeTheirs={settings.takeTheirs} onClose={settings.dismissConflict} />
      )}
    </section>
  )
}
