import {
  Bell,
  CalendarPlus,
  Gamepad2,
  Gift,
  Heart,
  ListChecks,
  Mail,
  Megaphone,
  MessagesSquare,
  PartyPopper,
  Shuffle,
  UserX,
  type LucideIcon,
} from 'lucide-react'

/**
 * Landing-page copy. Describes what the product does in plain terms. No testimonials, customer
 * names or usage statistics (none exist, and inventing them is not allowed).
 */

export interface Step {
  title: string
  description: string
  icon: LucideIcon
}

/** A real sequence, so it is numbered on the page. */
export const steps: Step[] = [
  { title: 'Create the event', description: 'Set the dates, a budget and any rules, like who shouldn’t draw whom.', icon: CalendarPlus },
  { title: 'Invite everyone', description: 'Send invitations by email or share one link with the group.', icon: Mail },
  { title: 'Collect wishlists', description: 'People add ideas, links and sizes before the draw.', icon: Heart },
  { title: 'Draw names', description: 'Wishmas makes the matches. Each person sees only their own.', icon: Shuffle },
]

export interface Feature {
  title: string
  description: string
  icon: LucideIcon
}

export interface Stage {
  name: string
  /** Ribbon colour that marks this stage of the season. */
  tone: 'primary' | 'gold' | 'accent'
  features: Feature[]
}

/** Features grouped by when people use them during the season. */
export const stages: Stage[] = [
  {
    name: 'Before the draw',
    tone: 'primary',
    features: [
      { title: 'Invitations', description: 'By email or link, with a clear deadline to join.', icon: Mail },
      { title: 'Wishlists', description: 'Ideas, links and sizes your Secret Santa can see.', icon: ListChecks },
      { title: 'Exclusions', description: 'Keep partners or housemates from drawing each other.', icon: UserX },
    ],
  },
  {
    name: 'Until the exchange',
    tone: 'gold',
    features: [
      { title: 'Anonymous chat', description: 'Ask your giftee a question without giving yourself away.', icon: MessagesSquare },
      { title: 'Reminders', description: 'Nudges before wishlist deadlines and exchange day.', icon: Bell },
      { title: 'Announcements', description: 'Organizers update everyone in one message.', icon: Megaphone },
    ],
  },
  {
    name: 'On the day',
    tone: 'accent',
    features: [
      { title: 'Gift tracking', description: 'Mark gifts as bought, delivered and received.', icon: Gift },
      { title: 'Christmas Wall and games', description: 'Share photos and greetings, and play together.', icon: Gamepad2 },
      { title: 'The reveal', description: 'Find out who your Secret Santa was, all at once.', icon: PartyPopper },
    ],
  },
]

export const audiences = [
  {
    title: 'If you’re organizing',
    points: [
      'See who has joined, who has a wishlist and who still needs a nudge.',
      'Run several events for different teams or families from one account.',
      'Change dates or rules before the draw without starting over.',
    ],
  },
  {
    title: 'If you’re taking part',
    points: [
      'Know what your giftee would actually like.',
      'Ask questions anonymously instead of guessing.',
      'Get reminded before anything is due.',
    ],
  },
]

export const privacyPoints = [
  { title: 'Matches stay private', text: 'Only the giver sees who they’re giving to. Organizers don’t see the matches either.' },
  { title: 'Chat stays anonymous', text: 'Your giftee sees “Secret Santa”, never your name or photo.' },
  { title: 'Admin actions are recorded', text: 'Changes like re-running a draw are logged, so nothing happens quietly.' },
]
