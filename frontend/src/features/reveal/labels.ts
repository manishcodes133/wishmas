import type { PostRevealChat } from './types'

export const postRevealChatOptions: { value: PostRevealChat; label: string; description: string }[] = [
  { value: 'READ_ONLY', label: 'Read-only', description: 'Conversations stay visible but no new messages can be sent.' },
  { value: 'ANONYMOUS', label: 'Keep chatting anonymously', description: 'Santas keep their festive persona.' },
  { value: 'IDENTIFIED', label: 'Keep chatting with real names', description: 'Recipients now see their Santa’s name in the chat.' },
]

/** An instant as a local `yyyy-MM-ddTHH:mm` value in the given zone, for a datetime-local input. */
export function instantToLocal(iso: string | null | undefined, timeZone: string): string {
  if (!iso) return ''
  try {
    const parts = Object.fromEntries(
      new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
        .formatToParts(new Date(iso))
        .map((p) => [p.type, p.value]),
    )
    return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}`
  } catch {
    return iso.slice(0, 16)
  }
}

export interface CountdownParts {
  days: number
  hours: number
  minutes: number
  seconds: number
  done: boolean
}

export function countdownParts(targetMs: number, nowMs: number): CountdownParts {
  const diff = Math.max(0, targetMs - nowMs)
  const total = Math.floor(diff / 1000)
  return {
    days: Math.floor(total / 86_400),
    hours: Math.floor((total % 86_400) / 3600),
    minutes: Math.floor((total % 3600) / 60),
    seconds: total % 60,
    done: diff === 0,
  }
}

/** Whether the reveal animation for this event has already been played on this device. */
export function revealSeen(eventId: string): boolean {
  try {
    return localStorage.getItem(`wishmas:reveal-seen:${eventId}`) === '1'
  } catch {
    return false
  }
}

export function markRevealSeen(eventId: string): void {
  try {
    localStorage.setItem(`wishmas:reveal-seen:${eventId}`, '1')
  } catch {
    /* storage unavailable: the animation simply plays again next time */
  }
}
