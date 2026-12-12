import { Compass } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ButtonLink } from '@/components/ui/Button'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

export function NotFoundPage() {
  useDocumentTitle('Page not found')
  return (
    <div className="container-page py-16">
      <EmptyState
        variant="plain"
        icon={<Compass aria-hidden="true" />}
        title="This page wandered off"
        description="The page you are looking for doesn’t exist or has moved."
        action={<ButtonLink to="/">Back to home</ButtonLink>}
      />
    </div>
  )
}
