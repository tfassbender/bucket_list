import { Navigate, Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { AccountPage } from './pages/account/AccountPage'
import { ForgotPasswordPage } from './pages/auth/ForgotPasswordPage'
import { LoginPage } from './pages/auth/LoginPage'
import { RegisterPage } from './pages/auth/RegisterPage'
import { ResetPasswordPage } from './pages/auth/ResetPasswordPage'
import { VerifyEmailPage } from './pages/auth/VerifyEmailPage'
import { HomePage } from './pages/home/HomePage'
import { InvitePage } from './pages/invite/InvitePage'
import { ItemPage } from './pages/item/ItemPage'
import { ListPage } from './pages/list/ListPage'
import { SpaceSettingsPage } from './pages/space/SpaceSettingsPage'
import { useRefreshOnPageShow } from './sync/useRefreshOnPageShow'

export function App() {
  useRefreshOnPageShow()
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/verify-email" element={<VerifyEmailPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/" element={<RequireAuth><HomePage /></RequireAuth>} />
      <Route path="/account" element={<RequireAuth><AccountPage /></RequireAuth>} />
      <Route path="/invite/:token" element={<RequireAuth><InvitePage /></RequireAuth>} />
      <Route path="/spaces/:spaceId/settings" element={<RequireAuth><SpaceSettingsPage /></RequireAuth>} />
      <Route path="/spaces/:spaceId/lists/:listId" element={<RequireAuth><ListPage /></RequireAuth>} />
      <Route path="/spaces/:spaceId/lists/:listId/items/:itemId" element={<RequireAuth><ItemPage /></RequireAuth>} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
