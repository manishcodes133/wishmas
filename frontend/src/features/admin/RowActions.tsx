import { MoreHorizontal } from 'lucide-react'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'

/** The "⋯" action menu at the end of an admin table row. */
export function RowActions({ label, items }: { label: string; items: DropdownItem[] }) {
  return (
    <DropdownMenu
      items={items}
      trigger={(props) => (
        <button
          type="button"
          aria-label={label}
          className="inline-flex size-9 items-center justify-center rounded-full text-ink-muted hover:bg-surface-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-focus pointer-coarse:size-11"
          {...props}
        >
          <MoreHorizontal aria-hidden="true" className="size-5" />
        </button>
      )}
    />
  )
}
