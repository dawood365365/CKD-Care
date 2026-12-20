import { ButtonLink } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/feedback'

export function NotFoundPage() {
  return (
    <EmptyState title="Page not found" action={<ButtonLink to="/">Back to overview</ButtonLink>}>
      The page may have moved, or the record may have been archived.
    </EmptyState>
  )
}
