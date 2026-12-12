import {
  Bell,
  CalendarPlus,
  EyeOff,
  Gamepad2,
  Heart,
  ListChecks,
  Lock,
  Mail,
  Megaphone,
  MessagesSquare,
  PartyPopper,
  ShieldCheck,
  Shuffle,
  Sparkles,
  Users,
  type LucideIcon,
} from 'lucide-react'

/**
 * Landing-page copy. Describes product capabilities only: no testimonials, customer names or
 * usage statistics (none exist yet, and inventing them is not allowed).
 */

export interface Step {
  title: string
  description: string
  icon: LucideIcon
}

export const steps: Step[] = [
  {
    title: 'Create your event',
    description: 'Pick the dates, set a budget and add simple rules, like who should not draw whom.',
    icon: CalendarPlus,
  },
  {
    title: 'Invite your people',
    description: 'Send invitations by email or share a link. Everyone joins in a couple of taps.',
    icon: Mail,
  },
  {
    title: 'Share wishlists',
    description: 'Participants add ideas, links and sizes so every gift feels personal.',
    icon: Heart,
  },
  {
    title: 'Draw, chat and reveal',
    description: 'Wishmas draws names fairly, keeps givers anonymous, and saves the surprise for reveal day.',
    icon: PartyPopper,
  },
]

export interface Feature {
  title: string
  description: string
  icon: LucideIcon
}

export const features: Feature[] = [
  { title: 'Fair Secret Santa draw', description: 'Random matching that respects exclusions and never pairs anyone with themselves.', icon: Shuffle },
  { title: 'Wishlists', description: 'Ideas, links and preferences your Secret Santa can see — and only them.', icon: ListChecks },
  { title: 'Anonymous chat', description: 'Ask about sizes or favourite colours without giving yourself away.', icon: MessagesSquare },
  { title: 'Reminders', description: 'Gentle nudges before wishlist deadlines, the draw and exchange day.', icon: Bell },
  { title: 'Announcements', description: 'Organizers can share updates with every participant at once.', icon: Megaphone },
  { title: 'Christmas Wall', description: 'A shared festive feed for photos, greetings and reactions.', icon: Sparkles },
  { title: 'Festive games', description: 'Light-hearted activities to bring the group together.', icon: Gamepad2 },
  { title: 'Reveal day', description: 'Unveil every Secret Santa together when the moment is right.', icon: PartyPopper },
]

export interface Benefit {
  audience: string
  title: string
  points: string[]
  icon: LucideIcon
}

export const benefits: Benefit[] = [
  {
    audience: 'For organizers',
    title: 'Run the exchange, not a spreadsheet',
    points: [
      'One timeline for invitations, wishlists, draw and reveal',
      'See who has joined and who still needs a nudge',
      'Organizations, roles and multiple events in one place',
    ],
    icon: Users,
  },
  {
    audience: 'For participants',
    title: 'Better gifts, zero awkwardness',
    points: [
      'Know exactly what your giftee would love',
      'Chat anonymously to get the details right',
      'Everything for the season in one friendly app',
    ],
    icon: Heart,
  },
  {
    audience: 'Privacy by design',
    title: 'The secret stays a secret',
    points: [
      'Assignments are visible only to the giver',
      'Real identities are never shown in anonymous chat',
      'Privileged actions are recorded in an audit trail',
    ],
    icon: ShieldCheck,
  },
]

export const reassurances: Array<{ label: string; icon: LucideIcon }> = [
  { label: 'Private assignments', icon: Lock },
  { label: 'Anonymous chat', icon: EyeOff },
  { label: 'Teams & private groups', icon: Users },
]
