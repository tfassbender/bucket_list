import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Trans, useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { spacesApi } from '../../api/spaces'
import type { SpaceDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Avatar } from '../../components/Avatar'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Loading } from '../../components/Loading'
import { ProgressBar } from '../../components/ProgressBar'
import ui from '../../components/ui.module.css'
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
          <i className={`fa-solid fa-mountain-sun ${styles.brandIcon}`} aria-hidden="true" /> {t('app.name')}
        </div>
        <Link to="/account" aria-label={t('account.title')} data-testid="account-button">
          <Avatar userId={me.userId} name={me.displayName} />
        </Link>
      </header>
      <h1 className={styles.greeting}>{t('home.greeting', { name: me.displayName })}</h1>
      <SpaceSwitcher spaces={spacesQuery.data} current={current} onSelect={select}
        onCreateSpace={() => setDialog('createSpace')}
        onInvite={() => navigate(`/spaces/${current.id}/settings`, { state: { invite: true } })}
        onSettings={() => navigate(`/spaces/${current.id}/settings`)} />
      {spaceQuery.error && <ErrorMessage error={spaceQuery.error} />}
      {spaceQuery.data && <SpaceContent space={spaceQuery.data} onNewList={() => setDialog('createList')} />}
      {dialog === 'createSpace' && <CreateSpaceDialog onCreated={onSpaceCreated} onClose={() => setDialog(null)} />}
      {dialog === 'createList' && (
        <CreateListDialog spaceId={current.id} onClose={() => setDialog(null)}
          onCreated={(created) => navigate(`/spaces/${created.spaceId}/lists/${created.list.id}`)} />
      )}
    </main>
  )
}

function SpaceContent({ space, onNewList }: { space: SpaceDetail; onNewList: () => void }) {
  const { t } = useTranslation()
  const total = space.lists.reduce((sum, list) => sum + list.itemCount, 0)
  const done = space.lists.reduce((sum, list) => sum + list.doneCount, 0)
  return (
    <>
      <p className={styles.progressText} data-testid="space-progress">
        <Trans i18nKey="home.progress" values={{ done, total }} components={{ strong: <strong /> }} />
      </p>
      <div className={styles.overall}><ProgressBar done={done} total={total} /></div>
      <h2 className={styles.sectionHead}>{t('home.lists')}</h2>
      {space.lists.length === 0 && <p className={styles.empty}>{t('home.noLists')}</p>}
      <ul className={styles.lists}>
        {space.lists.map((list) => (
          <li key={list.id}><ListRow spaceId={space.id} list={list} /></li>
        ))}
        <li>
          <button type="button" className={styles.addRow} onClick={onNewList} data-testid="new-list-button">
            <i className="fa-solid fa-plus" aria-hidden="true" /> {t('home.newList')}
          </button>
        </li>
      </ul>
    </>
  )
}
