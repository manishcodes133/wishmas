import { z } from 'zod'
import { browserTimeZone, currencies } from './labels'
import type { EventInput, EventStatus, WishmasEvent } from './types'

/**
 * Client-side validation for the event form. It mirrors the server's rules so mistakes show up as
 * you type; the server checks everything again and remains the authority.
 *
 * Dates are local values (`2026-12-24T18:30`) in the event's own time zone. Two values in the same
 * format and zone compare correctly as strings, so the order rules need no conversion here.
 */
const safeText = /^[^\p{Cc}<>]*$/u
const multiline = /^[^<>\p{Cc}]*(?:[\r\n]+[^<>\p{Cc}]*)*$/u
const httpsUrl = /^https:\/\/[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?(?::[0-9]{1,5})?(?:[/?#][^\s<>"'\\@]*)?$/
const money = /^\d{1,7}(?:\.\d{1,2})?$/
const whole = /^\d{1,5}$/

export const eventTypes = ['SECRET_SANTA', 'GIFT_EXCHANGE', 'CHRISTMAS_CELEBRATION', 'CUSTOM'] as const

const optionalNumber = (pattern: RegExp, message: string) => z.string().trim().refine((value) => value === '' || pattern.test(value), message)

export const eventSchema = z
  .object({
    name: z.string().trim().min(3, 'Enter at least 3 characters').max(120, 'Name is too long').regex(safeText, 'Name contains invalid characters'),
    eventType: z.enum(eventTypes),
    description: z.string().trim().max(2000, 'Description is too long').regex(multiline, 'Description contains invalid characters'),
    coverImageUrl: z.string().trim().max(500, 'Link is too long').refine((v) => v === '' || httpsUrl.test(v), 'Enter a valid link starting with https://'),
    customMessage: z.string().trim().max(1000, 'Message is too long').regex(multiline, 'Message contains invalid characters'),

    hasBudgetLimit: z.boolean(),
    minimumBudget: optionalNumber(money, 'Enter an amount like 10 or 12.50'),
    maximumBudget: optionalNumber(money, 'Enter an amount like 25 or 30.00'),
    currency: z.string(),

    timeZone: z.string().min(1, 'Choose a time zone'),
    registrationOpensAt: z.string(),
    registrationClosesAt: z.string(),
    participantLimit: optionalNumber(whole, 'Enter a whole number'),
    minimumParticipants: z.string().trim().regex(whole, 'Enter a whole number'),
    allowSelfRegistration: z.boolean(),
    requireOrganizerApproval: z.boolean(),
    allowLateRegistration: z.boolean(),
    allowMemberWithdrawal: z.boolean(),

    matchingScheduledAt: z.string(),
    giftPurchaseDeadline: z.string(),
    giftExchangeAt: z.string(),
    revealScheduledAt: z.string(),

    requireWishlist: z.boolean(),
    allowAnonymousChat: z.boolean(),
    allowWishlistUpdatesAfterMatching: z.boolean(),
    wallEnabled: z.boolean(),
    allowAnonymousWallPosts: z.boolean(),
  })
  .superRefine((v, ctx) => {
    const issue = (path: keyof EventValues, message: string) => ctx.addIssue({ code: 'custom', path: [path], message })

    if (v.hasBudgetLimit) {
      if (v.maximumBudget === '') issue('maximumBudget', 'Enter the maximum budget')
      else if (Number(v.maximumBudget) > 1_000_000) issue('maximumBudget', 'The maximum is 1,000,000')
      if (!(currencies as readonly string[]).includes(v.currency)) issue('currency', 'Choose a currency')
      if (v.minimumBudget !== '' && v.maximumBudget !== '' && Number(v.minimumBudget) > Number(v.maximumBudget)) {
        issue('minimumBudget', 'The minimum budget cannot be more than the maximum')
      }
    }

    const minimum = Number(v.minimumParticipants)
    if (v.minimumParticipants !== '' && (minimum < 2 || minimum > 10_000)) issue('minimumParticipants', 'Between 2 and 10,000')
    if (v.participantLimit !== '') {
      const limit = Number(v.participantLimit)
      if (limit < 2 || limit > 10_000) issue('participantLimit', 'Between 2 and 10,000')
      else if (limit < minimum) issue('participantLimit', `At least the minimum number of participants (${minimum})`)
    }

    // Same rules, same order, same fields as EventRules.validate on the server.
    const seen = new Set<string>()
    const order = (field: keyof EventValues, later: string, earlier: string, equalAllowed: boolean, message: string) => {
      if (!later || !earlier || seen.has(field)) return
      if (equalAllowed ? later < earlier : later <= earlier) {
        seen.add(field)
        issue(field, message)
      }
    }
    order('registrationClosesAt', v.registrationClosesAt, v.registrationOpensAt, false, 'Registration must close after it opens')
    order('matchingScheduledAt', v.matchingScheduledAt, v.registrationClosesAt, true, 'Matching must happen on or after registration closes')
    order('giftPurchaseDeadline', v.giftPurchaseDeadline, v.matchingScheduledAt, true, 'The gift purchase deadline must be on or after matching')
    order('giftPurchaseDeadline', v.giftExchangeAt, v.giftPurchaseDeadline, true, 'The gift purchase deadline must be on or before the gift exchange')
    order('giftExchangeAt', v.giftExchangeAt, v.registrationClosesAt, false, 'The gift exchange must be after registration closes')
    order('giftExchangeAt', v.giftExchangeAt, v.matchingScheduledAt, true, 'The gift exchange must be on or after matching')
    order('revealScheduledAt', v.revealScheduledAt, v.giftExchangeAt, true, 'The reveal must be on or after the gift exchange')
    order('revealScheduledAt', v.revealScheduledAt, v.matchingScheduledAt, false, 'The reveal must be after matching')
  })

export type EventValues = z.input<typeof eventSchema>

/** Which fields each wizard step owns, so "Next" validates only that step. */
export const stepFields = {
  basics: ['name', 'eventType', 'description', 'coverImageUrl', 'customMessage'],
  budget: ['hasBudgetLimit', 'minimumBudget', 'maximumBudget', 'currency'],
  registration: [
    'registrationOpensAt',
    'registrationClosesAt',
    'participantLimit',
    'minimumParticipants',
    'allowSelfRegistration',
    'requireOrganizerApproval',
    'allowLateRegistration',
    'allowMemberWithdrawal',
  ],
  schedule: ['timeZone', 'matchingScheduledAt', 'giftPurchaseDeadline', 'giftExchangeAt', 'revealScheduledAt', 'requireWishlist', 'allowAnonymousChat', 'allowWishlistUpdatesAfterMatching', 'wallEnabled', 'allowAnonymousWallPosts'],
} as const satisfies Record<string, readonly (keyof EventValues)[]>

export type StepId = keyof typeof stepFields

export function emptyEvent(): EventValues {
  return {
    name: '',
    eventType: 'SECRET_SANTA',
    description: '',
    coverImageUrl: '',
    customMessage: '',
    hasBudgetLimit: true,
    minimumBudget: '',
    maximumBudget: '',
    currency: 'USD',
    timeZone: browserTimeZone(),
    registrationOpensAt: '',
    registrationClosesAt: '',
    participantLimit: '',
    minimumParticipants: '3',
    allowSelfRegistration: true,
    requireOrganizerApproval: false,
    allowLateRegistration: false,
    allowMemberWithdrawal: true,
    matchingScheduledAt: '',
    giftPurchaseDeadline: '',
    giftExchangeAt: '',
    revealScheduledAt: '',
    requireWishlist: false,
    allowAnonymousChat: true,
    allowWishlistUpdatesAfterMatching: true,
    wallEnabled: true,
    allowAnonymousWallPosts: false,
  }
}

/** `2026-12-24T18:30:00` → `2026-12-24T18:30`, the value a datetime-local input expects. */
const toInputValue = (local: string | null) => (local ? local.slice(0, 16) : '')

export function valuesFromEvent(event: WishmasEvent): EventValues {
  return {
    name: event.name,
    eventType: event.eventType,
    description: event.description ?? '',
    coverImageUrl: event.coverImageUrl ?? '',
    customMessage: event.customMessage ?? '',
    hasBudgetLimit: event.budget.hasBudgetLimit,
    minimumBudget: event.budget.minimumBudget == null ? '' : String(event.budget.minimumBudget),
    maximumBudget: event.budget.maximumBudget == null ? '' : String(event.budget.maximumBudget),
    currency: event.budget.currency ?? 'USD',
    timeZone: event.timeZone,
    registrationOpensAt: toInputValue(event.localTimes.registrationOpensAt),
    registrationClosesAt: toInputValue(event.localTimes.registrationClosesAt),
    participantLimit: event.registration.participantLimit == null ? '' : String(event.registration.participantLimit),
    minimumParticipants: String(event.registration.minimumParticipants),
    allowSelfRegistration: event.registration.allowSelfRegistration,
    requireOrganizerApproval: event.registration.requireOrganizerApproval,
    allowLateRegistration: event.registration.allowLateRegistration,
    allowMemberWithdrawal: event.registration.allowMemberWithdrawal,
    matchingScheduledAt: toInputValue(event.localTimes.matchingScheduledAt),
    giftPurchaseDeadline: toInputValue(event.localTimes.giftPurchaseDeadline),
    giftExchangeAt: toInputValue(event.localTimes.giftExchangeAt),
    revealScheduledAt: toInputValue(event.localTimes.revealScheduledAt),
    requireWishlist: event.participation.requireWishlist,
    allowAnonymousChat: event.participation.allowAnonymousChat,
    allowWishlistUpdatesAfterMatching: event.participation.allowWishlistUpdatesAfterMatching,
    wallEnabled: event.participation.wallEnabled,
    allowAnonymousWallPosts: event.participation.allowAnonymousWallPosts,
  }
}

const text = (value: string) => (value.trim() === '' ? null : value.trim())
const date = (value: string) => (value === '' ? null : value.length === 16 ? `${value}:00` : value)
const num = (value: string) => (value.trim() === '' ? null : Number(value))

export function toInput(v: EventValues, publish = false): EventInput {
  return {
    name: v.name.trim(),
    description: text(v.description),
    eventType: v.eventType,
    coverImageUrl: text(v.coverImageUrl),
    customMessage: text(v.customMessage),
    timeZone: v.timeZone,
    hasBudgetLimit: v.hasBudgetLimit,
    minimumBudget: v.hasBudgetLimit ? num(v.minimumBudget) : null,
    maximumBudget: v.hasBudgetLimit ? num(v.maximumBudget) : null,
    currency: v.hasBudgetLimit ? v.currency : null,
    registrationOpensAt: date(v.registrationOpensAt),
    registrationClosesAt: date(v.registrationClosesAt),
    participantLimit: num(v.participantLimit),
    minimumParticipants: Number(v.minimumParticipants || 3),
    allowSelfRegistration: v.allowSelfRegistration,
    requireOrganizerApproval: v.requireOrganizerApproval,
    allowLateRegistration: v.allowLateRegistration,
    allowMemberWithdrawal: v.allowMemberWithdrawal,
    matchingScheduledAt: date(v.matchingScheduledAt),
    giftPurchaseDeadline: date(v.giftPurchaseDeadline),
    giftExchangeAt: date(v.giftExchangeAt),
    revealScheduledAt: date(v.revealScheduledAt),
    requireWishlist: v.requireWishlist,
    allowAnonymousChat: v.allowAnonymousChat,
    allowWishlistUpdatesAfterMatching: v.allowWishlistUpdatesAfterMatching,
    wallEnabled: v.wallEnabled,
    allowAnonymousWallPosts: v.allowAnonymousWallPosts,
    ...(publish ? { publish: true } : {}),
  }
}

/** "Now" as a local value in the given zone, for comparing with form values. */
export function nowInZone(timeZone: string): string {
  try {
    const parts = Object.fromEntries(
      new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
        .formatToParts(new Date())
        .map((p) => [p.type, p.value]),
    )
    return `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}`
  } catch {
    return new Date().toISOString().slice(0, 16)
  }
}

/** What stops publishing (same checks as the server). Empty means ready. */
export function publishProblems(v: EventValues): { field: keyof EventValues; message: string }[] {
  const now = nowInZone(v.timeZone)
  const problems: { field: keyof EventValues; message: string }[] = []
  if (!v.registrationOpensAt) problems.push({ field: 'registrationOpensAt', message: 'Set when registration opens' })
  if (!v.registrationClosesAt) problems.push({ field: 'registrationClosesAt', message: 'Set when registration closes' })
  else if (v.registrationClosesAt <= now) problems.push({ field: 'registrationClosesAt', message: 'Registration must close in the future' })
  if (!v.giftExchangeAt) problems.push({ field: 'giftExchangeAt', message: 'Set the gift exchange date' })
  else if (v.giftExchangeAt <= now) problems.push({ field: 'giftExchangeAt', message: 'The gift exchange must be in the future' })
  return problems
}

/** Which fields the server will refuse to change in this status (mirrors EventService.update). */
export function lockedFields(status: EventStatus | undefined): Set<keyof EventValues> {
  const locked = new Set<keyof EventValues>()
  if (!status || status === 'DRAFT') return locked
  locked.add('eventType')
  const order: EventStatus[] = ['UPCOMING', 'REGISTRATION_OPEN', 'REGISTRATION_CLOSED', 'MATCHING', 'ACTIVE', 'REVEAL_PENDING']
  const at = order.indexOf(status)
  if (at >= 1) {
    locked.add('registrationOpensAt')
    locked.add('timeZone')
  }
  if (at >= 3 || at === -1) {
    for (const fields of Object.values(stepFields)) for (const field of fields) locked.add(field)
    for (const editable of ['name', 'description', 'coverImageUrl', 'customMessage'] as const) locked.delete(editable)
    // Christmas Wall settings stay editable until the event ends.
    if (at !== -1) for (const editable of ['wallEnabled', 'allowAnonymousWallPosts'] as const) locked.delete(editable)
  }
  return locked
}
