import { api } from './client'
import type { AuthConfig, AuthResponse, Me } from './types'

export const authApi = {
  config: () => api<AuthConfig>('GET', '/auth/config'),
  me: () => api<Me>('GET', '/auth/me'),
  login: (email: string, password: string) => api<AuthResponse>('POST', '/auth/login', { email, password }),
  // The account starts in the language the user is looking at while registering.
  register: (email: string, displayName: string, password: string, language: string) =>
    api<AuthResponse>('POST', '/auth/register', { email, displayName, password, language }),
  verifyEmail: (token: string) => api<AuthResponse>('POST', '/auth/verify-email', { token }),
  resendVerification: (email: string) => api<void>('POST', '/auth/resend-verification', { email }),
  forgotPassword: (email: string) => api<void>('POST', '/auth/forgot-password', { email }),
  resetPassword: (token: string, newPassword: string) =>
    api<AuthResponse>('POST', '/auth/reset-password', { token, newPassword }),
  changePassword: (currentPassword: string, newPassword: string) =>
    api<AuthResponse>('POST', '/auth/change-password', { currentPassword, newPassword }),
  logoutAll: () => api<AuthResponse>('POST', '/auth/logout-all'),
  updateLanguage: (language: string) => api<Me>('PUT', '/auth/language', { language }),
  updateTheme: (theme: string) => api<Me>('PUT', '/auth/theme', { theme }),
  updateDisplayName: (displayName: string) => api<Me>('PUT', '/auth/display-name', { displayName }),
}
