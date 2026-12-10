import { useTranslation } from 'react-i18next'
import { isApiError } from '../api/client'
import styles from './ErrorMessage.module.css'

/** Translation key for an error: backend codes map to `error.<CODE>`, anything else to a generic text. */
export function errorKey(error: unknown): string {
  return isApiError(error) ? `error.${error.code}` : 'error.UNKNOWN'
}

export function useErrorText(): (error: unknown) => string {
  const { t } = useTranslation()
  return (error) => t(errorKey(error), { defaultValue: t('error.UNKNOWN') })
}

export function ErrorMessage({ error }: { error: unknown }) {
  const errorText = useErrorText()
  if (!error) return null
  return (
    <p className={styles.error} role="alert" data-testid="error-message">
      {errorText(error)}
    </p>
  )
}
