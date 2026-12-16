import type { SelectOption } from '@/components/forms/SelectField'
import type { BadgeTone } from '@/components/ui/Badge'
import type { EventStatus, EventType, RegistrationPhase } from './types'

export const typeLabels: Record<EventType, string> = {
  SECRET_SANTA: 'Secret Santa',
  GIFT_EXCHANGE: 'Gift exchange',
  CHRISTMAS_CELEBRATION: 'Christmas celebration',
  CUSTOM: 'Custom event',
}

export const typeDescriptions: Record<EventType, string> = {
  SECRET_SANTA: 'Everyone is secretly matched to buy a gift for one other person.',
  GIFT_EXCHANGE: 'An open swap where people bring and trade gifts.',
  CHRISTMAS_CELEBRATION: 'A get-together, party or dinner for the season.',
  CUSTOM: 'Something of your own — set the rules that suit you.',
}

export const statusLabels: Record<EventStatus, string> = {
  DRAFT: 'Draft',
  UPCOMING: 'Upcoming',
  REGISTRATION_OPEN: 'Registration open',
  REGISTRATION_CLOSED: 'Registration closed',
  MATCHING: 'Matching',
  ACTIVE: 'Active',
  REVEAL_PENDING: 'Reveal pending',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
}

export const statusTones: Record<EventStatus, BadgeTone> = {
  DRAFT: 'neutral',
  UPCOMING: 'info',
  REGISTRATION_OPEN: 'success',
  REGISTRATION_CLOSED: 'warning',
  MATCHING: 'gold',
  ACTIVE: 'primary',
  REVEAL_PENDING: 'gold',
  COMPLETED: 'success',
  CANCELLED: 'danger',
}

/** The normal path, in order; matches EventStatus.PATH on the server. */
export const lifecyclePath: EventStatus[] = [
  'DRAFT',
  'UPCOMING',
  'REGISTRATION_OPEN',
  'REGISTRATION_CLOSED',
  'MATCHING',
  'ACTIVE',
  'REVEAL_PENDING',
  'COMPLETED',
]

export const phaseLabels: Record<RegistrationPhase, string> = {
  NOT_SCHEDULED: 'Not scheduled',
  NOT_YET_OPEN: 'Not open yet',
  OPEN: 'Open',
  CLOSED: 'Closed',
}

export const attentionLabels: Record<string, string> = {
  REGISTRATION_OPENS_SOON: 'Registration opens within 3 days',
  REGISTRATION_CLOSES_SOON: 'Registration closes within 3 days',
  MATCHING_SOON: 'Matching is planned within a week',
  MATCHING_DATE_PASSED: 'The planned matching date has passed',
  GIFT_DEADLINE_SOON: 'The gift purchase deadline is within 3 days',
  GIFT_EXCHANGE_SOON: 'The gift exchange is within a week',
  REVEAL_SOON: 'The reveal is within 3 days',
}

export const typeOptions: SelectOption[] = (Object.keys(typeLabels) as EventType[]).map((value) => ({ value, label: typeLabels[value] }))

export const statusFilterOptions: SelectOption[] = [
  { value: 'ALL', label: 'All statuses' },
  ...(Object.keys(statusLabels) as EventStatus[]).map((value) => ({ value, label: statusLabels[value] })),
]

export const typeFilterOptions: SelectOption[] = [{ value: 'ALL', label: 'All types' }, ...typeOptions]

export const sortOptions: SelectOption[] = [
  { value: 'created:desc', label: 'Newest first' },
  { value: 'created:asc', label: 'Oldest first' },
  { value: 'giftExchange:asc', label: 'Gift exchange (soonest)' },
  { value: 'registrationOpens:asc', label: 'Registration opens (soonest)' },
  { value: 'name:asc', label: 'Name (A–Z)' },
]

/** Must match Currencies.SUPPORTED on the server. */
export const currencies = [
  'USD', 'EUR', 'GBP', 'INR', 'CAD', 'AUD', 'NZD', 'JPY', 'CNY', 'HKD', 'SGD', 'CHF', 'SEK', 'NOK', 'DKK',
  'PLN', 'CZK', 'HUF', 'RON', 'ZAR', 'BRL', 'MXN', 'ARS', 'CLP', 'COP', 'AED', 'SAR', 'ILS', 'TRY', 'KRW',
  'IDR', 'MYR', 'PHP', 'THB', 'VND', 'PKR', 'BDT', 'LKR', 'NPR', 'NGN', 'KES', 'EGP',
] as const

export const currencyOptions: SelectOption[] = currencies.map((code) => {
  let name: string = code
  try {
    name = new Intl.DisplayNames(undefined, { type: 'currency' }).of(code) ?? code
  } catch {
    /* older engines: the code alone is fine */
  }
  return { value: code, label: `${code} — ${name}` }
})

export function browserTimeZone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'
  } catch {
    return 'UTC'
  }
}

export function timeZoneOptions(current?: string): SelectOption[] {
  let zones: string[] = []
  try {
    zones = Intl.supportedValuesOf('timeZone')
  } catch {
    zones = []
  }
  const all = new Set([...zones, 'UTC', browserTimeZone(), ...(current ? [current] : [])])
  return [...all].sort().map((zone) => ({ value: zone, label: zone.replaceAll('_', ' ') }))
}

/** An instant shown in the event's own zone, with the zone named so nobody misreads it. */
export function formatInZone(iso: string | null | undefined, timeZone: string, withZone = true): string {
  if (!iso) return 'Not set'
  try {
    return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short', timeZone, ...(withZone ? { timeZoneName: 'short' } : {}) }).format(new Date(iso))
  } catch {
    return new Date(iso).toLocaleString()
  }
}

/** A local value (`2026-12-24T18:30`) as typed in the form, shown readably without converting. */
export function formatLocal(local: string | null | undefined): string {
  if (!local) return 'Not set'
  const [date, time] = local.split('T')
  const [y, m, d] = (date ?? '').split('-').map(Number)
  if (!y || !m || !d) return local
  const day = new Date(Date.UTC(y, m - 1, d)).toLocaleDateString(undefined, { dateStyle: 'medium', timeZone: 'UTC' })
  return time ? `${day}, ${time.slice(0, 5)}` : day
}

export function formatBudget(budget: { hasBudgetLimit: boolean; minimumBudget: number | null; maximumBudget: number | null; currency: string | null }): string {
  if (!budget.hasBudgetLimit || budget.maximumBudget == null || !budget.currency) return 'No budget limit'
  const money = (value: number) => {
    try {
      return new Intl.NumberFormat(undefined, { style: 'currency', currency: budget.currency! }).format(value)
    } catch {
      return `${value} ${budget.currency}`
    }
  }
  return budget.minimumBudget != null && budget.minimumBudget > 0
    ? `${money(budget.minimumBudget)} – ${money(budget.maximumBudget)}`
    : `Up to ${money(budget.maximumBudget)}`
}
