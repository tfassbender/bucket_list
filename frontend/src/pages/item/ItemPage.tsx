import { useState, type CSSProperties } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { isApiError } from '../../api/client'
import { queryKeys } from '../../api/queryKeys'
import { itemsApi } from '../../api/spaces'
import type { ItemDetail } from '../../api/types'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ConflictDialog } from '../../components/ConflictDialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Loading } from '../../components/Loading'
import { NotFoundNotice } from '../../components/NotFoundNotice'
import { SaveStatus } from '../../components/SaveStatus'
import ui from '../../components/ui.module.css'
import { colorVar } from '../../lib/listStyle'
import { ItemForm } from './ItemForm'
import { ItemTopBar } from './ItemTopBar'
import { ItemView } from './ItemView'
import { useItemEditor } from './useItemEditor'
import styles from './ItemPage.module.css'

export function ItemPage() {
  const { spaceId = '', listId = '', itemId = '' } = useParams()
  const query = useQuery({
    queryKey: queryKeys.item(spaceId, listId, itemId),
    queryFn: () => itemsApi.get(spaceId, listId, itemId),
  })
  if (isApiError(query.error, 404)) {
    const backTo = query.error.code === 'ITEM_NOT_FOUND' ? `/spaces/${spaceId}/lists/${listId}` : '/'
    return <NotFoundNotice error={query.error} backTo={backTo} />
  }
  if (query.error) return <main className={ui.page}><ErrorMessage error={query.error} /></main>
  if (!query.data) return <Loading />
  return <ItemScreen key={query.data.item.id} detail={query.data} />
}

function ItemScreen({ detail }: { detail: ItemDetail }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const editor = useItemEditor(detail)
  const [editing, setEditing] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const { spaceId, listId, item } = detail
  const listPath = `/spaces/${spaceId}/lists/${listId}`

  // Changes are saved automatically; "Fertig" only saves what is still pending and leaves edit mode.
  async function finishEditing() {
    if (await editor.flush()) setEditing(false)
  }

  async function deleteItem() {
    await itemsApi.remove(spaceId, listId, item.id)
    queryClient.removeQueries({ queryKey: queryKeys.item(spaceId, listId, item.id) })
    navigate(listPath, { replace: true })
  }

  const changedBy = editor.conflict ? detail.people[editor.conflict.changedBy] ?? t('common.someone') : ''
  return (
    <main className={`${ui.page} ${styles.itemPage}`} style={{ '--list': colorVar(detail.listColor) } as CSSProperties}>
      <ItemTopBar detail={detail} editing={editing} onEdit={() => setEditing(true)} onDone={finishEditing} />
      {editing && (
        <div className={ui.editBanner}>
          <i className="fa-solid fa-pen" aria-hidden="true" /> {t('item.editBanner')}
          <SaveStatus status={editor.status} />
        </div>
      )}
      <ErrorMessage error={error ?? editor.error} />
      {editing ? (
        <ItemForm item={item} draft={editor.draft} onChange={editor.update} onDelete={() => setConfirmDelete(true)}
          onToggleDone={() => editor.setDone(!item.done).then(() => setError(null), setError)} />
      ) : (
        <ItemView item={item} people={detail.people} />
      )}
      {confirmDelete && (
        <ConfirmDialog title={t('item.deleteTitle')} message={t('item.deleteMessage', { title: item.title })}
          confirmLabel={t('common.delete')} onConfirm={deleteItem} onClose={() => setConfirmDelete(false)} />
      )}
      {editor.conflict && (
        <ConflictDialog changedBy={changedBy} onKeepMine={() => void editor.keepMine()}
          onTakeTheirs={editor.takeTheirs} onClose={editor.dismissConflict} />
      )}
    </main>
  )
}
