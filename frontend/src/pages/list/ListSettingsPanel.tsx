import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { ListDetail } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ConflictDialog } from '../../components/ConflictDialog'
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

/**
 * Edit mode: the list's own fields plus moving and deleting the list. Collapsed by default, because edit
 * mode is mostly used to add items. The dialogs stay mounted while collapsed, so a conflict from a pending
 * save is still shown.
 */
export function ListSettingsPanel({ detail, settings }: ListSettingsPanelProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const [expanded, setExpanded] = useState(false)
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
    <>
      <button type="button" className={styles.doneToggle} aria-expanded={expanded}
        onClick={() => setExpanded(!expanded)} data-testid="list-settings-toggle">
        <Icon name="chevron-down" className={styles.toggleIcon} /> {t('list.settings')}
      </button>
      {expanded && (
        <section className={ui.panel}>
          <ListFieldsEditor value={settings.draft} onChange={settings.update} />
          <div className={styles.listActions}>
            <button type="button" className={ui.button} onClick={() => setDialog('move')} data-testid="list-move">
              <Icon name="right-left" /> {t('list.move')}
            </button>
            <button type="button" className={ui.danger} onClick={() => setDialog('delete')} data-testid="list-delete">
              <Icon name="fa-regular fa-trash-can" /> {t('list.delete')}
            </button>
          </div>
        </section>
      )}
      {dialog === 'move' && (
        <MoveListDialog spaceId={spaceId} listId={list.id} onMoved={onMoved} onClose={() => setDialog(null)} />
      )}
      {dialog === 'delete' && (
        <ConfirmDialog title={t('list.deleteTitle')} message={t('list.deleteMessage', { title: list.title })}
          confirmLabel={t('common.delete')} onConfirm={deleteList} onClose={() => setDialog(null)} />
      )}
      {settings.conflict && (
        <ConflictDialog changedBy={changedBy} onKeepMine={() => void settings.keepMine()}
          onTakeTheirs={settings.takeTheirs} onClose={settings.dismissConflict} />
      )}
    </>
  )
}
