import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { authApi } from '../../api/auth'
import { useAuth } from '../../auth/AuthContext'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'

/** A password change revokes all other sessions; this device continues with the returned token. */
export function ChangePasswordSection() {
  const { t } = useTranslation()
  const { signIn } = useAuth()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [done, setDone] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    try {
      signIn(await authApi.changePassword(current, next))
      setCurrent('')
      setNext('')
      setDone(true)
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <form className={`${ui.section} ${ui.panel}`} onSubmit={submit}>
      <h2 className={ui.sectionTitle}>{t('account.changePassword')}</h2>
      <div className={ui.field}>
        <label className={ui.fieldLabel} htmlFor="change-password-current">{t('account.currentPassword')}</label>
        <input id="change-password-current" className={ui.input} type="password" autoComplete="current-password"
          value={current} onChange={(event) => setCurrent(event.target.value)} data-testid="change-password-current" />
      </div>
      <div className={ui.field}>
        <label className={ui.fieldLabel} htmlFor="change-password-new">{t('auth.newPassword')}</label>
        <input id="change-password-new" className={ui.input} type="password" autoComplete="new-password"
          value={next} onChange={(event) => setNext(event.target.value)} data-testid="change-password-new" />
        <span className={ui.muted}>{t('auth.passwordHint')}</span>
      </div>
      {done && <span className={ui.muted} role="status">{t('account.passwordChanged')}</span>}
      <ErrorMessage error={error} />
      <div className={ui.formActions}>
        <button type="submit" className={ui.primary} data-testid="change-password-submit">{t('account.changePassword')}</button>
      </div>
    </form>
  )
}
