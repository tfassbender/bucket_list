import { useState, type CSSProperties } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { isApiError } from '../../api/client'
import { queryKeys } from '../../api/queryKeys'
import { listsApi } from '../../api/spaces'
import type { ListDetail } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Loading } from '../../components/Loading'
import { NotFoundNotice } from '../../components/NotFoundNotice'
import ui from '../../components/ui.module.css'
import { colorVar } from '../../lib/listStyle'
import { ListBody } from './ListBody'
import { ListHeader } from './ListHeader'
import { ListSettingsPanel } from './ListSettingsPanel'
import { ListTopBar } from './ListTopBar'
import { useListSettings } from './useListSettings'
import styles from './ListPage.module.css'

export function ListPage() {
  const { spaceId = '', listId = '' } = useParams()
  const query = useQuery({ queryKey: queryKeys.list(spaceId, listId), queryFn: () => listsApi.get(spaceId, listId) })
  if (isApiError(query.error, 404)) return <NotFoundNotice error={query.error} backTo="/" />
  if (query.error) return <main className={ui.page}><ErrorMessage error={query.error} /></main>
  if (!query.data) return <Loading />
  return <ListView key={query.data.list.id} detail={query.data} />
}

function ListView({ detail }: { detail: ListDetail }) {
  const { t } = useTranslation()
  const [editing, setEditing] = useState(false)
  const [saveError, setSaveError] = useState<unknown>(null)
  const settings = useListSettings(detail)
  const style = { '--list': colorVar(editing ? settings.draft.color : detail.list.color) } as CSSProperties

  async function finishEditing() {
    setSaveError(null)
    try {
      if (await settings.saveIfDirty()) setEditing(false)
    } catch (error) {
      setSaveError(error)
    }
  }

  return (
    <main className={`${ui.page} ${styles.listPage}`} style={style}>
      <ListTopBar editing={editing} onEdit={() => setEditing(true)} onDone={finishEditing} />
      {editing && (
        <div className={ui.editBanner}>
          <i className="fa-solid fa-pen" aria-hidden="true" /> {t('list.editBanner')}
        </div>
      )}
      <ErrorMessage error={saveError} />
      {editing ? <ListSettingsPanel detail={detail} settings={settings} /> : <ListHeader detail={detail} />}
      <ListBody detail={detail} editing={editing} />
    </main>
  )
}
