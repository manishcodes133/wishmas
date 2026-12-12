import { ArrowLeft, type LucideIcon } from 'lucide-react'
import { FestiveBackdrop } from '@/components/festive/Ornaments'
import { ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** Public placeholder for flows delivered by later phases (sign in, sign up, join). */
export function ComingSoonPage({ title, description, icon: Icon }: { title: string; description: string; icon: LucideIcon }) {
  useDocumentTitle(title)
  return (
    <section className="relative overflow-hidden">
      <FestiveBackdrop className="opacity-50" />
      <div className="container-page relative flex justify-center py-16 sm:py-24">
        <Card padding="lg" className="w-full max-w-md text-center">
          <span className="mx-auto mb-5 flex size-14 items-center justify-center rounded-full bg-secondary-soft text-primary ring-8 ring-primary-soft">
            <Icon className="size-6" aria-hidden="true" />
          </span>
          <h1 className="text-title text-ink">{title}</h1>
          <p className="mt-3 text-body text-ink-muted">{description}</p>
          <ButtonLink to="/" variant="outline" className="mt-8" leftIcon={<ArrowLeft className="size-4" aria-hidden="true" />}>
            Back to home
          </ButtonLink>
        </Card>
      </div>
    </section>
  )
}
