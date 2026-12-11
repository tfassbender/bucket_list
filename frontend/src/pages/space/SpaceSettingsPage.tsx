import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useParams } from 'react-router'
import { isApiError } from '../../api/client'
import { queryKeys } from '../../api/queryKeys'
import { spacesApi } from '../../api/spaces'
import type { SpaceDetail } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Avatar } from '../../components/Avatar'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import { Loading } from '../../components/Loading'
import { NotFoundNotice } from '../../components/NotFoundNotice'
import ui from '../../components/ui.module.css'
import { spaceName } from '../home/spaceName'
import { InviteSection } from './InviteSection'
import { LeaveSection } from './LeaveSection'
import { RenameSection } from './RenameSection'
import styles from './SpaceSettingsPage.module.css'

export function SpaceSettingsPage() {
  const { spaceId = '' } = useParams()
  const query = useQuery({ queryKey: queryKeys.space(spaceId), queryFn: () => spacesApi.get(spaceId) })
  if (isApiError(query.error, 404)) return <NotFoundNotice error={query.error} backTo="/" />
  if (query.error) return <main className={ui.page}><ErrorMessage error={query.error} /></main>
  if (!query.data) return <Loading />
  return <SpaceSettings space={query.data} />
}

function SpaceSettings({ space }: { space: SpaceDetail }) {
  const { t } = useTranslation()
  const location = useLocation()
  const autoInvite = (location.state as { invite?: boolean } | null)?.invite === true
  return (
    <main className={ui.page}>
      <header className={ui.topbar}>
        <Link className={ui.iconButton} to="/" aria-label={t('common.back')} data-testid="back-button">
          <Icon name="arrow-left" />
        </Link>
      </header>
      <h1 className={styles.title}>{t('space.settingsTitle', { name: spaceName(space, t) })}</h1>
      {space.personal ? (
        <p className={ui.muted}>{t('space.personalHint')}</p>
      ) : (
        <RenameSection space={space} />
      )}
      <MembersSection space={space} />
      {!space.personal && <InviteSection spaceId={space.id} autoCreate={autoInvite} />}
      {!space.personal && <LeaveSection space={space} />}
    </main>
  )
}

function MembersSection({ space }: { space: SpaceDetail }) {
  const { t } = useTranslation()
  const { me } = useAuth()
  return (
    <section className={ui.section}>
      <h2 className={ui.sectionTitle}>{t('space.members', { count: space.members.length })}</h2>
      <ul className={styles.members}>
        {space.members.map((member) => (
          <li key={member.userId} className={styles.member} data-testid="member-row"
            data-role={member.role}>
            <Avatar userId={member.userId} name={member.displayName} />
            <span className={styles.memberName}>
              {member.displayName} {member.userId === me?.userId && t('space.you')}
            </span>
            <span className={styles.role}>{t(`space.role.${member.role}`)}</span>
          </li>
        ))}
      </ul>
    </section>
  )
}
