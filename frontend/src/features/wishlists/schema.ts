import { z } from 'zod'
import { currencies } from '@/features/events/labels'
import type { ItemInput, WishlistInput, WishlistItem, WishlistVisibility } from './types'

const safeText = /^[^\p{Cc}<>]*$/u
const multiline = /^[^<>\p{Cc}]*(?:[\r\n]+[^<>\p{Cc}]*)*$/u
const money = /^\d{1,7}(?:\.\d{1,2})?$/

/** Mirrors the server: http(s) for product links, https for images, never another scheme or credentials. */
export function isSafeLink(value: string, httpsOnly = false): boolean {
  try {
    const url = new URL(value)
    const schemeOk = httpsOnly ? url.protocol === 'https:' : url.protocol === 'https:' || url.protocol === 'http:'
    return schemeOk && url.hostname.includes('.') && !url.username && !url.password && !/\s/.test(value)
  } catch {
    return false
  }
}

const optionalLink = (httpsOnly: boolean, message: string) =>
  z.string().trim().max(2000, 'Link is too long').refine((v) => v === '' || isSafeLink(v, httpsOnly), message)

export const wishlistSchema = z.object({
  title: z.string().trim().min(1, 'Give your wishlist a title').max(120, 'Title is too long').regex(safeText, 'Title contains invalid characters'),
  introduction: z.string().trim().max(1000, 'Too long').regex(multiline, 'Contains invalid characters'),
  preferences: z.string().trim().max(1000, 'Too long').regex(multiline, 'Contains invalid characters'),
  clothingSize: z.string().trim().max(100, 'Too long').regex(safeText, 'Contains invalid characters'),
  giftNotes: z.string().trim().max(1000, 'Too long').regex(multiline, 'Contains invalid characters'),
  visibility: z.enum(['SANTA_ONLY', 'SANTA_AND_ORGANIZERS']),
})
export type WishlistValues = z.input<typeof wishlistSchema>

export const itemSchema = z
  .object({
    productName: z.string().trim().min(1, 'Name the item').max(150, 'Name is too long').regex(safeText, 'Contains invalid characters'),
    description: z.string().trim().max(1000, 'Too long').regex(multiline, 'Contains invalid characters'),
    productUrl: optionalLink(false, 'Enter a web link starting with https:// or http://'),
    imageUrl: optionalLink(true, 'Enter an image link starting with https://'),
    estimatedPrice: z.string().trim().refine((v) => v === '' || (money.test(v) && Number(v) <= 1_000_000), 'Enter an amount like 25 or 19.99'),
    currency: z.string(),
    category: z.string().trim().max(60, 'Too long').regex(safeText, 'Contains invalid characters'),
    priority: z.enum(['HIGH', 'MEDIUM', 'LOW']),
    notes: z.string().trim().max(500, 'Too long').regex(multiline, 'Contains invalid characters'),
    purchased: z.boolean(),
  })
  .superRefine((v, ctx) => {
    if (v.estimatedPrice !== '' && !(currencies as readonly string[]).includes(v.currency)) {
      ctx.addIssue({ code: 'custom', path: ['currency'], message: 'Choose a currency' })
    }
  })
export type ItemValues = z.input<typeof itemSchema>

const text = (v: string) => (v.trim() === '' ? null : v.trim())

export const wishlistDefaults = (w?: { title: string; introduction: string | null; preferences: string | null; clothingSize: string | null; giftNotes: string | null; visibility: WishlistVisibility } | null): WishlistValues => ({
  title: w?.title ?? 'My wishlist',
  introduction: w?.introduction ?? '',
  preferences: w?.preferences ?? '',
  clothingSize: w?.clothingSize ?? '',
  giftNotes: w?.giftNotes ?? '',
  visibility: w?.visibility ?? 'SANTA_ONLY',
})

export const toWishlistInput = (v: WishlistValues): WishlistInput => ({
  title: v.title.trim(),
  introduction: text(v.introduction),
  preferences: text(v.preferences),
  clothingSize: text(v.clothingSize),
  giftNotes: text(v.giftNotes),
  visibility: v.visibility,
})

export const itemDefaults = (item: WishlistItem | null, currency: string | null): ItemValues => ({
  productName: item?.productName ?? '',
  description: item?.description ?? '',
  productUrl: item?.productUrl ?? '',
  imageUrl: item?.imageUrl ?? '',
  estimatedPrice: item?.estimatedPrice == null ? '' : String(item.estimatedPrice),
  currency: item?.currency ?? currency ?? 'USD',
  category: item?.category ?? '',
  priority: item?.priority ?? 'MEDIUM',
  notes: item?.notes ?? '',
  purchased: item?.status === 'PURCHASED',
})

export const toItemInput = (v: ItemValues): ItemInput => ({
  productName: v.productName.trim(),
  description: text(v.description),
  productUrl: text(v.productUrl),
  imageUrl: text(v.imageUrl),
  estimatedPrice: v.estimatedPrice.trim() === '' ? null : Number(v.estimatedPrice),
  currency: v.estimatedPrice.trim() === '' ? null : v.currency,
  category: text(v.category),
  priority: v.priority,
  notes: text(v.notes),
  status: v.purchased ? 'PURCHASED' : 'ACTIVE',
})
