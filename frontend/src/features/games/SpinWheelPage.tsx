import { useQueryClient } from '@tanstack/react-query'
import { CheckCircle2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { GameError, GameShell } from './GameShell'
import { gameKeys, useCompleteSpin, useSpin, useSpinWheel } from './hooks'
import type { SpinOutcome, SpinResult } from './types'

const colours = ['#8a1220', '#fff8ee', '#c9a227', '#1f5f3f']
const textColours = ['#ffffff', '#8a1220', '#2b1d00', '#ffffff']

/** Rotation (degrees) that puts segment `index` under the pointer at the top. */
function restingAngle(index: number, count: number) {
  const segment = 360 / count
  return 360 - (index * segment + segment / 2)
}

/** Christmas Spin Wheel: one free spin a day for a festive task. The server draws the outcome; no prizes. */
export function SpinWheelPage() {
  const event = useCurrentEvent()
  const client = useQueryClient()
  const view = useSpin(event.id)
  const spin = useSpinWheel(event.id)
  const complete = useCompleteSpin(event.id)
  const [rotation, setRotation] = useState<number | null>(null)
  const [landed, setLanded] = useState<SpinResult | null>(null)
  const [spinning, setSpinning] = useState(false)

  return (
    <GameShell
      eventId={event.id}
      title="Christmas spin wheel"
      intro="One spin a day lands on a small festive task. There are no prizes or points, just a bit of Christmas cheer."
    >
      {view.isPending ? (
        <Skeleton className="h-96 w-full" />
      ) : view.isError ? (
        <GameError error={view.error} onRetry={() => void view.refetch()} what="The spin wheel" />
      ) : (
        (() => {
          const outcomes = view.data.outcomes
          const today = landed ?? view.data.today ?? null
          const angle = rotation ?? (today ? restingAngle(today.index, outcomes.length) : 0)
          const showResult = today && !spinning
          return (
            <>
              <div className="flex flex-col items-center gap-5">
                <Wheel outcomes={outcomes} angle={angle} onSettled={() => setSpinning(false)} />
                {view.data.canSpin && !landed && (
                  <Button
                    size="lg"
                    isLoading={spin.isPending}
                    disabled={spinning}
                    onClick={() =>
                      spin.mutate(undefined, {
                        onSuccess: (result) => {
                          // With reduced motion there is no transition (and no transitionend): show the result at once.
                          setSpinning(!window.matchMedia?.('(prefers-reduced-motion: reduce)').matches)
                          setLanded(result)
                          // Several full turns, then land on the server's outcome.
                          setRotation(360 * 6 + restingAngle(result.index, outcomes.length))
                          void client.invalidateQueries({ queryKey: gameKeys.activities(event.id) })
                        },
                      })
                    }
                  >
                    Spin the wheel
                  </Button>
                )}
                {spin.isError && (
                  <Alert tone="warning" title="No spin this time">
                    {describeAuthError(spin.error)}
                  </Alert>
                )}
              </div>
              {showResult && (
                <Card className="flex flex-col gap-2 text-center" role="status">
                  <p className="text-caption text-ink-subtle">Today’s festive task</p>
                  <h3 className="text-heading text-ink">{today.outcome.label}</h3>
                  <p className="text-body text-ink">{today.outcome.description}</p>
                  {today.completed ? (
                    <p className="inline-flex items-center justify-center gap-1.5 text-label font-semibold text-success">
                      <CheckCircle2 className="size-4" aria-hidden="true" />
                      Done. Come back tomorrow for another spin!
                    </p>
                  ) : (
                    <Button
                      className="self-center"
                      variant="secondary"
                      isLoading={complete.isPending}
                      onClick={() => complete.mutate(undefined, { onSuccess: (r) => setLanded(r) })}
                    >
                      I did it
                    </Button>
                  )}
                </Card>
              )}
              {!view.data.canSpin && !today && (
                <p className="text-center text-body-sm text-ink-muted">Only confirmed participants can spin while the event is running.</p>
              )}
            </>
          )
        })()
      )}
    </GameShell>
  )
}

function Wheel({ outcomes, angle, onSettled }: { outcomes: SpinOutcome[]; angle: number; onSettled: () => void }) {
  const count = outcomes.length
  const segment = 360 / count
  const r = 150
  const point = (deg: number, radius = r) => {
    const rad = ((deg - 90) * Math.PI) / 180
    return [160 + radius * Math.cos(rad), 160 + radius * Math.sin(rad)] as const
  }
  return (
    <div className="relative w-full max-w-sm">
      <div aria-hidden="true" className="absolute left-1/2 top-0 z-10 -translate-x-1/2 text-3xl leading-none text-gold-ink drop-shadow">
        ▼
      </div>
      <svg
        viewBox="0 0 320 320"
        role="img"
        aria-label={`Spin wheel with ${count} festive tasks`}
        className="w-full transition-transform duration-[4000ms] ease-[cubic-bezier(0.17,0.67,0.12,0.99)] motion-reduce:duration-0"
        style={{ transform: `rotate(${angle}deg)` }}
        onTransitionEnd={onSettled}
      >
        <circle cx="160" cy="160" r="156" fill="#c9a227" />
        {outcomes.map((o, i) => {
          const [x1, y1] = point(i * segment)
          const [x2, y2] = point((i + 1) * segment)
          const [tx, ty] = point(i * segment + segment / 2, r * 0.62)
          const c = i % colours.length
          return (
            <g key={o.key}>
              <path d={`M160,160 L${x1},${y1} A${r},${r} 0 0 1 ${x2},${y2} Z`} fill={colours[c]} stroke="#ffffff" strokeWidth="1.5" />
              <text
                x={tx}
                y={ty}
                fill={textColours[c]}
                fontSize="11"
                fontWeight="600"
                textAnchor="middle"
                dominantBaseline="middle"
                transform={`rotate(${i * segment + segment / 2}, ${tx}, ${ty})`}
              >
                {o.label}
              </text>
            </g>
          )
        })}
        <circle cx="160" cy="160" r="18" fill="#ffffff" stroke="#c9a227" strokeWidth="4" />
      </svg>
    </div>
  )
}
