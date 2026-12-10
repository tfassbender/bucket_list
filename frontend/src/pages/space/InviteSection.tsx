import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { spacesApi } from '../../api/spaces'
import type { InviteCreated } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { formatDate } from '../../lib/format'
import styles from './SpaceSettingsPage.module.css'

export function inviteUrl(token: string): string {
  return `${window.location.origin}/invite/${encodeURIComponent(token)}`
}

/** Single-use invite links (doc/accounts_and_sharing.md), shared through any messenger. */
export function InviteSection({ spaceId, autoCreate }: { spaceId: string; autoCreate: boolean }) {
  const { t, i18n } = useTranslation()
  const [invite, setInvite] = useState<InviteCreated | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [copied, setCopied] = useState(false)
  const autoCreated = useRef(false)

  async function create() {
    setError(null)
    setCopied(false)
    try {
      setInvite(await spacesApi.createInvite(spaceId))
    } catch (caught) {
      setError(caught)
    }
  }

  useEffect(() => {
    // Coming from "invite members" in the space switcher: create the link right away (once).
    if (autoCreate && !autoCreated.current) {
      autoCreated.current = true
      void create()
    }
  })

  const link = invite ? inviteUrl(invite.token) : ''
  return (
    <section className={ui.section}>
      <h2 className={ui.sectionTitle}>{t('invite.sectionTitle')}</h2>
      <div className={ui.panel}>
        <p className={ui.muted}>{t('invite.hint')}</p>
        {invite && (
          <>
            <input className={`${ui.input} ${styles.inviteLink}`} value={link} readOnly aria-label={t('invite.link')}
              onFocus={(event) => event.target.select()} data-testid="invite-link" />
            <span className={ui.muted}>{t('invite.expires', { date: formatDate(invite.expiresAt, i18n.language) })}</span>
          </>
        )}
        <ErrorMessage error={error} />
        <div className={styles.inviteActions}>
          {invite && <ShareButtons link={link} copied={copied} onCopied={() => setCopied(true)} />}
          <button type="button" className={invite ? ui.button : ui.primary} onClick={create} data-testid="create-invite-button">
            <Icon name="user-plus" /> {t(invite ? 'invite.createAnother' : 'invite.create')}
          </button>
        </div>
      </div>
    </section>
  )
}

function ShareButtons({ link, copied, onCopied }: { link: string; copied: boolean; onCopied: () => void }) {
  const { t } = useTranslation()
  const canShare = typeof navigator.share === 'function'
  return (
    <>
      <button type="button" className={ui.primary} data-testid="copy-invite-button"
        onClick={() => navigator.clipboard?.writeText(link).then(onCopied, () => {})}>
        <Icon name="copy" /> {t(copied ? 'invite.copied' : 'invite.copy')}
      </button>
      {canShare && (
        <button type="button" className={ui.button} data-testid="share-invite-button"
          onClick={() => navigator.share({ title: t('invite.shareTitle'), url: link }).catch(() => {})}>
          <Icon name="share-nodes" /> {t('invite.share')}
        </button>
      )}
    </>
  )
}
