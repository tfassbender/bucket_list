import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { authApi } from '../../api/auth'
import { queryKeys } from '../../api/queryKeys'
import type { Language } from '../../api/types'
import { ErrorMessage } from '../../components/ErrorMessage'
import ui from '../../components/ui.module.css'
import { applyLanguage, SUPPORTED_LANGUAGES } from '../../i18n'
import { applyTheme, currentTheme, THEMES, type Theme } from '../../lib/theme'
import styles from './AccountPage.module.css'

export function DisplayNameSection({ displayName }: { displayName: string }) {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const [name, setName] = useState(displayName)
  const [error, setError] = useState<unknown>(null)
  const [saved, setSaved] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    try {
      queryClient.setQueryData(queryKeys.me, await authApi.updateDisplayName(name))
      setSaved(true)
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <form className={ui.section} onSubmit={submit}>
      <div className={ui.field}>
        <label className={ui.fieldLabel} htmlFor="account-display-name">{t('auth.displayName')}</label>
        <div className={styles.row}>
          <input id="account-display-name" className={ui.input} value={name} maxLength={15}
            onChange={(event) => { setName(event.target.value); setSaved(false) }} data-testid="account-display-name" />
          <button type="submit" className={ui.primary} disabled={name === displayName} data-testid="account-display-name-submit">
            {t('common.save')}
          </button>
        </div>
        <span className={ui.muted}>{saved ? t('common.saved') : t('auth.displayNameHint')}</span>
        <ErrorMessage error={error} />
      </div>
    </form>
  )
}

/** The language is applied at once and saved to the account, so it follows the user to other devices. */
export function LanguageSection() {
  const { t, i18n } = useTranslation()
  const queryClient = useQueryClient()
  const [error, setError] = useState<unknown>(null)

  async function change(language: Language) {
    applyLanguage(language)
    setError(null)
    try {
      queryClient.setQueryData(queryKeys.me, await authApi.updateLanguage(language))
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <div className={`${ui.section} ${ui.field}`}>
      <label className={ui.fieldLabel} htmlFor="account-language">{t('account.language')}</label>
      <select id="account-language" className={ui.input} value={i18n.language}
        onChange={(event) => change(event.target.value as Language)} data-testid="account-language">
        {SUPPORTED_LANGUAGES.map((language) => (
          <option key={language} value={language}>{t(`account.languages.${language}`)}</option>
        ))}
      </select>
      <ErrorMessage error={error} />
    </div>
  )
}

/** Like the language: applied at once and saved to the account, so every device uses the same theme. */
export function ThemeSection() {
  const { t } = useTranslation()
  const queryClient = useQueryClient()
  const [theme, setTheme] = useState<Theme>(currentTheme)
  const [error, setError] = useState<unknown>(null)

  async function change(next: Theme) {
    applyTheme(next)
    setTheme(next)
    setError(null)
    try {
      queryClient.setQueryData(queryKeys.me, await authApi.updateTheme(next))
    } catch (caught) {
      setError(caught)
    }
  }

  return (
    <div className={`${ui.section} ${ui.field}`}>
      <label className={ui.fieldLabel} htmlFor="account-theme">{t('account.theme')}</label>
      <select id="account-theme" className={ui.input} value={theme}
        onChange={(event) => change(event.target.value as Theme)} data-testid="account-theme">
        {THEMES.map((option) => (
          <option key={option} value={option}>{t(`account.themes.${option}`)}</option>
        ))}
      </select>
      <ErrorMessage error={error} />
    </div>
  )
}
