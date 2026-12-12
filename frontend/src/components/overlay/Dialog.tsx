import { X } from 'lucide-react'
import { AnimatePresence, motion } from 'framer-motion'
import { useEffect, useId, useRef, type ReactNode } from 'react'
import { cn } from '@/lib/cn'

export type DialogSize = 'sm' | 'md' | 'lg'

const sizes: Record<DialogSize, string> = { sm: 'sm:max-w-md', md: 'sm:max-w-lg', lg: 'sm:max-w-2xl' }

export interface DialogProps {
  open: boolean
  onClose: () => void
  title: ReactNode
  description?: ReactNode
  children?: ReactNode
  /** Buttons rendered in the footer, right-aligned (stacked full-width on mobile). */
  footer?: ReactNode
  size?: DialogSize
  /** Prevent closing via Escape/backdrop (e.g. while a request is pending). */
  dismissible?: boolean
  hideCloseButton?: boolean
}

/**
 * Modal dialog on the native <dialog> element: the browser provides focus trapping, the top
 * layer, Escape handling and inertness of the page behind. Focus returns to the trigger on close.
 * On mobile it docks to the bottom of the screen as a sheet. Put `data-autofocus` on the element
 * that should receive focus first; otherwise the browser focuses the first focusable element.
 */
export function Dialog(props: DialogProps) {
  return <AnimatePresence>{props.open && <DialogPanel {...props} />}</AnimatePresence>
}

function DialogPanel({ onClose, title, description, children, footer, size = 'md', dismissible = true, hideCloseButton }: DialogProps) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  const descriptionId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    const previouslyFocused = document.activeElement as HTMLElement | null
    if (!dialog.open) dialog.showModal()
    // Explicit initial focus: mark an element with data-autofocus (React's autoFocus runs before
    // showModal, while the dialog is still closed, so it cannot be relied on).
    dialog.querySelector<HTMLElement>('[data-autofocus]')?.focus()
    const { overflow } = document.documentElement.style
    document.documentElement.style.overflow = 'hidden'
    return () => {
      document.documentElement.style.overflow = overflow
      if (dialog.open) dialog.close()
      previouslyFocused?.focus?.()
    }
  }, [])

  return (
    <motion.dialog
      ref={ref}
      aria-labelledby={titleId}
      aria-describedby={description ? descriptionId : undefined}
      onCancel={(event) => {
        event.preventDefault() // we animate out instead of letting the browser close instantly
        if (dismissible) onClose()
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget && dismissible) onClose()
      }}
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      transition={{ duration: 0.18 }}
      className={cn(
        'm-0 mt-auto max-h-[92dvh] w-full max-w-none overflow-visible bg-transparent p-0 text-ink',
        'sm:m-auto sm:max-h-[85dvh] sm:px-4',
        sizes[size],
      )}
    >
      <motion.div
        initial={{ opacity: 0, y: 24, scale: 0.98 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        exit={{ opacity: 0, y: 16, scale: 0.98 }}
        transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
        className="flex max-h-[92dvh] flex-col rounded-t-panel bg-surface shadow-overlay sm:max-h-[85dvh] sm:rounded-panel"
      >
        <header className="flex items-start gap-4 px-5 pt-5 sm:px-6 sm:pt-6">
          <div className="min-w-0 flex-1">
            <h2 id={titleId} className="text-subheading text-ink">
              {title}
            </h2>
            {description && (
              <p id={descriptionId} className="mt-1 text-body-sm text-ink-muted">
                {description}
              </p>
            )}
          </div>
          {!hideCloseButton && dismissible && (
            <button
              type="button"
              onClick={onClose}
              aria-label="Close dialog"
              className="-mr-2 -mt-1 flex size-10 shrink-0 items-center justify-center rounded-full text-ink-muted transition-colors hover:bg-surface-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-focus"
            >
              <X className="size-5" aria-hidden="true" />
            </button>
          )}
        </header>
        {children && <div className="min-h-0 flex-1 overflow-y-auto px-5 py-4 sm:px-6">{children}</div>}
        {footer && (
          <footer className="flex flex-col-reverse gap-2 border-t border-border px-5 py-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:flex-row sm:justify-end sm:px-6">
            {footer}
          </footer>
        )}
      </motion.div>
    </motion.dialog>
  )
}
