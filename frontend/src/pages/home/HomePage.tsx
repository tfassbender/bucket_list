import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Trans, useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { listsApi, spacesApi } from '../../api/spaces'
import type { ListSummary, SpaceDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Avatar } from '../../components/Avatar'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import { Loading } from '../../components/Loading'
import { ProgressBar } from '../../components/ProgressBar'
import { SortableList, type DragProps } from '../../components/SortableList'
import ui from '../../components/ui.module.css'
import { moveAfter } from '../../lib/order'
import { CreateListDialog } from './CreateListDialog'
import { CreateSpaceDialog } from './CreateSpaceDialog'
import { ListRow } from './ListRow'
import { SpaceSwitcher } from './SpaceSwitcher'
import { useCurrentSpace } from './useCurrentSpace'
import styles from './HomePage.module.css'

type OpenDialog = 'createSpace' | 'createList' | null

export function HomePage() {
  const { t } = useTranslation()
  const { me } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const spacesQuery = useQuery({ queryKey: queryKeys.spaces, queryFn: spacesApi.list })
  const { current, select } = useCurrentSpace(spacesQuery.data)
  const spaceQuery = useQuery({
    queryKey: queryKeys.space(current?.id ?? ''),
    queryFn: () => spacesApi.get(current!.id),
    enabled: current !== undefined,
  })

  if (spacesQuery.error) return <main className={ui.page}><ErrorMessage error={spacesQuery.error} /></main>
  if (!spacesQuery.data || !current || !me) return <Loading />

  function onSpaceCreated(space: SpaceDetail) {
    void queryClient.invalidateQueries({ queryKey: queryKeys.spaces })
    queryClient.setQueryData(queryKeys.space(space.id), space)
    select(space.id)
    setDialog(null)
  }

  return (
    <main className={ui.page}>
      <header className={ui.topbar}>
        <div className={styles.brand}>
          <img className={styles.brandIcon} src="/icon-192.png" alt="" /> {t('app.name')}
        </div>
        <Link className={styles.accountLink} to="/account" aria-label={t('account.title')} data-testid="account-button">
          <Avatar userId={me.userId} name={me.displayName} />
        </Link>
      </header>
      <h1 className={styles.greeting}>{t('home.greeting', { name: me.displayName })}</h1>
      <SpaceSwitcher spaces={spacesQuery.data} current={current} onSelect={select}
        onCreateSpace={() => setDialog('createSpace')}
        onInvite={() => navigate(`/spaces/${current.id}/settings`, { state: { invite: true } })}
        onSettings={() => navigate(`/spaces/${current.id}/settings`)} />
      {spaceQuery.error && <ErrorMessage error={spaceQuery.error} />}
      {spaceQuery.data && (
        <SpaceContent key={spaceQuery.data.id} space={spaceQuery.data} onNewList={() => setDialog('createList')} />
      )}
      {dialog === 'createSpace' && <CreateSpaceDialog onCreated={onSpaceCreated} onClose={() => setDialog(null)} />}
      {dialog === 'createList' && (
        <CreateListDialog spaceId={current.id} onClose={() => setDialog(null)}
          onCreated={(created) => navigate(`/spaces/${created.spaceId}/lists/${created.list.id}`)} />
      )}
    </main>
  )
}

/** Edit mode only reorders the lists; it is per space, so switching spaces leaves it (see the key below). */
function SpaceContent({ space, onNewList }: { space: SpaceDetail; onNewList: () => void }) {
  const { t } = useTranslation()
  const [editing, setEditing] = useState(false)
  const { reorder, error } = useListReorder(space.id)
  const total = space.lists.reduce((sum, list) => sum + list.itemCount, 0)
  const done = space.lists.reduce((sum, list) => sum + list.doneCount, 0)
  const canSort = space.lists.length > 1
  const renderList = (list: ListSummary, drag?: DragProps) => <ListRow spaceId={space.id} list={list} drag={drag} />

  return (
    <>
      <p className={styles.progressText} data-testid="space-progress">
        <Trans i18nKey="home.progress" values={{ done, total }} components={{ strong: <strong /> }} />
      </p>
      <div className={styles.overall}><ProgressBar done={done} total={total} /></div>
      <div className={styles.sectionRow}>
        <h2 className={styles.sectionHead}>{t('home.lists')}</h2>
        {editing ? (
          <button type="button" className={ui.doneButton} onClick={() => setEditing(false)} data-testid="edit-done">
            <Icon name="check" /> {t('common.done')}
          </button>
        ) : canSort && (
          <button type="button" className={ui.iconButton} onClick={() => setEditing(true)}
            aria-label={t('home.sortLists')} data-testid="edit-toggle">
            <Icon name="pen" />
          </button>
        )}
      </div>
      {editing && <div className={ui.editBanner}><Icon name="pen" /> {t('home.editBanner')}</div>}
      <ErrorMessage error={error} />
      {space.lists.length === 0 && <p className={styles.empty}>{t('home.noLists')}</p>}
      {editing ? (
        <SortableList items={space.lists} renderItem={renderList} onMove={reorder} className={styles.lists} />
      ) : (
        <ul className={styles.lists}>
          {space.lists.map((list) => <li key={list.id}>{renderList(list)}</li>)}
        </ul>
      )}
      {!editing && (
        <button type="button" className={styles.addRow} onClick={onNewList} data-testid="new-list-button">
          <i className="fa-solid fa-plus" aria-hidden="true" /> {t('home.newList')}
        </button>
      )}
    </>
  )
}

/** Moves are applied to the cached space at once ("intent" operation, doc/sync.md); an error refetches. */
function useListReorder(spaceId: string) {
  const queryClient = useQueryClient()
  const [error, setError] = useState<unknown>(null)
  const key = queryKeys.space(spaceId)

  async function reorder(listId: string, afterListId: string | null) {
    setError(null)
    queryClient.setQueryData<SpaceDetail>(key, (detail) =>
      detail && { ...detail, lists: moveAfter(detail.lists, listId, afterListId) })
    try {
      await listsApi.reorder(spaceId, listId, afterListId)
    } catch (caught) {
      setError(caught)
      await queryClient.invalidateQueries({ queryKey: key })
    }
  }

  return { reorder: (listId: string, afterListId: string | null) => void reorder(listId, afterListId), error }
}
