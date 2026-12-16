import { LogOut, Menu, Settings, UserRound } from 'lucide-react'
import { ThemeToggle } from '@/components/theme/ThemeToggle'
import { NotificationBell } from '@/features/notifications/NotificationBell'
import { OrganizationSwitcher } from '@/features/organizations/OrganizationSwitcher'
import { useState, type ReactNode } from 'react'
import { NavLink, useLocation, useNavigate } from 'react-router'
import { Logo } from '@/components/brand/Logo'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { AnimatedOutlet } from '@/components/layout/AnimatedOutlet'
import { Drawer } from '@/components/overlay/Drawer'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { Avatar } from '@/components/ui/Avatar'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { buttonStyles } from '@/components/ui/buttonStyles'
import * as authApi from '@/features/auth/api'
import { useAuth } from '@/features/auth/authContext'
import { describeAuthError } from '@/features/auth/errors'
import { isPlatformStaff } from '@/features/auth/types'
import { useAvatarUrl } from '@/features/profile/useAvatarUrl'
import { cn } from '@/lib/cn'
import { areaLinks, type NavItem, type NavSection } from './navigation'

export interface AppShellProps {
  /** e.g. "Participant", "Organizer", "Platform admin". */
  areaLabel: string
  homeTo: string
  sections: NavSection[]
  /** Mobile-only bottom tab bar (participant area). */
  bottomNav?: NavItem[]
  /** Rendered above the nav in the sidebar, e.g. an organization switcher. */
  sidebarTop?: ReactNode
  /** Notification center path; when set, the header shows the notification bell. */
  notificationsTo?: string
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

/** Where every area's "My profile" and "Settings" live: the profile belongs to the account, not an area. */
const PROFILE_PATH = '/app/profile'
const SETTINGS_PATH = '/app/settings'

function ProfileMenu() {
  const { user, signOut } = useAuth()
  const navigate = useNavigate()
  const avatarUrl = useAvatarUrl(user)
  if (!user) return null

  const areas = areaLinks.filter((area) => area.to !== '/admin' || isPlatformStaff(user.role))
  const items: DropdownItem[] = [
    { label: 'My profile', to: PROFILE_PATH, icon: <UserRound aria-hidden="true" /> },
    { label: 'Settings', to: SETTINGS_PATH, icon: <Settings aria-hidden="true" /> },
    ...(areas.length > 1
      ? ([
          { type: 'separator' },
          { type: 'label', label: 'Switch area' },
          ...areas.map(({ label, to, icon: Icon }) => ({ label, to, icon: <Icon aria-hidden="true" /> })),
        ] satisfies DropdownItem[])
      : []),
    { type: 'separator' },
    {
      label: 'Sign out',
      icon: <LogOut aria-hidden="true" />,
      tone: 'danger',
      // Leave the protected area first so the guard doesn't bounce a deliberate sign-out to /login.
      onSelect: () => {
        navigate('/')
        void signOut()
      },
    },
  ]

  return (
    <DropdownMenu
      items={items}
      header={
        <div className="min-w-0">
          <p className="truncate text-label text-ink">{user.effectiveName}</p>
          <p className="truncate text-helper text-ink-muted">{user.email}</p>
        </div>
      }
      trigger={(props) => (
        <button
          type="button"
          aria-label={`Account menu for ${user.effectiveName}`}
          className="flex items-center gap-2 rounded-full p-0.5 transition-shadow hover:ring-4 hover:ring-primary-soft focus-visible:outline-2 focus-visible:outline-focus"
          {...props}
        >
          <Avatar name={user.effectiveName} src={avatarUrl} size="sm" />
        </button>
      )}
    />
  )
}

/** Shown to signed-in users who have not confirmed their email: participation is locked until they do. */
function VerifyEmailBanner() {
  const { user } = useAuth()
  const toast = useToast()
  const [sending, setSending] = useState(false)
  if (!user || user.emailVerified) return null

  const resend = async () => {
    setSending(true)
    try {
      await authApi.resendVerification(user.email)
      toast.success('Verification email sent', `Check ${user.email} for the link.`)
    } catch (error) {
      toast.error('Couldn’t send the email', describeAuthError(error))
    } finally {
      setSending(false)
    }
  }

  return (
    <Alert
      tone="warning"
      title="Verify your email to join events"
      className="mb-6"
      action={
        <Button size="sm" variant="outline" onClick={resend} isLoading={sending}>
          Resend verification email
        </Button>
      }
    >
      We sent a link to {user.email}. You can look around, but joining events and other participation unlocks once it’s confirmed.
    </Alert>
  )
}

/**
 * Shared authenticated shell: sidebar on desktop (lg+), drawer + optional bottom tab bar on
 * mobile, sticky header with notifications and profile menu. Participant, Organizer and Admin
 * layouts are thin configurations of this component.
 */
export function AppShell({ areaLabel, homeTo, sections, bottomNav, sidebarTop, notificationsTo }: AppShellProps) {
  const { pathname } = useLocation()
  // The drawer is open only for the path it was opened on, so any navigation closes it.
  const [drawerOpenedAt, setDrawerOpenedAt] = useState<string | null>(null)
  const drawerOpen = drawerOpenedAt === pathname
  const setDrawerOpen = (open: boolean) => setDrawerOpenedAt(open ? pathname : null)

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
              className={cn(buttonStyles({ variant: 'ghost', size: 'icon' }), 'lg:hidden')}
            >
              <Menu className="size-5" aria-hidden="true" />
            </button>
            <div className="lg:hidden">
              <Logo to={homeTo} />
            </div>
            <Badge tone="gold" size="sm" className="lg:hidden max-[380px]:hidden">
              {areaLabel}
            </Badge>

            <div className="ml-auto flex items-center gap-2">
              <OrganizationSwitcher />
              <ThemeToggle />
              {notificationsTo && <NotificationBell centerTo={notificationsTo} />}
              <ProfileMenu />
            </div>
          </div>
        </header>

        <main id="main" tabIndex={-1} className={cn('container-page py-6 outline-none sm:py-8', bottomNav && 'pb-28 lg:pb-8')}>
          <VerifyEmailBanner />
          <AnimatedOutlet />
        </main>
      </div>

      {bottomNav && <BottomNav items={bottomNav} />}
    </div>
  )
}
