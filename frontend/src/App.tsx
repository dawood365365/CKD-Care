import { Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { AppShell } from './components/layout/AppShell'
import { NotFoundPage } from './pages/NotFoundPage'
import { RequestAccessPage } from './pages/RequestAccessPage'
import { SessionExpiredPage } from './pages/SessionExpiredPage'
import { SignInPage } from './pages/SignInPage'

export function App() {
  return (
    <Routes>
      <Route path="/sign-in" element={<SignInPage />} />
      <Route path="/request-access" element={<RequestAccessPage />} />
      <Route path="/session-expired" element={<SessionExpiredPage />} />

      <Route
        element={
          <RequireAuth>
            <AppShell />
          </RequireAuth>
        }
      >
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
