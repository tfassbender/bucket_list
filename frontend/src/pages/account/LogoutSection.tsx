import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { authApi } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import styles from './AccountPage.module.css'

/** "Log out" only forgets the token here; "on all devices" revokes every older token on the server. */
export function LogoutSection() {
  const { t } = useTranslation()
  const { signIn, signOut } = useAuth()
  const [confirmAll, setConfirmAll] = useState(false)
  const [loggedOutOthers, setLoggedOutOthers] = useState(false)

  async function logoutAll() {
    signIn(await authApi.logoutAll())
    setLoggedOutOthers(true)
  }

  return (
    <section className={`${ui.section} ${styles.logoutActions}`}>
      <button type="button" className={ui.button} onClick={signOut} data-testid="logout-button">
        <Icon name="right-from-bracket" /> {t('account.logout')}
      </button>
      <button type="button" className={ui.danger} onClick={() => setConfirmAll(true)} data-testid="logout-all-button">
        <Icon name="shield-halved" /> {t('account.logoutAll')}
      </button>
      {loggedOutOthers && <span className={ui.muted} role="status" data-testid="logout-all-done">{t('account.loggedOutOthers')}</span>}
      {confirmAll && (
        <ConfirmDialog title={t('account.logoutAll')} message={t('account.logoutAllMessage')}
          confirmLabel={t('account.logoutAllConfirm')} onConfirm={logoutAll} onClose={() => setConfirmAll(false)} />
      )}
    </section>
  )
}
