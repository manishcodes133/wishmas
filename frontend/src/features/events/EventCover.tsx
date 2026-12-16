import { Gift, PartyPopper, Repeat2, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { cn } from '@/lib/cn'
import type { EventType } from './types'

const icons = { SECRET_SANTA: Gift, GIFT_EXCHANGE: Repeat2, CHRISTMAS_CELEBRATION: PartyPopper, CUSTOM: Sparkles } satisfies Record<EventType, unknown>

/** The event's cover picture, or a restrained festive panel when there is none (or it fails to load). */
export function EventCover({ src, type, className }: { src: string | null; type: EventType; className?: string }) {
  const [failed, setFailed] = useState(false)
  const Icon = icons[type]
  if (src && !failed) {
    return <img src={src} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setFailed(true)} className={cn('w-full object-cover', className)} />
  }
  return (
    <div aria-hidden="true" className={cn('flex w-full items-center justify-center bg-primary text-primary-ink', className)}>
      <div className="flex size-12 items-center justify-center rounded-full bg-white/10 ring-1 ring-gold-300/60">
        <Icon className="size-6 text-gold-300" />
      </div>
    </div>
  )
}
