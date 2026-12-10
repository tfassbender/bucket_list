/** Locale-aware date formatting for instants (timestamps) and local dates (target dates). */
export function formatDate(instant: string, language: string): string {
  return new Date(instant).toLocaleDateString(language, { day: 'numeric', month: 'long', year: 'numeric' })
}

export function formatLocalDate(localDate: string, language: string): string {
  // Parsed as UTC noon, so the date doesn't shift with the time zone.
  const date = new Date(`${localDate}T12:00:00Z`)
  return date.toLocaleDateString(language, { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
}

/** "example.com/path" for display; the href keeps the full URL. */
export function displayUrl(url: string): string {
  return url.replace(/^https?:\/\//, '').replace(/\/$/, '')
}

export function isHttpUrl(url: string): boolean {
  return /^https?:\/\//i.test(url)
}

/** Empty or whitespace-only optional fields are sent as null (the server does the same). */
export function emptyToNull(value: string): string | null {
  const trimmed = value.trim()
  return trimmed === '' ? null : trimmed
}
