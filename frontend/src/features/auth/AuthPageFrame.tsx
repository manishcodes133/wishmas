import type { ReactNode } from 'react'
import { Snowfall } from '@/components/festive/Snowfall'
import { FadeIn } from '@/components/motion/FadeIn'
import { Card } from '@/components/ui/Card'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** Centered card used by every sign-in / sign-up / recovery page. */
export function AuthPageFrame({
  title,
  description,
  children,
  footer,
}: {
  title: string
  description?: ReactNode
  children: ReactNode
  footer?: ReactNode
}) {
  useDocumentTitle(title)
  return (
    <div className="relative overflow-hidden">
      <Snowfall density={0.00003} />
      <div className="container-page relative flex justify-center py-10 sm:py-16">
        <FadeIn className="w-full max-w-md" y={24}>
          <div className="mb-5 flex items-center gap-3" aria-hidden="true">
            <span className="h-px flex-1 bg-gradient-to-r from-transparent to-gold" />
            <span className="size-2 rotate-45 bg-gold" />
            <span className="h-px flex-1 bg-gradient-to-l from-transparent to-gold" />
          </div>
          <h1 className="text-center text-title text-ink">{title}</h1>
          {description && <p className="mt-2 text-center text-body text-ink-muted">{description}</p>}
          <Card padding="lg" className="mt-6 border-t-2 border-t-gold shadow-raised">
            {children}
          </Card>
          {footer && <div className="mt-6 text-center text-body-sm text-ink-muted">{footer}</div>}
        </FadeIn>
      </div>
    </div>
  )
}
