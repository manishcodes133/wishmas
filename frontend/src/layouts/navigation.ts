import {
  Activity,
  Bell,
  Building2,
  CalendarDays,
  ChartColumn,
  Flag,
  Gift,
  Heart,
  House,
  LayoutDashboard,
  MessagesSquare,
  ScrollText,
  Server,
  Settings,
  UserRound,
  Users,
  type LucideIcon,
} from 'lucide-react'

export interface NavItem {
  label: string
  to: string
  icon: LucideIcon
  /** Match only the exact path (for index routes). */
  end?: boolean
  /** Platform admin area: hidden from platform moderators (the backend enforces it too). */
  adminOnly?: boolean
}

export interface NavSection {
  /** Omit for an untitled first section. */
  title?: string
  items: NavItem[]
}

/* ---------------- Participant ---------------- */

export const participantNav: NavSection[] = [
  {
    items: [
      { label: 'Home', to: '/app', icon: House, end: true },
      { label: 'Organizations', to: '/app/organizations', icon: Building2 },
      { label: 'My events', to: '/app/events', icon: CalendarDays },
      { label: 'Wishlist', to: '/app/wishlist', icon: Heart },
      { label: 'Messages', to: '/app/messages', icon: MessagesSquare },
      { label: 'Gifts', to: '/app/gifts', icon: Gift },
    ],
  },
  {
    title: 'Account',
    items: [
      { label: 'Notifications', to: '/app/notifications', icon: Bell },
      { label: 'Profile', to: '/app/profile', icon: UserRound },
      { label: 'Settings', to: '/app/settings', icon: Settings },
    ],
  },
]

/**
 * Mobile bottom navigation: the most-used participant destinations. Wishlist, Messages and Gifts open
 * that part of the person's event (or let them choose one); organizing happens inside organizations.
 */
export const participantBottomNav: NavItem[] = participantNav[0]!.items

/* ---------------- Platform admin ---------------- */

export const adminNav: NavSection[] = [
  {
    title: 'Platform',
    items: [
      { label: 'Overview', to: '/admin', icon: LayoutDashboard, end: true },
      { label: 'Analytics', to: '/admin/analytics', icon: ChartColumn },
      { label: 'Organizations', to: '/admin/organizations', icon: Building2, adminOnly: true },
      { label: 'Users', to: '/admin/users', icon: Users, adminOnly: true },
      { label: 'Events', to: '/admin/events', icon: CalendarDays, adminOnly: true },
    ],
  },
  {
    title: 'Trust & safety',
    items: [
      { label: 'Moderation', to: '/admin/moderation', icon: Flag },
      { label: 'Audit log', to: '/admin/audit', icon: ScrollText, adminOnly: true },
      { label: 'System', to: '/admin/system', icon: Server },
    ],
  },
]

export const areaLinks = [
  { label: 'My Wishmas', to: '/app', icon: Activity },
  { label: 'Platform admin', to: '/admin', icon: ScrollText },
] as const
