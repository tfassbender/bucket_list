import { describe, expect, it } from 'vitest'
import { loginPath, safeRedirect } from './redirect'

describe('redirect after login', () => {
  it('keeps the intended in-app path', () => {
    expect(loginPath('/invite/abc')).toBe('/login?redirect=%2Finvite%2Fabc')
    expect(safeRedirect('/invite/abc')).toBe('/invite/abc')
  })

  it('never redirects to another site', () => {
    expect(safeRedirect('https://evil.example')).toBe('/')
    expect(safeRedirect('//evil.example')).toBe('/')
    expect(safeRedirect(null)).toBe('/')
  })
})
