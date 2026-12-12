import { motion } from 'framer-motion'
import { createContext, useContext, useId, useRef, useState, type KeyboardEvent, type ReactNode } from 'react'
import { cn } from '@/lib/cn'

interface TabsContextValue {
  value: string
  setValue: (value: string) => void
  baseId: string
  variant: TabsVariant
}

export type TabsVariant = 'underline' | 'pills'

const TabsContext = createContext<TabsContextValue | null>(null)

function useTabs(): TabsContextValue {
  const context = useContext(TabsContext)
  if (!context) throw new Error('Tabs components must be used inside <Tabs>')
  return context
}

const toDomId = (value: string) => value.replace(/[^a-zA-Z0-9_-]/g, '-')

export interface TabsProps {
  /** Controlled value. */
  value?: string
  defaultValue?: string
  onValueChange?: (value: string) => void
  variant?: TabsVariant
  children: ReactNode
  className?: string
}

/**
 * In-page tabs (WAI-ARIA tabs pattern, automatic activation). For navigation between routes use
 * a <nav> of links instead (see EventManagementNav).
 */
export function Tabs({ value, defaultValue = '', onValueChange, variant = 'underline', children, className }: TabsProps) {
  const [internal, setInternal] = useState(defaultValue)
  const baseId = useId()
  const current = value ?? internal
  const setValue = (next: string) => {
    if (value === undefined) setInternal(next)
    onValueChange?.(next)
  }
  return (
    <TabsContext.Provider value={{ value: current, setValue, baseId, variant }}>
      <div className={className}>{children}</div>
    </TabsContext.Provider>
  )
}

export function TabList({ label, children, className }: { label: string; children: ReactNode; className?: string }) {
  const { variant } = useTabs()
  const ref = useRef<HTMLDivElement>(null)

  const onKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    const tabs = Array.from(ref.current?.querySelectorAll<HTMLButtonElement>('[role="tab"]:not(:disabled)') ?? [])
    const index = tabs.findIndex((tab) => tab === document.activeElement)
    if (index < 0) return
    let next: HTMLButtonElement | undefined
    if (event.key === 'ArrowRight') next = tabs[(index + 1) % tabs.length]
    else if (event.key === 'ArrowLeft') next = tabs[(index - 1 + tabs.length) % tabs.length]
    else if (event.key === 'Home') next = tabs[0]
    else if (event.key === 'End') next = tabs[tabs.length - 1]
    if (next) {
      event.preventDefault()
      next.focus()
      next.click()
    }
  }

  return (
    <div
      ref={ref}
      role="tablist"
      aria-label={label}
      onKeyDown={onKeyDown}
      className={cn(
        'flex max-w-full gap-1 overflow-x-auto [scrollbar-width:none]',
        variant === 'underline' ? 'border-b border-border' : 'inline-flex rounded-control bg-surface-muted p-1',
        className,
      )}
    >
      {children}
    </div>
  )
}

export function Tab({ value, children, disabled, icon }: { value: string; children: ReactNode; disabled?: boolean; icon?: ReactNode }) {
  const { value: current, setValue, baseId, variant } = useTabs()
  const selected = current === value
  const id = toDomId(value)

  return (
    <button
      type="button"
      role="tab"
      id={`${baseId}-tab-${id}`}
      aria-selected={selected}
      aria-controls={`${baseId}-panel-${id}`}
      tabIndex={selected ? 0 : -1}
      disabled={disabled}
      onClick={() => setValue(value)}
      className={cn(
        'relative flex min-h-11 shrink-0 items-center gap-2 whitespace-nowrap px-3.5 text-label transition-colors',
        'focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-focus disabled:opacity-50',
        '[&_svg]:size-4',
        variant === 'underline' && (selected ? 'text-primary' : 'text-ink-muted hover:text-ink'),
        variant === 'pills' && cn('min-h-9 rounded-lg pointer-coarse:min-h-11', selected ? 'text-primary' : 'text-ink-muted hover:text-ink'),
      )}
    >
      {selected && (
        <motion.span
          layoutId={`${baseId}-indicator`}
          transition={{ type: 'spring', stiffness: 500, damping: 40 }}
          className={cn(
            'absolute',
            variant === 'underline' ? 'inset-x-2 -bottom-px h-0.5 rounded-full bg-primary' : 'inset-0 rounded-lg bg-surface shadow-card',
          )}
          aria-hidden="true"
        />
      )}
      <span className="relative flex items-center gap-2">
        {icon}
        {children}
      </span>
    </button>
  )
}

export function TabPanel({ value, children, className }: { value: string; children: ReactNode; className?: string }) {
  const { value: current, baseId } = useTabs()
  const id = toDomId(value)
  if (current !== value) return null
  return (
    <div
      role="tabpanel"
      id={`${baseId}-panel-${id}`}
      aria-labelledby={`${baseId}-tab-${id}`}
      tabIndex={0}
      className={cn('pt-5 focus-visible:outline-2 focus-visible:outline-focus', className)}
    >
      {children}
    </div>
  )
}
