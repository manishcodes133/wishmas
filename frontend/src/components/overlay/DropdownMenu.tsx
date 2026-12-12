import { AnimatePresence, motion } from 'framer-motion'
import { useEffect, useId, useRef, useState, type KeyboardEvent, type ReactNode, type RefObject } from 'react'
import { Link } from 'react-router'
import { cn } from '@/lib/cn'

export type DropdownItem =
  | {
      type?: 'item'
      label: string
      icon?: ReactNode
      onSelect?: () => void
      /** Renders the item as a router link. */
      to?: string
      tone?: 'default' | 'danger'
      disabled?: boolean
    }
  | { type: 'separator' }
  | { type: 'label'; label: string }

export interface DropdownMenuProps {
  /** Render the trigger; spread `props` onto a <button>. */
  trigger: (props: {
    ref: RefObject<HTMLButtonElement | null>
    onClick: () => void
    onKeyDown: (event: KeyboardEvent<HTMLButtonElement>) => void
    'aria-haspopup': 'menu'
    'aria-expanded': boolean
    'aria-controls': string
    id: string
  }) => ReactNode
  items: DropdownItem[]
  align?: 'start' | 'end'
  /** Optional header inside the menu, e.g. signed-in user details. */
  header?: ReactNode
  className?: string
}

/**
 * Action menu following the WAI-ARIA menu-button pattern: Enter/Space/ArrowDown opens,
 * arrow keys/Home/End move, Escape closes and returns focus, Tab closes.
 */
export function DropdownMenu({ trigger, items, align = 'end', header, className }: DropdownMenuProps) {
  const [open, setOpen] = useState(false)
  const menuId = useId()
  const triggerId = useId()
  const rootRef = useRef<HTMLDivElement>(null)
  const triggerRef = useRef<HTMLButtonElement | null>(null)
  const itemRefs = useRef<Array<HTMLElement | null>>([])
  const focusOnOpen = useRef<'first' | 'last'>('first')

  const enabledIndexes = items
    .map((item, index) => ((item.type ?? 'item') === 'item' && !('disabled' in item && item.disabled) ? index : -1))
    .filter((index) => index >= 0)

  const focusItem = (index: number | undefined) => {
    if (index !== undefined) itemRefs.current[index]?.focus()
  }

  const close = (returnFocus = true) => {
    setOpen(false)
    if (returnFocus) triggerRef.current?.focus()
  }

  useEffect(() => {
    if (!open) return
    const enabled = Array.from(
      rootRef.current?.querySelectorAll<HTMLElement>('[role="menuitem"]:not([aria-disabled="true"])') ?? [],
    )
    ;(focusOnOpen.current === 'first' ? enabled[0] : enabled[enabled.length - 1])?.focus()
    const onPointerDown = (event: PointerEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false)
    }
    document.addEventListener('pointerdown', onPointerDown)
    return () => document.removeEventListener('pointerdown', onPointerDown)
  }, [open])

  const onTriggerKeyDown = (event: KeyboardEvent<HTMLButtonElement>) => {
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      focusOnOpen.current = event.key === 'ArrowDown' ? 'first' : 'last'
      setOpen(true)
    }
  }

  const onMenuKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    const current = itemRefs.current.findIndex((el) => el === document.activeElement)
    const position = enabledIndexes.indexOf(current)
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault()
        focusItem(enabledIndexes[(position + 1) % enabledIndexes.length])
        break
      case 'ArrowUp':
        event.preventDefault()
        focusItem(enabledIndexes[(position - 1 + enabledIndexes.length) % enabledIndexes.length])
        break
      case 'Home':
        event.preventDefault()
        focusItem(enabledIndexes[0])
        break
      case 'End':
        event.preventDefault()
        focusItem(enabledIndexes[enabledIndexes.length - 1])
        break
      case 'Escape':
        event.preventDefault()
        close()
        break
      case 'Tab':
        close(false)
        break
    }
  }

  const itemClass = (tone: 'default' | 'danger' = 'default', disabled?: boolean) =>
    cn(
      'flex min-h-10 w-full items-center gap-2.5 rounded-lg px-3 text-left text-body-sm outline-none transition-colors pointer-coarse:min-h-11',
      '[&_svg]:size-4 [&_svg]:shrink-0',
      tone === 'danger' ? 'text-danger focus:bg-danger-soft hover:bg-danger-soft' : 'text-ink focus:bg-surface-muted hover:bg-surface-muted',
      disabled && 'pointer-events-none opacity-50',
    )

  return (
    <div ref={rootRef} className={cn('relative inline-flex', className)}>
      {trigger({
        ref: triggerRef,
        onClick: () => {
          focusOnOpen.current = 'first'
          setOpen((value) => !value)
        },
        onKeyDown: onTriggerKeyDown,
        'aria-haspopup': 'menu',
        'aria-expanded': open,
        'aria-controls': menuId,
        id: triggerId,
      })}
      <AnimatePresence>
        {open && (
          <motion.div
            id={menuId}
            role="menu"
            aria-labelledby={triggerId}
            onKeyDown={onMenuKeyDown}
            initial={{ opacity: 0, y: -4, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -4, scale: 0.98, transition: { duration: 0.1 } }}
            transition={{ duration: 0.14, ease: [0.22, 1, 0.36, 1] }}
            className={cn(
              'absolute top-full z-40 mt-2 w-60 origin-top rounded-card border border-border bg-surface p-1.5 shadow-overlay',
              align === 'end' ? 'right-0' : 'left-0',
            )}
          >
            {header && <div className="border-b border-border px-3 pb-2.5 pt-1.5 mb-1.5">{header}</div>}
            {items.map((item, index) => {
              if (item.type === 'separator') return <div key={index} role="separator" className="my-1.5 h-px bg-border" />
              if (item.type === 'label')
                return (
                  <div key={index} role="presentation" className="eyebrow px-3 pb-1 pt-2 text-ink-muted">
                    {item.label}
                  </div>
                )
              const common = {
                role: 'menuitem' as const,
                tabIndex: -1,
                'aria-disabled': item.disabled || undefined,
                className: itemClass(item.tone, item.disabled),
              }
              const content = (
                <>
                  {item.icon}
                  {item.label}
                </>
              )
              return item.to ? (
                <Link
                  key={index}
                  to={item.to}
                  ref={(el) => {
                    itemRefs.current[index] = el
                  }}
                  onClick={() => {
                    item.onSelect?.()
                    close(false)
                  }}
                  {...common}
                >
                  {content}
                </Link>
              ) : (
                <button
                  key={index}
                  type="button"
                  ref={(el) => {
                    itemRefs.current[index] = el
                  }}
                  onClick={() => {
                    if (item.disabled) return
                    item.onSelect?.()
                    close()
                  }}
                  {...common}
                >
                  {content}
                </button>
              )
            })}
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  )
}
