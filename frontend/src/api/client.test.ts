import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, getToken, onUnauthorized, setToken } from './client'

function respond(status: number, body?: unknown) {
  const text = body === undefined ? '' : JSON.stringify(body)
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(status === 204 ? null : text, { status })))
}

describe('api client', () => {
  const unauthorized = vi.fn()

  beforeEach(() => onUnauthorized(unauthorized))
  afterEach(() => {
    onUnauthorized(null)
    unauthorized.mockReset()
    vi.unstubAllGlobals()
  })

  it('sends the bearer token and parses JSON', async () => {
    setToken('abc')
    respond(200, { id: '1' })
    await expect(api('GET', '/spaces')).resolves.toEqual({ id: '1' })
    const [url, init] = vi.mocked(fetch).mock.calls[0]
    expect(url).toBe('/api/spaces')
    expect((init?.headers as Record<string, string>).Authorization).toBe('Bearer abc')
  })

  it('returns undefined for 204', async () => {
    respond(204)
    await expect(api('DELETE', '/x')).resolves.toBeUndefined()
  })

  it('turns an error body into its code', async () => {
    respond(404, { code: 'LIST_NOT_FOUND', message: 'gone' })
    const error = await api('GET', '/x').catch((caught: unknown) => caught)
    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status: 404, code: 'LIST_NOT_FOUND' })
  })

  it('falls back to UNKNOWN for a body without code', async () => {
    respond(500, 'oops')
    await expect(api('GET', '/x')).rejects.toMatchObject({ status: 500, code: 'UNKNOWN' })
  })

  it('reports network failures as NETWORK_ERROR', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')))
    await expect(api('GET', '/x')).rejects.toMatchObject({ status: 0, code: 'NETWORK_ERROR' })
  })

  it('drops the token and notifies on a 401 for an authenticated request', async () => {
    setToken('expired')
    respond(401, { code: 'TOKEN_REVOKED' })
    await expect(api('GET', '/spaces')).rejects.toMatchObject({ status: 401, code: 'TOKEN_REVOKED' })
    expect(getToken()).toBeNull()
    expect(unauthorized).toHaveBeenCalledOnce()
  })

  it('keeps the session when a 401 only means wrong credentials', async () => {
    setToken('valid')
    respond(401, { code: 'INVALID_CREDENTIALS' })
    await expect(api('POST', '/auth/change-password', {})).rejects.toMatchObject({ code: 'INVALID_CREDENTIALS' })
    expect(getToken()).toBe('valid')
    expect(unauthorized).not.toHaveBeenCalled()
  })

  it('does not notify for a 401 without a token (e.g. a failed login)', async () => {
    respond(401, { code: 'INVALID_CREDENTIALS' })
    await expect(api('POST', '/auth/login', {})).rejects.toBeInstanceOf(ApiError)
    expect(unauthorized).not.toHaveBeenCalled()
  })
})
