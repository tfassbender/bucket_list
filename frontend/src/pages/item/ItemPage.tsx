import { useState, type CSSProperties } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useParams } from 'react-router'
import { isApiError } from '../../api/client'
import { queryKeys } from '../../api/queryKeys'
import { itemsApi } from '../../api/spaces'
import type { ItemDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ChangedBanner } from '../../components/ChangedBanner'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ConflictDialog } from '../../components/ConflictDialog'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Loading } from '../../components/Loading'
import { NotFoundNotice } from '../../components/NotFoundNotice'
import { SaveStatus } from '../../components/SaveStatus'
import ui from '../../components/ui.module.css'
import { opensInEditMode } from '../../lib/editState'
import { colorVar } from '../../lib/listStyle'
import { hasChanges, itemChanges } from '../../sync/changes'
import { useChangesByOthers } from '../../sync/useChangesByOthers'
import { ItemForm } from './ItemForm'
import { ItemGallery } from './ItemGallery'
import { ItemTopBar } from './ItemTopBar'
import { ItemView } from './ItemView'
import { useItemEditor } from './useItemEditor'
import styles from './ItemPage.module.css'

export function ItemPage() {
  const { spaceId = '', listId = '', itemId = '' } = useParams()
  const { me } = useAuth()
  const query = useQuery({
    queryKey: queryKeys.item(spaceId, listId, itemId),
    queryFn: () => itemsApi.get(spaceId, listId, itemId),
  })
  const changesByOthers = useChangesByOthers(query.data, query.isFetching,
    (before, after) => itemChanges(before.item, after.item, me?.userId ?? ''))
  if (isApiError(query.error, 404)) {
    const backTo = query.error.code === 'ITEM_NOT_FOUND' ? `/spaces/${spaceId}/lists/${listId}` : '/'
    return <NotFoundNotice error={query.error} backTo={backTo} />
  }
  if (query.error) return <main className={ui.page}><ErrorMessage error={query.error} /></main>
  if (!query.data) return <Loading />
  return <ItemScreen key={query.data.item.id} detail={query.data} changesByOthers={changesByOthers} />
}

interface ItemScreenProps {
  detail: ItemDetail
  changesByOthers: ReturnType<typeof useChangesByOthers>
}

function ItemScreen({ detail, changesByOthers }: ItemScreenProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const queryClient = useQueryClient()
  const editor = useItemEditor(detail)
  // Opened right after adding the item: start in edit mode and go back to the list in edit mode, ready for the next item.
  const [openedFromAdd] = useState(() => opensInEditMode(location.state))
  const [editing, setEditing] = useState(openedFromAdd)
  const [selectTitle] = useState(() => openedFromAdd && detail.item.title === t('item.defaultTitle'))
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

  const gallery = <ItemGallery detail={detail} editing={editing} onItemChange={editor.storeItem} />
  const changedBy = editor.conflict ? detail.people[editor.conflict.changedBy] ?? t('common.someone') : ''
  return (
    <main className={`${ui.page} ${styles.itemPage}`} style={{ '--list': colorVar(detail.listColor) } as CSSProperties}>
      <ItemTopBar detail={detail} backToEditMode={openedFromAdd} editing={editing} onEdit={() => setEditing(true)} onDone={finishEditing} />
      {editing && (
        <div className={ui.editBanner}>
          <i className="fa-solid fa-pen" aria-hidden="true" /> {t('item.editBanner')}
          <SaveStatus status={editor.status} />
        </div>
      )}
      <ErrorMessage error={error ?? editor.error} />
      {hasChanges(changesByOthers.changes) && (
        <ChangedBanner changes={changesByOthers.changes} people={detail.people} subject="item"
          onDismiss={changesByOthers.dismiss} />
      )}
      {editing ? (
        <ItemForm item={item} draft={editor.draft} onChange={editor.update} onDelete={() => setConfirmDelete(true)}
          selectTitle={selectTitle} gallery={gallery}
          onToggleDone={() => editor.setDone(!item.done).then(() => setError(null), setError)} />
      ) : (
        <>
          <ItemView item={item} people={detail.people} />
          {gallery}
        </>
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
