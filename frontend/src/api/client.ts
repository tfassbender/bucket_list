const TOKEN_KEY = 'bucketlist.token'

/** Auth errors that come with a 401 but mean "wrong input", not "session gone" (e.g. a wrong current password). */
const CREDENTIAL_ERROR_CODES = new Set(['INVALID_CREDENTIALS', 'MISSING_CREDENTIALS', 'EMAIL_NOT_VERIFIED'])

/** An error response translated into a stable code (see doc/api.md, "Conventions"). */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly body: unknown

  constructor(status: number, code: string, body: unknown) {
    super(`${status} ${code}`)
    this.status = status
    this.code = code
    this.body = body
  }
}

let unauthorizedHandler: (() => void) | null = null

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string | null): void {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

/** Called once by the auth provider: what to do when the session is no longer valid. */
export function onUnauthorized(handler: (() => void) | null): void {
  unauthorizedHandler = handler
}

export async function api<T>(method: string, path: string, body?: unknown): Promise<T> {
  const token = getToken()
  const headers: Record<string, string> = {}
  // For FormData (image uploads) the browser sets the multipart Content-Type including the boundary.
  const isForm = body instanceof FormData
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let response: Response
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: body === undefined || isForm ? (body as FormData | undefined) : JSON.stringify(body),
      // Saves triggered while the tab is being hidden or closed must still reach the server. keepalive
      // requests are limited to 64 KB, so uploads can't use it.
      keepalive: method !== 'GET' && !isForm,
    })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', null)
  }
  if (response.ok) return parseSuccess<T>(response)
  throw await toApiError(response, token !== null)
}

async function parseSuccess<T>(response: Response): Promise<T> {
  if (response.status === 204) return undefined as T
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}

async function toApiError(response: Response, hadToken: boolean): Promise<ApiError> {
  const body = await readJson(response)
  const code = errorCode(body) ?? (response.status === 401 ? 'UNAUTHORIZED' : 'UNKNOWN')
  if (response.status === 401 && hadToken && !CREDENTIAL_ERROR_CODES.has(code)) {
    // Expired or revoked token: forget it and let the app send the user to the login page.
    setToken(null)
    unauthorizedHandler?.()
  }
  return new ApiError(response.status, code, body)
}

async function readJson(response: Response): Promise<unknown> {
  try {
    const text = await response.text()
    return text ? JSON.parse(text) : null
  } catch {
    return null
  }
}

function errorCode(body: unknown): string | null {
  if (body && typeof body === 'object' && 'code' in body && typeof body.code === 'string') return body.code
  return null
}

export function isApiError(error: unknown, status?: number): error is ApiError {
  return error instanceof ApiError && (status === undefined || error.status === status)
}
