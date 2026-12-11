import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useAuth } from '../../auth/AuthContext'
import { Icon } from '../../components/Icon'
import ui from '../../components/ui.module.css'
import { ChangePasswordSection } from './ChangePasswordSection'
import { DisplayNameSection, LanguageSection, ThemeSection } from './ProfileSections'
import { LogoutSection } from './LogoutSection'
import styles from './AccountPage.module.css'

export function AccountPage() {
  const { t } = useTranslation()
  const { me } = useAuth()
  if (!me) return null
  return (
    <main className={ui.page}>
      <header className={ui.topbar}>
        <Link className={ui.iconButton} to="/" aria-label={t('common.back')} data-testid="back-button">
          <Icon name="arrow-left" />
        </Link>
      </header>
      <h1 className={styles.title}>{t('account.title')}</h1>
      <p className={styles.email}>{me.email}</p>
      <DisplayNameSection displayName={me.displayName} />
      <LanguageSection />
      <ThemeSection />
      <ChangePasswordSection />
      <LogoutSection />
    </main>
  )
}
