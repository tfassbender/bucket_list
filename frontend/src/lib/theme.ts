export type Theme = 'system' | 'dark' | 'light'

export const THEMES: Theme[] = ['system', 'dark', 'light']

// Also read by the inline script in index.html, which applies the theme before the first paint.
const THEME_KEY = 'bucketlist.theme'
const LIGHT_QUERY = '(prefers-color-scheme: light)'

let chosen: Theme = toTheme(localStorage.getItem(THEME_KEY)) ?? 'system'

export function toTheme(value: string | null | undefined): Theme | null {
  return THEMES.find((theme) => theme === value) ?? null
}

export function currentTheme(): Theme {
  return chosen
}

/** Remembers the theme on this device (for the next start before login) and applies it. */
export function applyTheme(theme: Theme): void {
  chosen = theme
  localStorage.setItem(THEME_KEY, theme)
  render()
}

/** CSS only knows dark and light (`data-theme` on <html>), so "system" is resolved here. */
function render(): void {
  const light = chosen === 'light' || (chosen === 'system' && window.matchMedia(LIGHT_QUERY).matches)
  document.documentElement.dataset.theme = light ? 'light' : 'dark'
  // The browser UI (address bar on phones) follows the page background.
  const background = getComputedStyle(document.documentElement).getPropertyValue('--bg').trim()
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', background)
}

render()
// With "system", follow a change of the OS setting while the app is open.
window.matchMedia(LIGHT_QUERY).addEventListener('change', render)
