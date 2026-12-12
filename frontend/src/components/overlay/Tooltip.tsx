import { AnimatePresence, motion } from 'framer-motion'
import { cloneElement, useEffect, useId, useRef, useState, type ReactElement } from 'react'
import { cn } from '@/lib/cn'

export interface TooltipProps {
  /** Short supplementary text. Never put essential information only in a tooltip. */
  content: string
  /** A single focusable element (usually an icon Button). */
  children: ReactElement<{ 'aria-describedby'?: string }>
  side?: 'top' | 'bottom'
  delayMs?: number
}

const sideStyles = {
  top: 'bottom-full mb-2',
  bottom: 'top-full mt-2',
}

/** Hover/focus tooltip (WAI-ARIA tooltip pattern). Escape hides it. */
export function Tooltip({ content, children, side = 'top', delayMs = 300 }: TooltipProps) {
  const [open, setOpen] = useState(false)
  const id = useId()
  const timer = useRef<number | undefined>(undefined)

  const show = (immediate = false) => {
    window.clearTimeout(timer.current)
    if (immediate) setOpen(true)
    else timer.current = window.setTimeout(() => setOpen(true), delayMs)
  }
  const hide = () => {
    window.clearTimeout(timer.current)
    setOpen(false)
  }

  useEffect(() => () => window.clearTimeout(timer.current), [])

  return (
    <span
      className="relative inline-flex"
      onPointerEnter={(event) => event.pointerType === 'mouse' && show()}
      onPointerLeave={hide}
      onFocus={() => show(true)}
      onBlur={hide}
      onKeyDown={(event) => event.key === 'Escape' && hide()}
    >
      {cloneElement(children, { 'aria-describedby': id })}
      <AnimatePresence>
        {open && (
          <motion.span
            role="tooltip"
            id={id}
            initial={{ opacity: 0, y: side === 'top' ? 4 : -4 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.12 }}
            className={cn(
              'pointer-events-none absolute left-1/2 z-50 w-max max-w-60 -translate-x-1/2 rounded-lg bg-surface-inverse px-2.5 py-1.5 text-caption text-ink-inverse shadow-raised',
              sideStyles[side],
            )}
          >
            {content}
          </motion.span>
        )}
      </AnimatePresence>
      {/* Always present so aria-describedby resolves even while hidden. */}
      {!open && (
        <span id={id} className="sr-only">
          {content}
        </span>
      )}
    </span>
  )
}
