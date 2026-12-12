import { Bell, LogIn, LogOut, Menu, Settings, UserRound } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { NavLink, useLocation } from 'react-router'
import { Logo } from '@/components/brand/Logo'
import { AnimatedOutlet } from '@/components/layout/AnimatedOutlet'
import { Drawer } from '@/components/overlay/Drawer'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Tooltip } from '@/components/overlay/Tooltip'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { buttonStyles } from '@/components/ui/buttonStyles'
import { cn } from '@/lib/cn'
import { areaLinks, type NavItem, type NavSection } from './navigation'

export interface ShellUser {
  name: string
  email: string
  avatarUrl?: string | null
}

export interface AppShellProps {
  /** e.g. "Participant", "Organizer", "Platform admin". */
  areaLabel: string
  homeTo: string
  sections: NavSection[]
  /** Mobile-only bottom tab bar (participant area). */
  bottomNav?: NavItem[]
  /** Rendered above the nav in the sidebar, e.g. an organization switcher. */
  sidebarTop?: ReactNode
  notificationsTo?: string
  /** Unread count from the notifications module; omit until it exists. */
  unreadCount?: number
  /** Signed-in user, supplied by the auth module. Undefined renders the signed-out menu. */
  user?: ShellUser
}

function SidebarNav({ sections, onNavigate }: { sections: NavSection[]; onNavigate?: () => void }) {
  return (
    <nav aria-label="Main" className="flex flex-col gap-6 px-3 py-4">
      {sections.map((section, index) => (
        <div key={section.title ?? index} className="flex flex-col gap-1">
          {section.title && <p className="eyebrow px-3 pb-1 text-ink-subtle">{section.title}</p>}
          {section.items.map(({ label, to, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  'group flex min-h-10 items-center gap-3 rounded-control px-3 text-label transition-colors pointer-coarse:min-h-11',
                  'focus-visible:outline-2 focus-visible:outline-focus',
                  isActive ? 'bg-primary text-primary-ink shadow-card' : 'text-neutral-700 hover:bg-surface-muted hover:text-ink',
                )
              }
            >
              <Icon className="size-4.5 shrink-0" aria-hidden="true" />
              {label}
            </NavLink>
          ))}
        </div>
      ))}
    </nav>
  )
}

const bottomNavColumns: Record<number, string> = { 3: 'grid-cols-3', 4: 'grid-cols-4', 5: 'grid-cols-5' }

function BottomNav({ items }: { items: NavItem[] }) {
  return (
    <nav
      aria-label="Quick navigation"
      className="fixed inset-x-0 bottom-0 z-30 border-t border-border bg-surface/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
    >
      <ul className={cn('grid', bottomNavColumns[items.length] ?? 'grid-cols-5')}>
        {items.map(({ label, to, icon: Icon, end }) => (
          <li key={to}>
            <NavLink
              to={to}
              end={end}
              className={({ isActive }) =>
                cn(
                  'flex min-h-14 flex-col items-center justify-center gap-0.5 text-caption transition-colors focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-focus',
                  isActive ? 'text-primary' : 'text-ink-muted hover:text-ink',
                )
              }
            >
              {({ isActive }) => (
                <>
                  <Icon className={cn('size-5', isActive && 'fill-green-100')} aria-hidden="true" />
                  {label}
                </>
              )}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  )
}

function ProfileMenu({ user, settingsTo }: { user?: ShellUser; settingsTo: string }) {
  const items: DropdownItem[] = user
    ? [
        { label: 'Profile', to: settingsTo, icon: <UserRound aria-hidden="true" /> },
        { label: 'Settings', to: settingsTo, icon: <Settings aria-hidden="true" /> },
        { type: 'separator' },
        { type: 'label', label: 'Switch area' },
        ...areaLinks.map(({ label, to, icon: Icon }) => ({ label, to, icon: <Icon aria-hidden="true" /> })),
        { type: 'separator' },
        // Wired to the auth module's logout in the authentication phase.
        { label: 'Sign out', icon: <LogOut aria-hidden="true" />, tone: 'danger', disabled: true },
      ]
    : [
        { label: 'Sign in', to: '/login', icon: <LogIn aria-hidden="true" /> },
        { type: 'separator' },
        { type: 'label', label: 'Switch area' },
        ...areaLinks.map(({ label, to, icon: Icon }) => ({ label, to, icon: <Icon aria-hidden="true" /> })),
      ]

  return (
    <DropdownMenu
      items={items}
      header={
        user ? (
          <div className="min-w-0">
            <p className="truncate text-label text-ink">{user.name}</p>
            <p className="truncate text-helper text-ink-muted">{user.email}</p>
          </div>
        ) : (
          <p className="text-helper text-ink-muted">You are not signed in.</p>
        )
      }
      trigger={(props) => (
        <button
          type="button"
          aria-label={user ? `Account menu for ${user.name}` : 'Account menu'}
          className="flex items-center gap-2 rounded-full p-0.5 transition-shadow hover:ring-4 hover:ring-primary-soft focus-visible:outline-2 focus-visible:outline-focus"
          {...props}
        >
          <Avatar name={user?.name} src={user?.avatarUrl} size="sm" />
        </button>
      )}
    />
  )
}

/**
 * Shared authenticated shell: sidebar on desktop (lg+), drawer + optional bottom tab bar on
 * mobile, sticky header with notifications and profile menu. Participant, Organizer and Admin
 * layouts are thin configurations of this component.
 */
export function AppShell({ areaLabel, homeTo, sections, bottomNav, sidebarTop, notificationsTo, unreadCount, user }: AppShellProps) {
  const { pathname } = useLocation()
  // The drawer is open only for the path it was opened on, so any navigation closes it.
  const [drawerOpenedAt, setDrawerOpenedAt] = useState<string | null>(null)
  const drawerOpen = drawerOpenedAt === pathname
  const setDrawerOpen = (open: boolean) => setDrawerOpenedAt(open ? pathname : null)
  const settingsTo = `${homeTo}/settings`

  const sidebarContent = (
    <>
      {sidebarTop && <div className="px-3 pt-4">{sidebarTop}</div>}
      <SidebarNav sections={sections} onNavigate={() => setDrawerOpen(false)} />
    </>
  )

  return (
    <div className="min-h-dvh">
      <a
        href="#main"
        className="sr-only z-50 rounded-control bg-surface px-4 py-2 shadow-raised focus:not-sr-only focus:fixed focus:left-4 focus:top-4"
      >
        Skip to content
      </a>

      {/* Desktop sidebar */}
      <aside className="fixed inset-y-0 left-0 z-20 hidden w-64 flex-col border-r border-border bg-surface lg:flex">
        <div className="flex h-16 shrink-0 items-center gap-2 border-b border-border px-5">
          <Logo to={homeTo} />
          <Badge tone="gold" size="sm" className="ml-auto">
            {areaLabel}
          </Badge>
        </div>
        <div className="min-h-0 flex-1 overflow-y-auto">{sidebarContent}</div>
      </aside>

      {/* Mobile drawer */}
      <Drawer open={drawerOpen} onClose={() => setDrawerOpen(false)} title={`${areaLabel} navigation`}>
        {sidebarContent}
      </Drawer>

      <div className="lg:pl-64">
        <header className="sticky top-0 z-30 border-b border-border bg-surface/90 backdrop-blur">
          <div className="flex h-16 items-center gap-3 px-4 sm:px-6 lg:px-8">
            <button
              type="button"
              onClick={() => setDrawerOpen(true)}
              aria-label="Open navigation"
              aria-expanded={drawerOpen}
              className={cn(buttonStyles({ variant: 'ghost', size: 'icon' }), 'lg:hidden', bottomNav && 'hidden sm:inline-flex')}
            >
              <Menu className="size-5" aria-hidden="true" />
            </button>
            <div className="lg:hidden">
              <Logo to={homeTo} />
            </div>
            <Badge tone="gold" size="sm" className="lg:hidden max-[380px]:hidden">
              {areaLabel}
            </Badge>

            <div className="ml-auto flex items-center gap-1.5">
              {notificationsTo && (
                <Tooltip content="Notifications">
                  <NavLink
                    to={notificationsTo}
                    aria-label={unreadCount ? `Notifications, ${unreadCount} unread` : 'Notifications'}
                    className={cn(buttonStyles({ variant: 'ghost', size: 'icon' }), 'relative')}
                  >
                    <Bell className="size-5" aria-hidden="true" />
                    {!!unreadCount && (
                      <span
                        aria-hidden="true"
                        className="absolute right-2 top-2 flex min-w-4.5 items-center justify-center rounded-full bg-accent px-1 text-caption leading-4.5 text-white ring-2 ring-surface"
                      >
                        {unreadCount > 9 ? '9+' : unreadCount}
                      </span>
                    )}
                  </NavLink>
                </Tooltip>
              )}
              <ProfileMenu user={user} settingsTo={settingsTo} />
            </div>
          </div>
        </header>

        <main id="main" tabIndex={-1} className={cn('container-page py-6 outline-none sm:py-8', bottomNav && 'pb-28 lg:pb-8')}>
          <AnimatedOutlet />
        </main>
      </div>

      {bottomNav && <BottomNav items={bottomNav} />}
    </div>
  )
}
