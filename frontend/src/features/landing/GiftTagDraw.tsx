import { motion, useReducedMotion } from 'framer-motion'
import { Shuffle } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Button } from '@/components/ui/Button'
import { cn } from '@/lib/cn'

/**
 * Hero demo of the one thing Wishmas exists for: drawing a name. An example group of five, one
 * exclusion rule (your partner is never drawn for you), and a gift tag that shows the result.
 * Runs entirely in the browser with example names; nothing is sent anywhere.
 */
const PARTNER = 'Ben'
const group = ['Asha', PARTNER, 'Chloe', 'Dev', 'Emil']
const eligible = group.filter((name) => name !== PARTNER)

function pick(exclude?: string): string {
  const options = eligible.filter((name) => name !== exclude)
  return options[Math.floor(Math.random() * options.length)] ?? eligible[0]!
}

type Phase = 'idle' | 'drawing' | 'done'

export function GiftTagDraw() {
  const reduceMotion = useReducedMotion()
  const [phase, setPhase] = useState<Phase>('idle')
  const [shown, setShown] = useState<string | null>(null)
  const timers = useRef<number[]>([])

  useEffect(() => () => timers.current.forEach((id) => window.clearTimeout(id)), [])

  const draw = () => {
    timers.current.forEach((id) => window.clearTimeout(id))
    timers.current = []
    const result = pick(shown ?? undefined)
    if (reduceMotion) {
      setShown(result)
      setPhase('done')
      return
    }
    setPhase('drawing')
    // Cycle through names, slowing down like a wheel, then land on the result.
    const delays = [60, 70, 80, 95, 110, 130, 160, 200, 250]
    let elapsed = 0
    let previous = shown ?? ''
    delays.forEach((delay) => {
      elapsed += delay
      timers.current.push(
        window.setTimeout(() => {
          previous = pick(previous)
          setShown(previous)
        }, elapsed),
      )
    })
    timers.current.push(
      window.setTimeout(() => {
        setShown(result)
        setPhase('done')
      }, elapsed + 300),
    )
  }

  return (
    <div className="relative mx-auto w-full max-w-md lg:mx-0">
      {/* The tag, hanging from a gold string. */}
      <motion.div
        initial={reduceMotion ? false : { rotate: -9, y: -12, opacity: 0 }}
        animate={{ rotate: -3, y: 0, opacity: 1 }}
        transition={{ type: 'spring', stiffness: 90, damping: 9, delay: 0.2 }}
        style={{ transformOrigin: '9% 50%' }}
        className="relative"
      >
        <div
          className="relative bg-green-800 shadow-overlay py-8 pl-[22%] pr-8 text-white [clip-path:polygon(16%_0,100%_0,100%_100%,16%_100%,0_50%)] sm:py-10"
          role="img"
          aria-label={shown && phase === 'done' ? `Gift tag: to ${shown}, from your Secret Santa` : 'Blank gift tag'}
        >
          <span className="absolute left-[7%] top-1/2 size-4 -translate-y-1/2 rounded-full bg-background ring-2 ring-gold" aria-hidden="true" />
          <p className="text-body-sm text-green-200">To</p>
          <p
            className={cn(
              'min-h-[1.1em] text-display text-white transition-opacity',
              phase === 'drawing' && 'opacity-60',
            )}
            aria-hidden="true"
          >
            {shown ?? '?'}
          </p>
          <p className="mt-3 text-body-sm text-green-200">From your Secret Santa</p>
        </div>
        {/* String: starts in the tag's hole and rises out of frame. */}
        <svg
          className="pointer-events-none absolute bottom-1/2 left-[7%] h-40 w-20 overflow-visible text-gold"
          viewBox="0 0 80 160"
          fill="none"
          aria-hidden="true"
        >
          <path d="M8 160C10 120 34 96 22 60C14 34 30 12 40 0" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" />
        </svg>
      </motion.div>

      <div className="mt-8 flex flex-col gap-4 pl-1">
        <ul className="flex flex-wrap gap-2" aria-label="Example group">
          {group.map((name) => {
            const isPartner = name === PARTNER
            const isResult = phase === 'done' && name === shown
            return (
              <li
                key={name}
                className={cn(
                  'rounded-full border px-3 py-1 text-body-sm transition-colors',
                  isResult && 'border-primary bg-primary text-primary-ink',
                  !isResult && isPartner && 'border-dashed border-border-strong text-ink-muted line-through decoration-accent',
                  !isResult && !isPartner && 'border-border-strong bg-surface text-ink',
                )}
              >
                {name}
                {isPartner && <span className="sr-only"> (your partner, never drawn for you)</span>}
              </li>
            )
          })}
        </ul>
        <p className="max-w-sm text-body-sm text-ink-muted">
          Try a draw. Ben is your partner, so Wishmas never gives him to you, and no one ever draws themselves.
        </p>
        <div className="flex items-center gap-4">
          <Button variant="outline" onClick={draw} disabled={phase === 'drawing'} leftIcon={<Shuffle className="size-4" aria-hidden="true" />}>
            {phase === 'idle' ? 'Draw a name' : 'Draw again'}
          </Button>
          <p className="text-body-sm text-ink" aria-live="polite">
            {phase === 'done' && shown ? (
              <>
                You’re giving to <strong className="font-semibold">{shown}</strong>.
              </>
            ) : null}
          </p>
        </div>
      </div>
    </div>
  )
}
