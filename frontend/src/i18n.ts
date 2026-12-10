import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import de from './locales/de.json'
import en from './locales/en.json'
import type { Language } from './api/types'

const LANGUAGE_KEY = 'bucketlist.language'
export const SUPPORTED_LANGUAGES: Language[] = ['de', 'en']

export function toSupportedLanguage(language: string | null | undefined): Language | null {
  const base = language?.toLowerCase().split('-')[0]
  return SUPPORTED_LANGUAGES.find((supported) => supported === base) ?? null
}

/** Before login: the last chosen language, else the browser language, else German (the default). */
function initialLanguage(): Language {
  return toSupportedLanguage(localStorage.getItem(LANGUAGE_KEY)) ?? toSupportedLanguage(navigator.language) ?? 'de'
}

export function applyLanguage(language: Language): void {
  localStorage.setItem(LANGUAGE_KEY, language)
  document.documentElement.lang = language
  void i18n.changeLanguage(language)
}

void i18n.use(initReactI18next).init({
  resources: { de: { translation: de }, en: { translation: en } },
  lng: initialLanguage(),
  fallbackLng: 'de',
  interpolation: { escapeValue: false },
})
document.documentElement.lang = i18n.language

export default i18n
