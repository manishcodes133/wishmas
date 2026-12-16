import { apiClient } from '@/services/apiClient'
import type { EventWishlistStatus, ItemInput, MyWishlist, Wishlist, WishlistInput } from './types'

const eventBase = (eventId: string) => `/api/v1/events/${eventId}/wishlists`
const listBase = (wishlistId: string) => `/api/v1/wishlists/${wishlistId}`

export const getMyWishlist = async (eventId: string) => (await apiClient.get<MyWishlist>(`${eventBase(eventId)}/me`)).data
export const createWishlist = async (eventId: string, input: WishlistInput) => (await apiClient.post<Wishlist>(eventBase(eventId), input)).data
export const updateWishlist = async (eventId: string, input: WishlistInput) => (await apiClient.put<Wishlist>(`${eventBase(eventId)}/me`, input)).data
export const addItem = async (eventId: string, input: ItemInput) => (await apiClient.post<Wishlist>(`${eventBase(eventId)}/me/items`, input)).data
export const updateItem = async (wishlistId: string, itemId: string, input: ItemInput) =>
  (await apiClient.put<Wishlist>(`${listBase(wishlistId)}/items/${itemId}`, input)).data
export const deleteItem = async (wishlistId: string, itemId: string) => (await apiClient.delete<Wishlist>(`${listBase(wishlistId)}/items/${itemId}`)).data
export const reorderItems = async (wishlistId: string, itemIds: string[]) =>
  (await apiClient.put<Wishlist>(`${listBase(wishlistId)}/items/reorder`, { itemIds })).data
export const completeWishlist = async (wishlistId: string) => (await apiClient.post<Wishlist>(`${listBase(wishlistId)}/complete`)).data
export const reopenWishlist = async (wishlistId: string) => (await apiClient.post<Wishlist>(`${listBase(wishlistId)}/reopen`)).data
export const getWishlistStatus = async (eventId: string) => (await apiClient.get<EventWishlistStatus>(`${eventBase(eventId)}/status`)).data
export const getSharedWishlist = async (eventId: string, wishlistId: string) => (await apiClient.get<Wishlist>(`${eventBase(eventId)}/${wishlistId}`)).data
