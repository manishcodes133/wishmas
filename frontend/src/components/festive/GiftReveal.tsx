import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import { useState, type ReactNode } from 'react'
import { cn } from '@/lib/cn'

export interface GiftRevealProps {
  /** Content revealed when the gift opens (e.g. the giftee's name and wishlist link). */
  children: ReactNode
  /** Accessible label for the closed gift button. */
  label?: string
  /** Controlled state; omit to let the user open it. */
  revealed?: boolean
  onReveal?: () => void
  className?: string
}

const sparkleAngles = [0, 45, 90, 135, 180, 225, 270, 315]

/**
 * One-shot gift-opening animation: the lid lifts, a short gold sparkle burst plays once, and the
 * content rises in. Reduced-motion users get an instant cross-fade. Plays only on interaction.
 */
export function GiftReveal({ children, label = 'Open your gift', revealed, onReveal, className }: GiftRevealProps) {
  const [internal, setInternal] = useState(false)
  const isRevealed = revealed ?? internal
  const reduceMotion = useReducedMotion()

  const open = () => {
    if (revealed === undefined) setInternal(true)
    onReveal?.()
  }

  return (
    <div className={cn('relative flex min-h-64 items-center justify-center', className)}>
      <AnimatePresence mode="wait" initial={false}>
        {!isRevealed ? (
          <motion.button
            key="gift"
            type="button"
            onClick={open}
            aria-label={label}
            exit={reduceMotion ? { opacity: 0 } : { opacity: 0, scale: 0.9, transition: { delay: 0.35, duration: 0.2 } }}
            whileHover={reduceMotion ? undefined : { y: -3 }}
            whileTap={reduceMotion ? undefined : { scale: 0.97 }}
            className="group relative flex flex-col items-center gap-4 rounded-panel p-4 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-focus"
          >
            <svg viewBox="0 0 120 120" className="size-36 drop-shadow-lg" aria-hidden="true">
              {/* box */}
              <rect x="18" y="52" width="84" height="56" rx="8" className="fill-primary" />
              <rect x="54" y="52" width="12" height="56" className="fill-gold" />
              {/* lid (lifts on exit) */}
              <motion.g
                exit={reduceMotion ? undefined : { y: -28, rotate: -8, transition: { duration: 0.35, ease: [0.22, 1, 0.36, 1] } }}
                style={{ transformOrigin: '60px 50px' }}
              >
                <rect x="12" y="38" width="96" height="18" rx="6" className="fill-secondary" />
                <rect x="54" y="38" width="12" height="18" className="fill-gold" />
                <path d="M60 38c-6-15-24-17-23-6 .6 6.5 13 6 23 6Zm0 0c6-15 24-17 23-6-.6 6.5-13 6-23 6Z" className="fill-accent" />
              </motion.g>
            </svg>
            <span className="text-label text-primary group-hover:underline">{label}</span>
          </motion.button>
        ) : (
          <motion.div
            key="content"
            initial={reduceMotion ? { opacity: 0 } : { opacity: 0, y: 16, scale: 0.96 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}
            className="relative w-full"
            aria-live="polite"
          >
            {!reduceMotion && (
              <span className="pointer-events-none absolute left-1/2 top-1/2" aria-hidden="true">
                {sparkleAngles.map((angle) => (
                  <motion.span
                    key={angle}
                    className="absolute block size-2 rounded-full bg-gold"
                    initial={{ x: 0, y: 0, opacity: 1, scale: 1 }}
                    animate={{
                      x: Math.cos((angle * Math.PI) / 180) * 90,
                      y: Math.sin((angle * Math.PI) / 180) * 70,
                      opacity: 0,
                      scale: 0.4,
                    }}
                    transition={{ duration: 0.8, ease: 'easeOut' }}
                  />
                ))}
              </span>
            )}
            {children}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}
