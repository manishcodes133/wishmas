import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as api from './api'
import type { ItemInput, MyWishlist, Wishlist, WishlistInput } from './types'

export const wishlistKeys = {
  mine: (eventId: string) => ['wishlists', eventId, 'me'] as const,
  status: (eventId: string) => ['wishlists', eventId, 'status'] as const,
  shared: (eventId: string, wishlistId: string) => ['wishlists', eventId, 'shared', wishlistId] as const,
}

export function useMyWishlist(eventId: string) {
  return useQuery({ queryKey: wishlistKeys.mine(eventId), queryFn: () => api.getMyWishlist(eventId), retry: false })
}

export function useWishlistStatus(eventId: string, enabled: boolean) {
  return useQuery({ queryKey: wishlistKeys.status(eventId), queryFn: () => api.getWishlistStatus(eventId), enabled, retry: false })
}

export function useSharedWishlist(eventId: string, wishlistId: string | null) {
  return useQuery({
    queryKey: wishlistKeys.shared(eventId, wishlistId ?? ''),
    queryFn: () => api.getSharedWishlist(eventId, wishlistId!),
    enabled: !!wishlistId,
    retry: false,
  })
}

/** Every wishlist call returns the whole wishlist: store it as the new truth. */
function useWishlistMutation<TVars>(eventId: string, fn: (vars: TVars) => Promise<Wishlist>) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: fn,
    onSuccess: (wishlist) => {
      client.setQueryData<MyWishlist>(wishlistKeys.mine(eventId), (old) => (old ? { ...old, wishlist, canCreate: false } : old))
      void client.invalidateQueries({ queryKey: wishlistKeys.mine(eventId) })
    },
  })
}

export function useCreateWishlist(eventId: string) {
  return useWishlistMutation(eventId, (input: WishlistInput) => api.createWishlist(eventId, input))
}

export function useUpdateWishlist(eventId: string) {
  return useWishlistMutation(eventId, (input: WishlistInput) => api.updateWishlist(eventId, input))
}

export function useAddItem(eventId: string) {
  return useWishlistMutation(eventId, (input: ItemInput) => api.addItem(eventId, input))
}

export function useUpdateItem(eventId: string, wishlistId: string) {
  return useWishlistMutation(eventId, ({ itemId, input }: { itemId: string; input: ItemInput }) => api.updateItem(wishlistId, itemId, input))
}

export function useDeleteItem(eventId: string, wishlistId: string) {
  return useWishlistMutation(eventId, (itemId: string) => api.deleteItem(wishlistId, itemId))
}

export function useReorderItems(eventId: string, wishlistId: string) {
  return useWishlistMutation(eventId, (itemIds: string[]) => api.reorderItems(wishlistId, itemIds))
}

export function useCompleteWishlist(eventId: string, wishlistId: string) {
  return useWishlistMutation(eventId, (complete: boolean) => (complete ? api.completeWishlist(wishlistId) : api.reopenWishlist(wishlistId)))
}
