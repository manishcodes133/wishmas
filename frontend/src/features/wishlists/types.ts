/** Shapes shared with backend/src/main/java/com/wishmas/wishlists. */

export type WishlistVisibility = 'SANTA_ONLY' | 'SANTA_AND_ORGANIZERS'
export type ItemPriority = 'HIGH' | 'MEDIUM' | 'LOW'
export type ItemStatus = 'ACTIVE' | 'PURCHASED' | 'REMOVED'

export interface WishlistItem {
  id: string
  productName: string
  description: string | null
  productUrl: string | null
  imageUrl: string | null
  estimatedPrice: number | null
  currency: string | null
  category: string | null
  priority: ItemPriority
  notes: string | null
  position: number
  status: ItemStatus
}

export interface Wishlist {
  id: string
  eventId: string
  title: string
  introduction: string | null
  preferences: string | null
  clothingSize: string | null
  giftNotes: string | null
  visibility: WishlistVisibility
  completed: boolean
  completedAt: string | null
  items: WishlistItem[]
  editable: boolean
  editBlockedReason: string | null
  maxItems: number
  updatedAt: string
}

export interface MyWishlist {
  wishlist: Wishlist | null
  canCreate: boolean
  blockedReason: string | null
  defaultCurrency: string | null
}

export interface WishlistInput {
  title: string
  introduction: string | null
  preferences: string | null
  clothingSize: string | null
  giftNotes: string | null
  visibility: WishlistVisibility
}

export interface ItemInput {
  productName: string
  description: string | null
  productUrl: string | null
  imageUrl: string | null
  estimatedPrice: number | null
  currency: string | null
  category: string | null
  priority: ItemPriority
  notes: string | null
  status?: ItemStatus
}

/** What a Secret Santa sees of their recipient's wishlist. */
export interface RecipientWishlist {
  title: string
  introduction: string | null
  preferences: string | null
  clothingSize: string | null
  giftNotes: string | null
  completed: boolean
  items: WishlistItem[]
  updatedAt: string
}

export interface EventWishlistStatus {
  participants: number
  withWishlist: number
  completed: number
  entries: { participantId: string; name: string; hasWishlist: boolean; itemCount: number; completed: boolean; sharedWishlistId: string | null }[]
}
