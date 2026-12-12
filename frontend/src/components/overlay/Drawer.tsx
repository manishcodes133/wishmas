import { X } from 'lucide-react'
import { AnimatePresence, motion } from 'framer-motion'
import { useEffect, useId, useRef, type ReactNode } from 'react'
import { cn } from '@/lib/cn'

export interface DrawerProps {
  open: boolean
  onClose: () => void
  title: string
  /** Visually hide the title (still used as the accessible name). */
  hideTitle?: boolean
  side?: 'left' | 'right'
  children: ReactNode
}

/** Side sheet (mobile navigation, filters). Native <dialog> semantics, like Dialog. */
export function Drawer(props: DrawerProps) {
  return <AnimatePresence>{props.open && <DrawerPanel {...props} />}</AnimatePresence>
}

function DrawerPanel({ onClose, title, hideTitle, side = 'left', children }: DrawerProps) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    const previouslyFocused = document.activeElement as HTMLElement | null
    if (!dialog.open) dialog.showModal()
    const { overflow } = document.documentElement.style
    document.documentElement.style.overflow = 'hidden'
    return () => {
      document.documentElement.style.overflow = overflow
      if (dialog.open) dialog.close()
      previouslyFocused?.focus?.()
    }
  }, [])

  const offset = side === 'left' ? '-100%' : '100%'

  return (
    <motion.dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      transition={{ duration: 0.2 }}
      className={cn('m-0 h-dvh max-h-none w-full max-w-none bg-transparent p-0', side === 'right' && 'ml-auto')}
    >
      <motion.div
        initial={{ x: offset }}
        animate={{ x: 0 }}
        exit={{ x: offset }}
        transition={{ duration: 0.25, ease: [0.22, 1, 0.36, 1] }}
        className={cn(
          'flex h-full w-[min(20rem,85vw)] flex-col bg-surface shadow-overlay',
          side === 'right' && 'ml-auto',
        )}
      >
        <div className="flex h-16 shrink-0 items-center justify-between gap-3 border-b border-border px-4">
          <h2 id={titleId} className={cn('text-subheading', hideTitle && 'sr-only')}>
            {title}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close menu"
            className="ml-auto flex size-10 items-center justify-center rounded-full text-ink-muted hover:bg-surface-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-focus"
          >
            <X className="size-5" aria-hidden="true" />
          </button>
        </div>
        <div className="min-h-0 flex-1 overflow-y-auto">{children}</div>
      </motion.div>
    </motion.dialog>
  )
}
