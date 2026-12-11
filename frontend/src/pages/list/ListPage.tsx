import { useState, type CSSProperties } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams } from 'react-router'
import { isApiError } from '../../api/client'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { ListDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ChangedBanner } from '../../components/ChangedBanner'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Loading } from '../../components/Loading'
import { NotFoundNotice } from '../../components/NotFoundNotice'
import { SaveStatus } from '../../components/SaveStatus'
import ui from '../../components/ui.module.css'
import { opensInEditMode } from '../../lib/editState'
import { colorVar } from '../../lib/listStyle'
import { hasChanges, listChanges } from '../../sync/changes'
import { useChangesByOthers } from '../../sync/useChangesByOthers'
import { ListBody } from './ListBody'
import { ListHeader } from './ListHeader'
import { ListSettingsPanel } from './ListSettingsPanel'
import { ListTopBar } from './ListTopBar'
import { useListSettings } from './useListSettings'
import styles from './ListPage.module.css'

export function ListPage() {
  const { spaceId = '', listId = '' } = useParams()
  const { me } = useAuth()
  const query = useQuery({ queryKey: queryKeys.list(spaceId, listId), queryFn: () => listsApi.get(spaceId, listId) })
  const changesByOthers = useChangesByOthers(query.data, query.isFetching,
    (before, after) => listChanges(before.list, after.list, me?.userId ?? ''))
  if (isApiError(query.error, 404)) return <NotFoundNotice error={query.error} backTo="/" />
  if (query.error) return <main className={ui.page}><ErrorMessage error={query.error} /></main>
  if (!query.data) return <Loading />
  return <ListView key={query.data.list.id} detail={query.data} changesByOthers={changesByOthers} />
}

interface ListViewProps {
  detail: ListDetail
  changesByOthers: ReturnType<typeof useChangesByOthers>
}

function ListView({ detail, changesByOthers }: ListViewProps) {
  const { t } = useTranslation()
  const location = useLocation()
  const [editing, setEditing] = useState(() => opensInEditMode(location.state))
  const settings = useListSettings(detail)
  const style = { '--list': colorVar(editing ? settings.draft.color : detail.list.color) } as CSSProperties

  // Changes are saved automatically; "Fertig" only saves what is still pending and leaves edit mode.
  async function finishEditing() {
    if (await settings.flush()) setEditing(false)
  }

  return (
    <main className={`${ui.page} ${styles.listPage}`} style={style}>
      <ListTopBar editing={editing} onEdit={() => setEditing(true)} onDone={finishEditing} />
      {editing && (
        <div className={ui.editBanner}>
          <i className="fa-solid fa-pen" aria-hidden="true" /> {t('list.editBanner')}
          <SaveStatus status={settings.status} />
        </div>
      )}
      <ErrorMessage error={settings.error} />
      {hasChanges(changesByOthers.changes) && (
        <ChangedBanner changes={changesByOthers.changes} people={detail.people} subject="list"
          onDismiss={changesByOthers.dismiss} />
      )}
      <ListHeader detail={detail} />
      {editing && <ListSettingsPanel detail={detail} settings={settings} />}
      <ListBody detail={detail} editing={editing} changedIds={changesByOthers.changes.changedIds} />
    </main>
  )
}
