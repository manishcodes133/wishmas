import { Building2, ChevronsUpDown } from 'lucide-react'
import { AppShell } from './AppShell'
import { organizerNav } from './navigation'

/**
 * Organization switcher slot. Shows the empty state until the organizations module supplies the
 * user's organizations (no invented organization names).
 */
function OrganizationSwitcher() {
  return (
    <button
      type="button"
      disabled
      aria-label="Switch organization (available once organizations are set up)"
      className="flex w-full items-center gap-3 rounded-control border border-border bg-surface-muted/60 p-2.5 text-left disabled:cursor-not-allowed"
    >
      <span className="flex size-9 items-center justify-center rounded-lg bg-secondary-soft text-primary">
        <Building2 className="size-4.5" aria-hidden="true" />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block truncate text-label text-ink">No organization</span>
        <span className="block truncate text-caption text-ink-muted">Create or join one to start</span>
      </span>
      <ChevronsUpDown className="size-4 text-ink-subtle" aria-hidden="true" />
    </button>
  )
}

/** Layout for organization owners/admins who run events. */
export function OrganizerLayout() {
  return (
    <AppShell
      areaLabel="Organizer"
      homeTo="/organizer"
      sections={organizerNav}
      sidebarTop={<OrganizationSwitcher />}
      notificationsTo="/app/notifications"
    />
  )
}
