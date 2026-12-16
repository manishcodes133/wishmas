import type { RecipientWishlist } from '@/features/wishlists/types'

export type GiftStatus = 'NOT_STARTED' | 'PLANNING' | 'SELECTED' | 'PURCHASED' | 'SHIPPED' | 'DELIVERED' | 'EXCHANGED'
export type BudgetCheck = 'NO_LIMIT' | 'NO_PRICE' | 'WITHIN' | 'BELOW_MINIMUM' | 'ABOVE_MAXIMUM' | 'OTHER_CURRENCY'
export type IncomingStage = 'NOT_MATCHED' | 'PREPARING' | 'ON_ITS_WAY' | 'DELIVERED' | 'EXCHANGED'

export interface Budget {
  hasLimit: boolean
  minimum: number | null
  maximum: number | null
  currency: string | null
}

export interface Gift {
  status: GiftStatus
  wishlistItemId: string | null
  name: string | null
  description: string | null
  estimatedPrice: number | null
  currency: string | null
  productUrl: string | null
  privateNotes: string | null
  statusChangedAt: string
  receivedConfirmedAt: string | null
  updatedAt: string
}

export interface MyGift {
  participating: boolean
  matched: boolean
  recipientName: string | null
  gift: Gift | null
  budget: Budget
  budgetCheck: BudgetCheck
  editable: boolean
  readOnlyReason: string | null
  canMarkExchanged: boolean
  purchaseDeadline: string | null
  exchangeAt: string | null
  recipientWishlist: RecipientWishlist | null
}

export interface GiftInput {
  wishlistItemId: string | null
  name: string | null
  description: string | null
  estimatedPrice: number | null
  currency: string | null
  productUrl: string | null
  privateNotes: string | null
}

export interface IncomingGift {
  stage: IncomingStage
  receivedConfirmed: boolean
  canConfirmReceived: boolean
  revealed: boolean
  giftName: string | null
  giftDescription: string | null
  exchangeAt: string | null
}

export interface GiftProgress {
  assignments: number
  byStatus: { status: GiftStatus; count: number }[]
  purchasedOrLater: number
  receivedConfirmed: number
  overBudget: number
}
