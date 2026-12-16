# Wishmas — Profiles, Organizations and Private Groups (Phase 04)

Authentication identifies a **user** ([AUTHENTICATION.md](AUTHENTICATION.md)); this module decides what a
user may do **inside an organization**. A user can belong to any number of organizations and private groups;
no organization id is stored on the user.

## 1. Data model (migration `V3__profiles_organizations_memberships.sql`)

```
users 1──0..1 user_profiles
users 1──* memberships *──1 organizations
```

| Table | Purpose and key constraints |
|---|---|
| `user_profiles` | `user_id` PK/FK, `first_name`, `last_name`, `username` (unique, stored lower-case, format CHECK), `phone_number`, `bio`, `preferred_language` (format CHECK). Created on first edit; existing accounts backfilled. **Display name, time zone and picture stay on `users` / `user_avatars`** (one source of truth). No credentials here. |
| `organizations` | `id`, `name`, `slug` (unique, format CHECK 3–64, `a-z0-9-`), `description`, `type` (`COMPANY`/`PRIVATE_GROUP`/`COMMUNITY`), `logo_url`, `contact_email`, `website_url`, `visibility` (`PRIVATE`/`PUBLIC`), `status` (`ACTIVE`/`SUSPENDED`/`ARCHIVED`), timestamps, `version`. **No `owner_id`.** |
| `memberships` | `organization_id`, `user_id`, `role` (`OWNER`/`ADMIN`/`MEMBER`), `status` (`ACTIVE`/`SUSPENDED`/`LEFT`), `joined_at`, `left_at`, timestamps, `version`. `UNIQUE (organization_id, user_id)`; FKs are `RESTRICT`; `CHECK ((status='LEFT') = (left_at IS NOT NULL))`; indexes `(user_id, status)` and `(organization_id, status)`. |

### Ownership and consistency

Ownership is **the single OWNER membership**, not a column. Storing the owner twice would let the two copies disagree. The database guarantees:

1. `uq_memberships_single_owner` — a partial unique index: **at most one** owner per organization.
2. Two **deferred constraint triggers** — checked at COMMIT, an organization must have **an ACTIVE OWNER membership**. So an organization cannot be committed without its owner (this is what makes creation atomic), and an owner cannot be demoted, suspended, removed or deleted by any code path, including a bug or a manual SQL change.

The service creates the organization and the owner membership in one `@Transactional` method, taking the owner from the access token.

### Slugs

Generated server-side from the name (accents stripped, `a-z0-9` and single hyphens, ≤ 48 chars before any suffix). A taken slug is **resolved safely** by appending a short random suffix; the unique constraint is the backstop. Clients cannot choose or change a slug (it is immutable so links stay stable).

## 2. Roles and permissions

| Action | OWNER | ADMIN | MEMBER | Non-member |
|---|---|---|---|---|
| See organization details | ✔ | ✔ | ✔ | public orgs only (basic fields) |
| See member list | ✔ (incl. suspended) | ✔ (incl. suspended) | ✔ (active only) | ✘ |
| Edit name, description, logo, contact, website | ✔ | ✔ | ✘ | ✘ |
| Change **type** and **visibility** | ✔ | ✘ | ✘ | ✘ |
| Change a member's role (ADMIN ↔ MEMBER) | ✔ | ✘ | ✘ | ✘ |
| Suspend / reinstate / remove a **regular member** | ✔ | ✔ | ✘ | ✘ |
| Suspend / reinstate / remove an **admin** | ✔ | ✘ | ✘ | ✘ |
| Touch the owner (role, suspend, remove) | ✘ | ✘ | ✘ | ✘ |
| Change one's own role | ✘ | ✘ | ✘ | — |
| Archive / restore the organization | ✔ | ✘ | ✘ | ✘ |
| Leave | ✘ (until ownership transfer exists) | ✔ | ✔ | — |

Everything is decided in one component, `OrganizationAccess`, and the acting user always comes from the validated token. The membership id in a URL is always looked up **inside the organization in the path**, so an id from another tenant is a 404.

### Failure semantics (so existence is not leaked)

| Situation | Response |
|---|---|
| Unknown organization, or a PRIVATE one the caller is not an active member of | **404** |
| PUBLIC organization, caller not a member, asks for members/management | **403** |
| Caller's membership is SUSPENDED | **403** (they can still read `GET …/members/me` to see why) |
| Caller is a member but lacks the role | **403** |
| Change attempted while the organization is ARCHIVED or SUSPENDED | **422** |
| Owner tries to leave, or someone tries to remove themselves | **422** |

Organization and membership states: `SUSPENDED` organizations are a moderation state (platform support, later phase) and cannot be lifted by their owner; owners toggle `ARCHIVED` ↔ `ACTIVE`. A member who leaves or is removed keeps a `LEFT` row (history, and re-joining later reuses it).

## 3. Profile privacy

* `GET/PUT /users/me/profile` — full profile, own account only. There is no way to address another user's profile for writing; the target is always the token's user, and unknown JSON properties (`email`, `role`, `id`, `userId`, `passwordHash` …) are ignored.
* The **e-mail is read-only** here. Changing it needs a verified workflow that does not exist yet.
* `GET /users/{id}/profile` and `GET /users/{id}/avatar` — visible only to **the user themselves or someone who shares an ACTIVE organization** with them; everyone else gets 404. The response contains only `userId`, display name, username, bio and whether there is a picture. Never e-mail, phone, legal name, time zone, language or account state.
* The member list contains the same minimal data (display name, picture flag, role, status, join date). No contact details, ever.
* **Profile picture:** the Phase 03 upload (re-encoded 256×256 PNG, stored in the database) is the single avatar mechanism; this phase deliberately does **not** add an external "avatar URL", which would let viewers' browsers fetch from arbitrary hosts.
* **Organization logo** is an `https://` URL supplied by admins (no credentials, no markup characters). It is rendered with `referrerPolicy="no-referrer"` and falls back to a type icon on failure.

## 4. API (all require a bearer token; errors use the standard `ApiError` body)

| Method | Path | Notes |
|---|---|---|
| GET | `/api/v1/users/me/profile` | Own full profile |
| PUT | `/api/v1/users/me/profile` | Replace editable fields; username unique (400 field error `username`) |
| GET | `/api/v1/users/{userId}/profile` | Narrow public view; 404 unless a shared active organization |
| GET | `/api/v1/users/{userId}/avatar` | *Added:* picture of a visible user (members need it for the member list) |
| POST | `/api/v1/organizations` | 201; caller becomes owner; max 25 owned organizations |
| GET | `/api/v1/organizations` | Caller's ACTIVE memberships with role and member count (plain list, one query) |
| GET | `/api/v1/organizations/{id}` | Includes `permissions` computed for the caller |
| PUT | `/api/v1/organizations/{id}` | Owner/admin; type & visibility owner-only |
| PUT | `/api/v1/organizations/{id}/status` | *Added:* owner archives/restores (`ARCHIVED`/`ACTIVE`) |
| GET | `/api/v1/organizations/{id}/members?page&size` | Paginated (size ≤ 100) |
| GET | `/api/v1/organizations/{id}/members/me` | Own membership |
| PUT | `/api/v1/organizations/{id}/members/{membershipId}/role` | Owner only; ADMIN or MEMBER |
| PUT | `/api/v1/organizations/{id}/members/{membershipId}/status` | *Added:* suspend / reinstate |
| DELETE | `/api/v1/organizations/{id}/members/{membershipId}` | 204; owner cannot be removed |
| POST | `/api/v1/organizations/{id}/leave` | 204; owner cannot |

## 5. Frontend

Routes (inside the signed-in participant area): `/app/organizations`, `/app/organizations/create`, `/app/organizations/:id` (overview), `…/members`, `…/settings`, `/app/profile`, `/app/profile/edit`. `/app/settings` remains account settings (picture, password, preferences). The header has an **organization switcher**; the "current" organization is simply the one in the URL, so there is no hidden state. Buttons are shown from the server-computed `permissions`, but the UI is never the security boundary.

## 6. Decisions and ambiguities

* **Table/column names** follow `DATABASE_DESIGN.md` (`memberships`, `status`) rather than the brief's `organization_memberships` / `membership_status`.
* **Docs:** the brief names `AI_DEVELOPMENT_RULES.md`, `DATABASE.md`, `API.md`, `SECURITY.md`; the repository's equivalents are `DATABASE_DESIGN.md`, `API_SPECIFICATION.md` and `SECURITY_REQUIREMENTS.md` (there is no AI rules file); those were updated.
* **Invitations** (earlier plan) are out of scope; users enter organizations only by creating them until the invitation phase. Tests insert memberships directly in SQL for that reason.
* **Audit log:** the audit module does not exist yet, so no audit records are written.

## 7. Ownership transfer — deferred

Not implemented. A safe transfer needs a pending-transfer record, an explicit confirmation by the **target** (an authenticated action by them, ideally re-authenticated), expiry, cancellation, an atomic swap (old owner → ADMIN, target → OWNER within one transaction, which the DB triggers already tolerate only if both rows change in the same commit) and an audit entry. A one-click transfer would be insecure, so it is left out. Consequence: an owner cannot leave; they can archive the organization.

## 8. Known limitations

* No invitations, join requests or email-change flow yet.
* The organization list is not paginated (capped in practice by the number of memberships).
* The per-user owned-organization cap (25) is a constant, not configuration.
* Logo images load directly from the supplied host; there is no proxy or image validation.
* `SUSPENDED` organizations can only be produced by SQL until a moderation phase.

## 9. Manual testing

Prerequisites as in [AUTHENTICATION.md §5](AUTHENTICATION.md) (backend on 8081, frontend on 5173, Mailpit for verification mail). Use two or three accounts (A, B, C); use separate browser profiles or private windows.

1. **Profile** — as A open *My profile*; edit first/last name, display name, username, bio, phone, time zone, language; the e-mail field is disabled. Saving updates the header name. Try a taken username (B) → field error.
2. **Create** — *Organizations → Create*: try a one-letter name and an `http://` logo → blocked. Create "Acme" → you land on its page as **Owner**; refresh and see it in the list and in the header switcher. Create a second, "Family" (Private group) and switch between them.
3. **Privacy** — as B, open A's organization URL → "not found". A makes it **Public** (Settings) → B sees basic details only (no members tab, no contact email).
4. **Members** — there are no invitations yet, so add B and C with SQL (replace the ids):
   `insert into memberships (id, organization_id, user_id, role, status, joined_at, created_at, updated_at, version) values (gen_random_uuid(), '<org>', '<userB>', 'MEMBER', 'ACTIVE', now(), now(), now(), 0);`
   Then as A: *Members* → promote B to admin (confirmation), suspend C (C now gets "no access"), reinstate, remove.
5. **Roles** — as B (admin): Settings lets you edit details but type/visibility are disabled; you can suspend/remove regular members but have no actions on the owner or other admins.
6. **Leave / owner** — as B choose *Leave* (confirm) → the organization disappears. As A the *Leave* button is absent and a note explains why.
7. **Archive** — A: Settings → Archive (confirm). Editing and member actions are refused; Restore re-enables them.
8. **Direct API checks** (replace tokens/ids): `curl -H "Authorization: Bearer <C>" localhost:8081/api/v1/organizations/<A's private org>` → 404; `PUT …/members/<ownerMembership>/role` as admin → 403.
