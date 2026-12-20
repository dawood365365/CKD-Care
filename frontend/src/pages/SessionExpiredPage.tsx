import { ButtonLink } from '@/components/ui/button'
import { Alert } from '@/components/ui/feedback'
import { AuthLayout } from './AuthLayout'

export function SessionExpiredPage() {
  return (
    <AuthLayout title="Session ended">
      <Alert tone="warning" title="You were signed out">
        For patient privacy, sessions end after 15 minutes without activity. Unsaved changes were not kept.
      </Alert>
      <ButtonLink to="/sign-in" className="mt-6">
        Sign in again
      </ButtonLink>
    </AuthLayout>
  )
}
