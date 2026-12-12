import { ArrowRight, Check, Gift, Ticket } from 'lucide-react'
import { motion } from 'framer-motion'
import { FestiveBackdrop } from '@/components/festive/Ornaments'
import { Stepper } from '@/components/feedback/Progress'
import { FadeIn } from '@/components/motion/FadeIn'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { benefits, features, reassurances, steps } from './content'

function SectionIntro({ eyebrow, title, description, id }: { eyebrow: string; title: string; description: string; id: string }) {
  return (
    <FadeIn className="mx-auto mb-12 max-w-2xl text-center">
      <p className="eyebrow text-accent">{eyebrow}</p>
      <h2 id={id} className="mt-2 text-title text-ink">
        {title}
      </h2>
      <p className="mt-3 text-body-lg text-ink-muted">{description}</p>
    </FadeIn>
  )
}

/** Illustrative product preview built from real design-system components (not real data). */
function ProductPreview() {
  return (
    <figure className="relative mx-auto w-full max-w-md" aria-label="Illustration of an event in Wishmas">
      <motion.div
        initial={{ opacity: 0, y: 24, rotate: -1 }}
        animate={{ opacity: 1, y: 0, rotate: 0 }}
        transition={{ duration: 0.6, delay: 0.15, ease: [0.22, 1, 0.36, 1] }}
      >
        <Card variant="festive" padding="lg" className="flex flex-col gap-6" aria-hidden="true">
          <div className="flex items-start justify-between gap-4">
            <div>
              <p className="eyebrow text-gold-ink">Your event</p>
              <p className="mt-1 text-heading text-ink">Winter Gift Exchange</p>
            </div>
            <Badge tone="success" dot>
              Names drawn
            </Badge>
          </div>
          <Stepper
            currentIndex={2}
            steps={[
              { id: 'invite', label: 'Invite' },
              { id: 'wish', label: 'Wishlists' },
              { id: 'draw', label: 'Draw' },
              { id: 'reveal', label: 'Reveal' },
            ]}
          />
          <div className="rounded-card bg-surface-muted p-4">
            <div className="flex items-start gap-3">
              <Avatar anonymous size="sm" />
              <div className="rounded-card rounded-tl-sm bg-surface px-3.5 py-2.5 shadow-card">
                <p className="text-caption font-semibold text-accent">Secret Santa</p>
                <p className="text-body-sm text-ink">Quick question — do you prefer tea or coffee?</p>
              </div>
            </div>
          </div>
        </Card>
      </motion.div>
      <motion.div
        initial={{ opacity: 0, scale: 0.8 }}
        animate={{ opacity: 1, scale: 1 }}
        transition={{ duration: 0.4, delay: 0.5 }}
        className="absolute -right-3 -top-5 flex size-14 items-center justify-center rounded-full bg-accent text-white shadow-glow-gold sm:-right-6"
        aria-hidden="true"
      >
        <Gift className="size-6" />
      </motion.div>
      <figcaption className="sr-only">An example event showing progress and an anonymous chat message.</figcaption>
    </figure>
  )
}

export function LandingPage() {
  useDocumentTitle()

  return (
    <>
      {/* Hero */}
      <section aria-labelledby="hero-heading" className="relative overflow-hidden">
        <FestiveBackdrop className="opacity-70" />
        <div className="container-page relative grid items-center gap-14 pb-20 pt-12 sm:pt-16 lg:grid-cols-[1.1fr_1fr] lg:pb-28 lg:pt-20">
          <motion.div
            initial={{ opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.5, ease: [0.22, 1, 0.36, 1] }}
            className="text-center lg:text-left"
          >
            <Badge tone="gold" className="mb-5">
              Secret Santa, beautifully organized
            </Badge>
            <h1 id="hero-heading" className="text-display text-ink">
              Thoughtful gifting for <span className="text-primary">every team</span> and group.
            </h1>
            <p className="mx-auto mt-5 max-w-xl text-body-lg text-ink-muted lg:mx-0">
              Create a Christmas exchange in minutes, invite your people, collect wishlists and let Wishmas draw names
              fairly — while every Secret Santa stays a secret.
            </p>
            <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row lg:justify-start">
              <ButtonLink to="/signup?intent=create-event" size="lg" rightIcon={<ArrowRight className="size-4" aria-hidden="true" />}>
                Create an event
              </ButtonLink>
              <ButtonLink to="/join" size="lg" variant="outline" leftIcon={<Ticket className="size-4" aria-hidden="true" />}>
                Join an event
              </ButtonLink>
            </div>
            <ul className="mt-8 flex flex-wrap justify-center gap-x-6 gap-y-2 lg:justify-start">
              {reassurances.map(({ label, icon: Icon }) => (
                <li key={label} className="flex items-center gap-2 text-body-sm text-ink-muted">
                  <Icon className="size-4 text-secondary" aria-hidden="true" />
                  {label}
                </li>
              ))}
            </ul>
          </motion.div>
          <ProductPreview />
        </div>
      </section>

      {/* How it works */}
      <section id="how-it-works" aria-labelledby="how-heading" className="scroll-mt-20 bg-surface py-20 sm:py-24">
        <div className="container-page">
          <SectionIntro
            id="how-heading"
            eyebrow="How it works"
            title="From invitation to reveal in four steps"
            description="Wishmas guides organizers and participants through every stage of the exchange."
          />
          <ol className="grid gap-6 sm:grid-cols-2 lg:grid-cols-4">
            {steps.map(({ title, description, icon: Icon }, index) => (
              <FadeIn as="li" key={title} delay={index * 0.08} className="relative flex h-full flex-col rounded-card border border-border bg-background p-6">
                  <span className="mb-5 flex items-center gap-3">
                    <span className="flex size-11 items-center justify-center rounded-control bg-primary text-primary-ink shadow-card">
                      <Icon className="size-5" aria-hidden="true" />
                    </span>
                    <span className="text-caption font-semibold text-gold-ink">Step {index + 1}</span>
                  </span>
                  <h3 className="text-subheading text-ink">{title}</h3>
                  <p className="mt-2 text-body-sm text-ink-muted">{description}</p>
              </FadeIn>
            ))}
          </ol>
        </div>
      </section>

      {/* Features */}
      <section id="features" aria-labelledby="features-heading" className="scroll-mt-20 py-20 sm:py-24">
        <div className="container-page">
          <SectionIntro
            id="features-heading"
            eyebrow="Features"
            title="Everything your gift exchange needs"
            description="Thoughtful tools for the whole season — from the first invitation to the final reveal."
          />
          <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            {features.map(({ title, description, icon: Icon }, index) => (
              <FadeIn as="li" key={title} delay={(index % 4) * 0.06} className="h-full">
                  <Card interactive className="h-full">
                    <span className="mb-4 flex size-10 items-center justify-center rounded-control bg-secondary-soft text-primary">
                      <Icon className="size-5" aria-hidden="true" />
                    </span>
                    <h3 className="text-subheading text-ink">{title}</h3>
                    <p className="mt-1.5 text-body-sm text-ink-muted">{description}</p>
                  </Card>
              </FadeIn>
            ))}
          </ul>
        </div>
      </section>

      {/* Benefits */}
      <section id="benefits" aria-labelledby="benefits-heading" className="scroll-mt-20 bg-surface py-20 sm:py-24">
        <div className="container-page">
          <SectionIntro
            id="benefits-heading"
            eyebrow="Why Wishmas"
            title="Made for organizers, loved by participants"
            description="Less coordination, more celebration — with privacy built in from the start."
          />
          <div className="grid gap-6 lg:grid-cols-3">
            {benefits.map(({ audience, title, points, icon: Icon }, index) => (
              <FadeIn key={audience} delay={index * 0.08} className="h-full">
                <Card variant={index === 2 ? 'festive' : 'default'} padding="lg" className="h-full">
                  <Icon className="size-6 text-accent" aria-hidden="true" />
                  <p className="eyebrow mt-4 text-gold-ink">{audience}</p>
                  <h3 className="mt-1 text-heading text-ink">{title}</h3>
                  <ul className="mt-5 flex flex-col gap-3">
                    {points.map((point) => (
                      <li key={point} className="flex gap-3 text-body-sm text-neutral-700">
                        <Check className="mt-0.5 size-4 shrink-0 text-success" aria-hidden="true" />
                        {point}
                      </li>
                    ))}
                  </ul>
                </Card>
              </FadeIn>
            ))}
          </div>
        </div>
      </section>

      {/* Final CTA */}
      <section aria-labelledby="cta-heading" className="container-page pt-20 sm:pt-24">
        <FadeIn>
          <div className="relative overflow-hidden rounded-panel bg-surface-inverse px-6 py-14 text-center text-ink-inverse sm:px-12">
            <FestiveBackdrop tone="dark" className="opacity-60" />
            <div className="relative">
              <h2 id="cta-heading" className="text-title">
                Ready to start your exchange?
              </h2>
              <p className="mx-auto mt-3 max-w-xl text-body-lg text-green-100">
                Set up your event, invite everyone and let the festive fun begin.
              </p>
              <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
                <ButtonLink to="/signup?intent=create-event" size="lg" variant="festive">
                  Create an event
                </ButtonLink>
                <ButtonLink to="/join" size="lg" variant="outline" className="border-green-600 bg-transparent text-white hover:border-white hover:bg-green-800">
                  I have an invitation
                </ButtonLink>
              </div>
            </div>
          </div>
        </FadeIn>
      </section>
    </>
  )
}
