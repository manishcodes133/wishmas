export type RevealPhase = 'NOT_READY' | 'GUESSING' | 'WAITING' | 'REVEALED'
export type PostRevealChat = 'READ_ONLY' | 'ANONYMOUS' | 'IDENTIFIED'

export interface RevealSettings {
  guessingEnabled: boolean
  maxGuesses: number
  guessDeadline?: string
  autoReveal: boolean
  revealAt?: string
  revealMessage?: string
  postRevealChat: PostRevealChat
  giftUpdatesAfterReveal: boolean
  archiveAfterDays?: number
  updatedAt?: string
}

/** Local date-times (`2026-12-24T18:30`) are read in the event's time zone. */
export interface UpdateRevealSettings {
  guessingEnabled: boolean
  maxGuesses: number
  guessDeadline: string | null
  autoReveal: boolean
  revealAt: string | null
  revealMessage: string | null
  postRevealChat: PostRevealChat
  giftUpdatesAfterReveal: boolean
  archiveAfterDays: number | null
}

export interface GuessCandidate {
  userId: string
  name: string
  hasAvatar: boolean
}

export interface SantaGuess {
  guessedUserId: string
  name: string
  hasAvatar: boolean
  attemptNo: number
  createdAt: string
  /** Only present after the reveal. */
  correct?: boolean
}

export interface Guessing {
  enabled: boolean
  open: boolean
  closedReason?: string
  closesAt?: string
  maxGuesses: number
  used: number
  myGuesses: SantaGuess[]
  candidates: GuessCandidate[]
}

export interface RevealedGiver {
  userId: string
  name: string
  username?: string
  bio?: string
  hasAvatar: boolean
}

export interface Revealed {
  revealedAt: string
  trigger: 'SCHEDULED' | 'MANUAL'
  message?: string
  giver?: RevealedGiver
  guessedRight?: boolean
}

export interface PostReveal {
  chat: PostRevealChat
  giftUpdates: boolean
  archived: boolean
  archivedAt?: string
  archivesAt?: string
}

export interface RevealSummary {
  participants: number
  giftsDelivered: number
  giftsExchanged: number
  guessers: number
  correctGuessers?: number
}

export interface RevealOrganizerView {
  settings: RevealSettings
  canReveal: boolean
  revealBlockedReason?: string
  canEdit: boolean
  stats?: RevealSummary
}

export interface RevealView {
  eventId: string
  eventName: string
  status: string
  timeZone: string
  phase: RevealPhase
  revealAt?: string
  autoReveal: boolean
  participant: boolean
  hasSanta: boolean
  guessing: Guessing
  revealed?: Revealed
  postReveal?: PostReveal
  summary?: RevealSummary
  organizer?: RevealOrganizerView
}
