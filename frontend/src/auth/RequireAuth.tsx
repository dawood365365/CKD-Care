import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { Alert, Spinner } from '@/components/ui/feedback'
import type { Role } from '@/lib/types'
import { useAuth } from './AuthProvider'

export function RequireAuth({ children, roles }: { children: ReactNode; roles?: Role[] }) {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <Spinner className="p-8" label="Checking your session…" />
  if (!user) return <Navigate to="/sign-in" replace state={{ from: location.pathname }} />
  if (roles && !roles.includes(user.role)) {
    return (
      <div className="p-6">
        <Alert tone="warning" title="Not available for your role">
          This page is for {roles.map((r) => r.toLowerCase()).join(' / ')} accounts.
        </Alert>
      </div>
    )
  }
  return <>{children}</>
}
