import type { Activity } from './types'

export const activityInfo: Record<Activity, { title: string; description: string; emoji: string; path: string }> = {
  TRIVIA: { title: 'Christmas Trivia', description: 'Multiple-choice questions about traditions, films and songs.', emoji: '🎄', path: 'games/trivia' },
  EMOJI: { title: 'Emoji guessing', description: 'Work out the festive song, film or tradition from emoji.', emoji: '🤔', path: 'games/emoji' },
  DAILY_CHALLENGE: { title: 'Daily challenge', description: 'A small festive task every day.', emoji: '📅', path: 'games/daily' },
  SPIN_WHEEL: { title: 'Spin wheel', description: 'One spin a day for a fun festive task. No prizes, just cheer.', emoji: '🎡', path: 'games/spin' },
  GREETING_CARDS: { title: 'Greeting cards', description: 'Send Christmas cards to other participants.', emoji: '💌', path: 'cards' },
}
