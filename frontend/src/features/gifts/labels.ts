import type { Step } from '@/components/feedback/Progress'
import type { AlertTone } from '@/components/feedback/Alert'
import { formatPrice } from '@/features/wishlists/labels'
import type { Budget, BudgetCheck, GiftStatus, IncomingStage } from './types'

export const giftStatuses: GiftStatus[] = ['NOT_STARTED', 'PLANNING', 'SELECTED', 'PURCHASED', 'SHIPPED', 'DELIVERED', 'EXCHANGED']

export const giftStatusLabels: Record<GiftStatus, string> = {
  NOT_STARTED: 'Not started',
  PLANNING: 'Planning',
  SELECTED: 'Gift chosen',
  PURCHASED: 'Bought',
  SHIPPED: 'Shipped',
  DELIVERED: 'Delivered',
  EXCHANGED: 'Exchanged',
}

export const giftSteps: Step[] = giftStatuses.map((s) => ({ id: s, label: giftStatusLabels[s] }))

export const stageLabels: Record<IncomingStage, { title: string; description: string }> = {
  NOT_MATCHED: { title: 'Not matched yet', description: 'You’ll get a Secret Santa once the organizers run the matching.' },
  PREPARING: { title: 'Your Secret Santa is preparing', description: 'Something is being planned for you. No peeking!' },
  ON_ITS_WAY: { title: 'Your gift is on its way', description: 'Your Secret Santa has sent it off.' },
  DELIVERED: { title: 'Your gift has arrived', description: 'Enjoy — and keep guessing who sent it.' },
  EXCHANGED: { title: 'Gift exchanged', description: 'The exchange is done.' },
}

export function budgetRange(budget: Budget): string | null {
  if (!budget.hasLimit) return null
  const min = formatPrice(budget.minimum, budget.currency)
  const max = formatPrice(budget.maximum, budget.currency)
  if (min && max) return `${min} – ${max}`
  if (max) return `Up to ${max}`
  if (min) return `At least ${min}`
  return null
}

export const budgetMessages: Record<BudgetCheck, { tone: AlertTone; text: string } | null> = {
  NO_LIMIT: null,
  NO_PRICE: null,
  WITHIN: { tone: 'success', text: 'Within the event budget.' },
  BELOW_MINIMUM: { tone: 'warning', text: 'Below the event’s minimum budget. That’s allowed, but check it’s what you intended.' },
  ABOVE_MAXIMUM: { tone: 'warning', text: 'Above the event’s maximum budget. You can still save it, but please keep it fair for everyone.' },
  OTHER_CURRENCY: { tone: 'info', text: 'The price is in a different currency from the event budget, so it can’t be compared.' },
}
