import {
  Activity,
  Bell,
  Building2,
  CalendarDays,
  CalendarPlus,
  ChartColumn,
  Flag,
  Gamepad2,
  Gift,
  Heart,
  House,
  LayoutDashboard,
  ListChecks,
  Mail,
  Megaphone,
  MessagesSquare,
  PartyPopper,
  ScrollText,
  Server,
  Settings,
  Shuffle,
  Sparkles,
  Users,
  type LucideIcon,
} from 'lucide-react'

export interface NavItem {
  label: string
  to: string
  icon: LucideIcon
  /** Match only the exact path (for index routes). */
  end?: boolean
  /** One-line description shown on the placeholder page until the module is built. */
  description?: string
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
      { label: 'Home', to: '/app', icon: House, end: true, description: 'Your events, deadlines and Secret Santa at a glance.' },
      { label: 'My events', to: '/app/events', icon: CalendarDays, description: 'Events you have joined or been invited to.' },
      { label: 'Wishlist', to: '/app/wishlist', icon: Heart, description: 'Tell your Secret Santa what would make you smile.' },
      { label: 'Messages', to: '/app/messages', icon: MessagesSquare, description: 'Anonymous chat with your giver and your giftee.' },
      { label: 'Gifts', to: '/app/gifts', icon: Gift, description: 'Track the gift you are giving and the one coming to you.' },
    ],
  },
  {
    title: 'Account',
    items: [
      { label: 'Notifications', to: '/app/notifications', icon: Bell, description: 'Reminders, announcements and updates.' },
      { label: 'Settings', to: '/app/settings', icon: Settings, description: 'Profile, email and notification preferences.' },
    ],
  },
]

/** Mobile bottom navigation: the five most-used participant destinations. */
export const participantBottomNav: NavItem[] = participantNav[0]!.items

/* ---------------- Organizer ---------------- */

export const organizerNav: NavSection[] = [
  {
    title: 'Organization',
    items: [
      { label: 'Dashboard', to: '/organizer', icon: LayoutDashboard, end: true },
      { label: 'Members', to: '/organizer/members', icon: Users, description: 'People in your organization and their roles.' },
      { label: 'Invitations', to: '/organizer/invitations', icon: Mail, description: 'Invite people by email or shareable link.' },
      { label: 'Announcements', to: '/organizer/announcements', icon: Megaphone, description: 'Share news with everyone in your organization.' },
      { label: 'Settings', to: '/organizer/settings', icon: Settings, description: 'Organization name, branding and defaults.' },
    ],
  },
  {
    title: 'Events',
    items: [
      { label: 'All events', to: '/organizer/events', icon: CalendarDays, end: true, description: 'Every gift exchange your organization runs.' },
      { label: 'Create event', to: '/organizer/events/new', icon: CalendarPlus, description: 'Set dates, budget and rules for a new exchange.' },
    ],
  },
]

/** Sub-navigation inside a single event (`/organizer/events/:eventId/...`). Paths are relative. */
export const eventManagementNav: NavItem[] = [
  { label: 'Overview', to: '', icon: LayoutDashboard, end: true, description: 'Status, timeline and key dates for this event.' },
  { label: 'Participants', to: 'participants', icon: Users, description: 'Who has joined, pending invitations and exclusions.' },
  { label: 'Wishlists', to: 'wishlists', icon: ListChecks, description: 'Which participants have completed their wishlist.' },
  { label: 'Matching', to: 'matching', icon: Shuffle, description: 'Run the Secret Santa draw. Assignments stay private.' },
  { label: 'Announcements', to: 'announcements', icon: Megaphone, description: 'Messages to everyone in this event.' },
  { label: 'Christmas Wall', to: 'wall', icon: Sparkles, description: 'The shared festive feed for this event.' },
  { label: 'Games', to: 'games', icon: Gamepad2, description: 'Optional festive activities.' },
  { label: 'Reveal', to: 'reveal', icon: PartyPopper, description: 'Schedule or start the big reveal.' },
  { label: 'Settings', to: 'settings', icon: Settings, description: 'Dates, budget and rules.' },
]

/* ---------------- Platform admin ---------------- */

export const adminNav: NavSection[] = [
  {
    title: 'Platform',
    items: [
      { label: 'Overview', to: '/admin', icon: LayoutDashboard, end: true },
      { label: 'Analytics', to: '/admin/analytics', icon: ChartColumn },
      { label: 'Organizations', to: '/admin/organizations', icon: Building2, description: 'All organizations on the platform.' },
      { label: 'Users', to: '/admin/users', icon: Users, description: 'Accounts, verification and access.' },
    ],
  },
  {
    title: 'Trust & safety',
    items: [
      { label: 'Moderation', to: '/admin/moderation', icon: Flag, description: 'Reported content awaiting review.' },
      { label: 'Audit log', to: '/admin/audit', icon: ScrollText, description: 'Record of privileged actions.' },
      { label: 'System', to: '/admin/system', icon: Server },
    ],
  },
]

export const areaLinks = [
  { label: 'Participant', to: '/app', icon: Activity },
  { label: 'Organizer', to: '/organizer', icon: Building2 },
  { label: 'Platform admin', to: '/admin', icon: ScrollText },
] as const
