import { ShieldAlert } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ButtonLink } from '@/components/ui/Button'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** Signed in, but this area needs a different role. */
export function ForbiddenPage() {
  useDocumentTitle('No access')
  return (
    <div className="container-page py-16">
      <EmptyState
        variant="plain"
        icon={<ShieldAlert aria-hidden="true" />}
        title="You don’t have access to this area"
        description="Your account doesn’t have the permissions this page needs. If you think that’s a mistake, ask a platform administrator."
        action={<ButtonLink to="/app">Go to your home</ButtonLink>}
      />
    </div>
  )
}
