import { describe, expect, it } from 'vitest'
import { eventSchema, emptyEvent, lockedFields, publishProblems, toInput, type EventValues } from './schema'

const valid = (overrides: Partial<EventValues> = {}): EventValues => ({
  ...emptyEvent(),
  name: 'Office Secret Santa',
  timeZone: 'Europe/London',
  maximumBudget: '25',
  currency: 'GBP',
  registrationOpensAt: '2099-11-01T10:00',
  registrationClosesAt: '2099-11-20T10:00',
  matchingScheduledAt: '2099-11-21T10:00',
  giftPurchaseDeadline: '2099-12-18T10:00',
  giftExchangeAt: '2099-12-20T18:00',
  revealScheduledAt: '2099-12-20T18:00',
  ...overrides,
})

const fieldsWithErrors = (values: EventValues) => {
  const result = eventSchema.safeParse(values)
  return result.success ? [] : result.error.issues.map((issue) => issue.path[0])
}

describe('event form rules', () => {
  it('accepts a complete event', () => {
    expect(fieldsWithErrors(valid())).toEqual([])
  })

  it('enforces the date order, one error per field', () => {
    expect(fieldsWithErrors(valid({ registrationClosesAt: '2099-10-01T10:00' }))).toContain('registrationClosesAt')
    expect(fieldsWithErrors(valid({ matchingScheduledAt: '2099-11-19T10:00' }))).toContain('matchingScheduledAt')
    expect(fieldsWithErrors(valid({ giftPurchaseDeadline: '2099-12-21T10:00' }))).toContain('giftPurchaseDeadline')
    expect(fieldsWithErrors(valid({ revealScheduledAt: '2099-12-19T10:00' }))).toContain('revealScheduledAt')
  })

  it('checks the budget only when a budget is set', () => {
    expect(fieldsWithErrors(valid({ minimumBudget: '30' }))).toContain('minimumBudget')
    expect(fieldsWithErrors(valid({ maximumBudget: '' }))).toContain('maximumBudget')
    expect(fieldsWithErrors(valid({ currency: 'XYZ' }))).toContain('currency')
    expect(fieldsWithErrors(valid({ hasBudgetLimit: false, maximumBudget: '', currency: '' }))).toEqual([])
    expect(toInput(valid({ hasBudgetLimit: false })).maximumBudget).toBeNull()
  })

  it('keeps the participant limit at or above the minimum', () => {
    expect(fieldsWithErrors(valid({ participantLimit: '2', minimumParticipants: '3' }))).toContain('participantLimit')
  })

  it('sends local times with seconds and never a status', () => {
    const input = toInput(valid(), true)
    expect(input.registrationOpensAt).toBe('2099-11-01T10:00:00')
    expect(input.publish).toBe(true)
    expect(input).not.toHaveProperty('status')
  })

  it('lists what is missing before publishing', () => {
    expect(publishProblems(valid())).toEqual([])
    expect(publishProblems(valid({ giftExchangeAt: '' })).map((p) => p.field)).toEqual(['giftExchangeAt'])
  })

  it('locks fields by status like the server', () => {
    expect(lockedFields('DRAFT').size).toBe(0)
    expect(lockedFields('UPCOMING').has('eventType')).toBe(true)
    expect(lockedFields('UPCOMING').has('timeZone')).toBe(false)
    expect(lockedFields('REGISTRATION_OPEN').has('timeZone')).toBe(true)
    expect(lockedFields('MATCHING').has('maximumBudget')).toBe(true)
    expect(lockedFields('MATCHING').has('name')).toBe(false)
  })
})
