import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import { queryKeys } from '../../api/queryKeys'
import { spacesApi } from '../../api/spaces'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import { Loading } from '../../components/Loading'
import ui from '../../components/ui.module.css'
import { setCurrentSpaceId } from '../../lib/currentSpace'
import styles from './InvitePage.module.css'

/** `/invite/:token`: shows who invites into which space, then joins it. */
export function InvitePage() {
  const { t } = useTranslation()
  const { token = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const preview = useQuery({ queryKey: queryKeys.invite(token), queryFn: () => spacesApi.previewInvite(token), retry: false })
  const [error, setError] = useState<unknown>(null)

  function openSpace(spaceId: string) {
    setCurrentSpaceId(spaceId)
    navigate('/', { replace: true })
  }

  async function accept() {
    setError(null)
    try {
      const space = await spacesApi.acceptInvite(token)
      await queryClient.invalidateQueries({ queryKey: queryKeys.spaces })
      openSpace(space.id)
    } catch (caught) {
      setError(caught)
    }
  }

  if (preview.isPending) return <Loading />
  return (
    <main className={ui.page}>
      <div className={`${ui.panel} ${styles.card}`}>
        <Icon name="user-group" className={styles.icon} />
        {preview.error ? (
          <ErrorMessage error={preview.error} />
        ) : (
          <>
            <h1 className={styles.title}>{t('invite.pageTitle')}</h1>
            <p className={styles.text} data-testid="invite-space-name">
              {t('invite.invitedBy', { name: preview.data.invitedBy, space: preview.data.spaceName })}
            </p>
            <ErrorMessage error={error} />
            {preview.data.alreadyMember ? (
              <button type="button" className={ui.primary} onClick={() => openSpace(preview.data.spaceId)}
                data-testid="invite-open-space">
                {t('invite.alreadyMember')}
              </button>
            ) : (
              <button type="button" className={ui.primary} onClick={accept} data-testid="invite-accept">
                {t('invite.accept')}
              </button>
            )}
          </>
        )}
        <Link to="/" className={ui.muted}>{t('invite.toHome')}</Link>
      </div>
    </main>
  )
}
