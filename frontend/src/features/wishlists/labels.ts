import type { BadgeTone } from '@/components/ui/Badge'
import type { ItemPriority } from './types'

export const priorityLabels: Record<ItemPriority, string> = { HIGH: 'Would love this', MEDIUM: 'Would like', LOW: 'Nice to have' }
export const priorityTones: Record<ItemPriority, BadgeTone> = { HIGH: 'primary', MEDIUM: 'gold', LOW: 'neutral' }

export function formatPrice(price: number | null, currency: string | null): string | null {
  if (price == null || !currency) return null
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(price)
  } catch {
    return `${price} ${currency}`
  }
}
