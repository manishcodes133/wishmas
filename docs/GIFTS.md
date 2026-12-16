# Wishmas — Gift tracking (Phase 11)

Package `com.wishmas.gifts`. Each Secret Santa keeps a private record of the gift for their current
assignment. No payments, checkout or ordering: prices and links are references only.

## 1. Data (`V10__gifts.sql`)

`gifts`: one row per matching assignment (`uq_gifts_assignment`), with event, giver/recipient participant
ids, giver user id, optional `wishlist_item_id`, name, description, estimated price + currency, product
URL (http/https only), status, private notes, `status_changed_at`, `received_confirmed_at`, timestamps,
`version`. CHECKs: status values, a name from `SELECTED` on, lengths, price 0–1,000,000 with currency.
Rows are created lazily on the Santa's first save. After a rematch the old row belongs to a superseded
assignment and is ignored.

Statuses: `NOT_STARTED → PLANNING → SELECTED → PURCHASED → SHIPPED → DELIVERED → EXCHANGED`. The Santa may
move in either direction (to fix mistakes). From `SELECTED` on a gift name is required; `EXCHANGED` is
allowed from the event's exchange date (or once the event is `REVEAL_PENDING`, or when no date is set).
Saving details moves `NOT_STARTED` to `PLANNING` automatically.

## 2. API (`/api/v1/events/{eventId}/gifts`)

| Method | Path | Who | Notes |
|---|---|---|---|
| GET | `/mine` | Approved participant | Own gift, recipient name, budget + `budgetCheck`, recipient wishlist, deadlines, `editable`/`readOnlyReason`. `no-store`. |
| PUT | `/mine` | Santa | Details. With `wishlistItemId`, blank fields are filled from that item (must be visible on the recipient's wishlist). |
| PUT | `/mine/status` | Santa | `{ status }`. |
| GET | `/incoming` | Approved participant | Recipient view: stage `PREPARING / ON_ITS_WAY / DELIVERED / EXCHANGED`, gift name/description only once the event is `COMPLETED` (revealed). |
| POST | `/incoming/received` | Recipient | Confirms receipt; a named gift moves to at least `DELIVERED`. |
| GET | `/progress` | Organizers | Counts by status, bought, confirmed received, estimated above budget. No identities. |

Edits need the event `ACTIVE` or `REVEAL_PENDING`, an active organization, an approved participant and
a current assignment (422 otherwise). `COMPLETED` is read-only.

## 3. Budget

`budgetCheck` is a warning only: `NO_LIMIT`, `NO_PRICE`, `WITHIN`, `BELOW_MINIMUM`, `ABOVE_MAXIMUM`,
`OTHER_CURRENCY` (no conversion is attempted). Saving is never blocked by the budget; there is no event
setting for stricter validation.

## 4. Privacy

- Only the Santa can read or change gift details (lookup is by their own current assignment; there is
  no gift id in any URL).
- The recipient sees a coarse stage before the reveal, never the details or the Santa.
- Organizers see aggregates only. Event, participant and dashboard APIs contain no gift information.
- Wishlist items are not marked as purchased (that would tell the recipient what is coming).

## 5. Frontend

`features/gifts`: `GiftPage` (event tab **My gift**: progress stepper, status update, gift form with
`GiftSelectionDialog` for the recipient's wishlist, budget indicator, deadlines, incoming gift card with
"I received my gift"), `GiftProgressCard` on the organizer dashboard.

## 6. Limitations

- "Revealed" means the event is `COMPLETED`, which only the Phase 15 reveal does. After the reveal,
  gift tracking stays editable if the organizer allows it (`gift_updates_after_reveal`) and the event
  is not archived. See [REVEAL.md](REVEAL.md).
- Prices in other currencies are not converted for the budget comparison.
