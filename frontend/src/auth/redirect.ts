/** Where to go after login: only same-app paths, so a crafted `?redirect=` can't send users elsewhere. */
export function safeRedirect(redirect: string | null): string {
  if (!redirect || !redirect.startsWith('/') || redirect.startsWith('//')) return '/'
  if (redirect.startsWith('/login')) return '/'
  return redirect
}

export function loginPath(intended: string): string {
  return intended && intended !== '/' ? `/login?redirect=${encodeURIComponent(intended)}` : '/login'
}
