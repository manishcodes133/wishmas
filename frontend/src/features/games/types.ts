export type Activity = 'TRIVIA' | 'EMOJI' | 'DAILY_CHALLENGE' | 'SPIN_WHEEL' | 'GREETING_CARDS'
export type GameActivity = Exclude<Activity, 'GREETING_CARDS'>
export type LeaderboardActivity = 'TRIVIA' | 'EMOJI' | 'DAILY_CHALLENGE'

export interface ActivitySettings {
  activity: Activity
  label: string
  enabled: boolean
  leaderboardEnabled: boolean
  allowAnonymous: boolean
  maxAttempts: number
  questionCount: number
  questionSets: string[]
}

/** The caller's own progress; only the fields of that activity are present. */
export interface MyProgress {
  attemptsUsed?: number
  bestScore?: number
  inProgress?: boolean
  solved?: number
  total?: number
  points?: number
  doneToday?: boolean
  completions?: number
  streak?: number
  spunToday?: boolean
  unreadCards?: number
}

export interface ActivityView {
  settings: ActivitySettings
  progress?: MyProgress | null
}

export interface TriviaSetView {
  key: string
  label: string
  description: string
  questions: number
}

export interface ActivitiesOverview {
  canConfigure: boolean
  participant: boolean
  readOnlyReason?: string | null
  activities: ActivityView[]
  triviaSets: TriviaSetView[]
}

export interface UpdateSettingsInput {
  enabled: boolean
  leaderboardEnabled?: boolean
  allowAnonymous?: boolean
  maxAttempts?: number
  questionCount?: number
  questionSets?: string[]
}

export interface CustomQuestion {
  id: string
  question: string
  options: string[]
  correctIndex: number
  createdAt: string
}

export interface TriviaQuestion {
  position: number
  question: string
  options: string[]
}

export interface TriviaSession {
  id: string
  attemptNo: number
  maxAttempts: number
  total: number
  answered: number
  score: number
  correctCount: number
  finished: boolean
  current?: TriviaQuestion | null
}

export interface AnswerResult {
  correct: boolean
  correctIndex: number
  points: number
  session: TriviaSession
}

export interface Puzzle {
  key: string
  emoji: string
  hint: string
  attempts: number
  maxGuesses: number
  solved: boolean
  finished: boolean
  points: number
  answer?: string | null
}

export interface EmojiBoard {
  puzzles: Puzzle[]
  points: number
  solved: number
}

export interface DailyView {
  date: string
  challenge: { key: string; title: string; description: string }
  completedToday: boolean
  myResponse?: string | null
  completions: number
  streak: number
  recent: { date: string; title: string; completed: boolean }[]
  completedTodayCount?: number | null
}

export interface SpinOutcome {
  key: string
  label: string
  description: string
}

export interface SpinResult {
  index: number
  outcome: SpinOutcome
  spunAt: string
  completed: boolean
}

export interface SpinView {
  outcomes: SpinOutcome[]
  today?: SpinResult | null
  canSpin: boolean
}

export interface LeaderboardEntry {
  rank: number
  userId: string
  displayName: string
  hasAvatar: boolean
  score: number
  me: boolean
}

export interface Leaderboard {
  activity: LeaderboardActivity
  enabled: boolean
  scoreLabel: string
  entries: LeaderboardEntry[]
  mine?: LeaderboardEntry | null
}
