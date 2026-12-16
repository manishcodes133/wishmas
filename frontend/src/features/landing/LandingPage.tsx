import { Lock, Ticket } from 'lucide-react'
import { FestiveBackdrop } from '@/components/festive/Ornaments'
import { LightString } from '@/components/festive/LightString'
import { Snowfall } from '@/components/festive/Snowfall'
import { FadeIn } from '@/components/motion/FadeIn'
import { Spotlight } from '@/components/motion/Spotlight'
import { WordReveal } from '@/components/motion/WordReveal'
import { ButtonLink } from '@/components/ui/Button'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { cn } from '@/lib/cn'
import { GiftTagDraw } from './GiftTagDraw'
import { audiences, privacyPoints, stages, steps, type Stage } from './content'

const stageRibbon: Record<Stage['tone'], string> = {
  primary: 'bg-primary',
  gold: 'bg-gold',
  accent: 'bg-accent',
}

function SectionHeading({ id, title, description, className }: { id: string; title: string; description?: string; className?: string }) {
  return (
    <div className={cn('max-w-2xl', className)}>
      <h2 id={id} className="text-title text-ink">
        {title}
      </h2>
      {description && <p className="mt-3 text-body-lg text-ink-muted">{description}</p>}
    </div>
  )
}

export function LandingPage() {
  useDocumentTitle()

  return (
    <>
      {/* Hero: the headline on one side, a draw you can try on the other. */}
      <section aria-labelledby="hero-heading" className="relative overflow-hidden">
        <Snowfall />
        <LightString className="absolute inset-x-0 top-0 opacity-90" />
        <div className="container-page relative grid items-center gap-16 pb-20 pt-24 sm:pt-28 lg:grid-cols-[1.15fr_1fr] lg:gap-12 lg:pb-28">
          <div>
            <FadeIn y={8}>
              <p className="inline-flex items-center gap-2 rounded-full border border-gold/60 bg-gold-soft px-3 py-1 text-caption text-gold-ink">
                <span className="size-1.5 rotate-45 bg-gold" aria-hidden="true" />
                Secret Santa, beautifully organized
              </p>
            </FadeIn>
            <h1 id="hero-heading" className="mt-5 max-w-[14ch] text-display text-ink">
              <span className="sr-only">Draw names, share wishlists, keep the surprise.</span>
              <WordReveal
                className="block"
                words={[
                  'Draw',
                  'names,',
                  'share',
                  'wishlists,',
                  'keep',
                  'the',
                  <em key="s" className="text-gold-gradient pr-1 font-normal italic">
                    surprise.
                  </em>,
                ]}
              />
            </h1>
            <p className="mt-6 max-w-xl text-body-lg text-ink-muted">
              Wishmas runs your Secret Santa from start to finish: invitations, wishlists, a fair draw and anonymous
              chat. Only the giver ever knows who they’re giving to.
            </p>
            <div className="mt-9 flex flex-col gap-3 sm:flex-row">
              <ButtonLink to="/signup?intent=create-event" size="lg">
                Create an event
              </ButtonLink>
              <ButtonLink to="/join" size="lg" variant="outline" leftIcon={<Ticket className="size-4" aria-hidden="true" />}>
                Join with an invitation
              </ButtonLink>
            </div>
          </div>
          <div className="pt-16 lg:pt-0">
            <GiftTagDraw />
          </div>
        </div>
      </section>

      {/* How it works: a true sequence, drawn as a ribbon with four knots. */}
      <section id="how-it-works" aria-labelledby="how-heading" className="scroll-mt-20 border-y border-border bg-surface py-20 sm:py-24">
        <div className="container-page">
          <SectionHeading id="how-heading" title="How a Wishmas exchange works" />
          <ol className="relative mt-14 grid gap-10 md:grid-cols-4 md:gap-8">
            <span className="absolute left-[1.0625rem] top-2 bottom-2 w-0.5 bg-accent md:inset-x-0 md:top-[1.0625rem] md:bottom-auto md:h-0.5 md:w-auto" aria-hidden="true" />
            {steps.map(({ title, description }, index) => (
              <FadeIn as="li" key={title} delay={index * 0.12} className="relative pl-14 md:pl-0">
                <span className="absolute left-0 top-0 flex size-9 items-center justify-center rounded-full bg-surface font-display text-subheading text-accent shadow-card ring-2 ring-accent transition-transform duration-300 hover:scale-110 md:relative">
                  {index + 1}
                </span>
                <h3 className="text-subheading text-ink md:mt-6">{title}</h3>
                <p className="mt-2 max-w-xs text-body-sm text-ink-muted">{description}</p>
              </FadeIn>
            ))}
          </ol>
        </div>
      </section>

      {/* Features, grouped by when you use them. */}
      <section id="features" aria-labelledby="features-heading" className="scroll-mt-20 py-20 sm:py-24">
        <div className="container-page">
          <SectionHeading
            id="features-heading"
            title="Something for every week of the season"
            description="Wishmas stays useful after the names are drawn, right through to exchange day."
          />
          <div className="mt-14 grid gap-12 lg:grid-cols-3 lg:gap-10">
            {stages.map((stage, stageIndex) => (
              <FadeIn as="section" key={stage.name} delay={stageIndex * 0.1} aria-labelledby={`stage-${stage.tone}`}>
                <div className="flex items-center gap-3">
                  <span className={cn('h-1 w-8 rounded-full', stageRibbon[stage.tone])} aria-hidden="true" />
                  <h3 id={`stage-${stage.tone}`} className="text-subheading text-ink">
                    {stage.name}
                  </h3>
                </div>
                <ul className="mt-6 flex flex-col gap-3">
                  {stage.features.map(({ title, description, icon: Icon }) => (
                    <li key={title}>
                      <Spotlight
                        tilt
                        className="group flex gap-4 rounded-card border border-border bg-surface p-5 shadow-card hover:border-gold hover:shadow-raised"
                      >
                        <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-secondary-soft text-secondary transition-transform duration-300 group-hover:rotate-[-8deg] group-hover:scale-110">
                          <Icon className="size-5" aria-hidden="true" />
                        </span>
                        <div>
                          <p className="text-body font-semibold text-ink">{title}</p>
                          <p className="mt-1 text-body-sm text-ink-muted">{description}</p>
                        </div>
                      </Spotlight>
                    </li>
                  ))}
                </ul>
              </FadeIn>
            ))}
          </div>
        </div>
      </section>

      {/* Privacy: the one dark, decorated band on the page. */}
      <section
        id="privacy"
        aria-labelledby="privacy-heading"
        className="relative scroll-mt-16 overflow-hidden bg-surface-inverse py-20 text-ink-inverse sm:py-24"
      >
        <FestiveBackdrop tone="dark" className="opacity-40" />
        <div className="container-page relative grid gap-12 lg:grid-cols-[1fr_1.4fr] lg:gap-16">
          <div>
            <Lock className="size-7 text-gold" aria-hidden="true" />
            <h2 id="privacy-heading" className="mt-5 text-title text-white">
              The secret stays a secret
            </h2>
            <p className="mt-3 max-w-md text-body-lg text-green-200">
              A Secret Santa only works if nobody can peek. Wishmas is built so that nobody can, including the organizer.
            </p>
          </div>
          <dl className="grid gap-8 sm:grid-cols-3 lg:gap-6">
            {privacyPoints.map(({ title, text }) => (
              <div key={title} className="border-t border-gold/50 pt-5">
                <dt className="text-body font-semibold text-white">{title}</dt>
                <dd className="mt-2 text-body-sm text-green-200">{text}</dd>
              </div>
            ))}
          </dl>
        </div>
      </section>

      {/* Who it's for */}
      <section id="benefits" aria-labelledby="benefits-heading" className="scroll-mt-20 py-20 sm:py-24">
        <div className="container-page grid gap-12 lg:grid-cols-[1fr_2fr]">
          <SectionHeading
            id="benefits-heading"
            title="Less admin for organizers, better gifts for everyone"
          />
          <div className="grid gap-10 sm:grid-cols-2">
            {audiences.map(({ title, points }) => (
              <div key={title}>
                <h3 className="text-subheading text-ink">{title}</h3>
                <ul className="mt-4 flex flex-col gap-3">
                  {points.map((point) => (
                    <li key={point} className="border-l-2 border-gold pl-4 text-body text-neutral-700">
                      {point}
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Closing call to action */}
      <section aria-labelledby="cta-heading" className="border-t border-border">
        <div className="container-page flex flex-col items-start gap-8 py-16 sm:py-20 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <h2 id="cta-heading" className="text-title text-ink">
              Start your exchange
            </h2>
            <p className="mt-2 text-body-lg text-ink-muted">Set it up in a few minutes. Invite people whenever you’re ready.</p>
          </div>
          <div className="flex flex-col gap-3 sm:flex-row">
            <ButtonLink to="/signup?intent=create-event" size="lg" variant="festive">
              Create an event
            </ButtonLink>
            <ButtonLink to="/join" size="lg" variant="outline">
              I have an invitation
            </ButtonLink>
          </div>
        </div>
      </section>
    </>
  )
}
