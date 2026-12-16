# Wishmas — Wishlists (Phase 08)

## 1. Model (`V7__wishlists.sql`)

- `event_wishlists`: one per participant per event (unique `participant_id` and `(event_id, user_id)`):
  title, introduction, preferences, clothing size, gift notes, `visibility`
  (`SANTA_ONLY` default, or `SANTA_AND_ORGANIZERS`), `completed_at`.
- `wishlist_items`: product name, description, product link, image link, estimated price + currency,
  category, priority (`HIGH | MEDIUM | LOW`), notes, position, status (`ACTIVE | PURCHASED | REMOVED`).
  Deleting sets `REMOVED` (kept for later gift tracking, never shown). Max 50 visible items.
- CHECK constraints: lengths, `http(s)://` product links and `https://` image links only, price
  0–1,000,000 with a 3-letter currency (or neither), enum values.

## 2. Rules

- Only **confirmed (approved) participants** have a wishlist; the caller must still be an active member
  of the event's organization.
- Editable while the event has not ended, before the gift purchase deadline, and — from matching on —
  only when the event allows wishlist updates after matching.
- **Complete** locks the wishlist (needs ≥1 item); the owner can **reopen** it to edit, under the same
  rules. Reordering must list every visible item exactly once.
- Links are references only. Wishmas never fetches, scrapes or verifies shop pages and processes no
  purchases. Any legitimate shop works (Amazon, Flipkart, Myntra, …); `javascript:`, `data:`, `file:`,
  embedded credentials and whitespace are rejected (server and database). Links open with
  `noopener noreferrer nofollow`; images load with no referrer.

## 3. Privacy

| Who | Sees |
| --- | --- |
| Owner | everything, through `/wishlists/me` |
| Assigned Secret Santa | contents, read-only, via `RecipientWishlistService` (used by matching, Phase 09) |
| Organizers | completion status and item count per participant; contents only if the owner chose `SANTA_AND_ORGANIZERS` |
| Anyone else | nothing (wishlist ids return 404 to non-owners) |

`RecipientWishlistService.forRecipient` performs no authorization; only the matching module may call it,
after proving the caller is the recipient's Santa.

## 4. API

| Method | Path |
| --- | --- |
| POST | `/api/v1/events/{eventId}/wishlists` |
| GET · PUT | `/api/v1/events/{eventId}/wishlists/me` (GET returns `{wishlist, canCreate, blockedReason, defaultCurrency}`) |
| POST | `/api/v1/events/{eventId}/wishlists/me/items` |
| PUT · DELETE | `/api/v1/wishlists/{wishlistId}/items/{itemId}` |
| PUT | `/api/v1/wishlists/{wishlistId}/items/reorder` `{itemIds}` |
| POST | `/api/v1/wishlists/{wishlistId}/complete` · `/reopen` |
| GET | `/api/v1/events/{eventId}/wishlists/status` (organizers) |
| GET | `/api/v1/events/{eventId}/wishlists/{wishlistId}` (organizers, shared wishlists only) |

Every mutation returns the whole wishlist.

## 5. Frontend

`/app/events/:id/wishlist` ("My wishlist" tab for confirmed participants): details form, item cards,
add/edit dialog (product link, priority, price/currency, image, notes, "already have it"), up/down
reordering (keyboard and touch friendly), completion badge and progress. Organizers get a wishlist
completion card on the Participants tab. `RecipientWishlistView` renders a wishlist read-only for the
Secret Santa.
