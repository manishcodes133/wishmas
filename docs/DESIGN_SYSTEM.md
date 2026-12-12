# Wishmas — Design System

Status: Phase 02. Live reference: **`/design-system`** in the running app (every example there is a
real component). Source of truth for tokens: `frontend/src/index.css` (`@theme`).

## 1. Principles

- **Polished SaaS first, festive second.** Festivity is an accent: one gift-reveal moment, a gold
  glow on highlighted cards, static ornaments, a red-gold-green ribbon. No novelty fonts, no
  continuous animation, no clip-art.
- **Semantic tokens only.** Tailwind's default colour palette and font-size scale are reset to
  `initial`, so `text-stone-500` or `text-sm` generate no CSS. Use `bg-primary`, `text-ink-muted`,
  `text-body-sm`, … Raw scales (`green-*`, `red-*`, `gold-*`, `neutral-*`) exist for the rare
  case a semantic token does not fit.
- **Accessible by construction.** Form controls cannot be rendered without a label; errors are
  wired with `aria-describedby` and announced; overlays use native `<dialog>`; every interactive
  element has a visible focus ring; touch targets are ≥ 44 px on coarse pointers.
- **No invented data.** Metrics without a real source render as "—" (`StatCard value={null}`);
  the landing page has no testimonials or statistics.

## 2. Colour tokens

| Token | Value | Use |
|---|---|---|
| `primary` | `#14532D` Christmas Green | Primary buttons, active nav, focus accents |
| `primary-hover` | `#0F3D22` | Hover for primary |
| `primary-soft` | `#F0F7F2` | Selected / hover tint |
| `secondary` | `#166534` Secondary Green | Icons, secondary emphasis |
| `secondary-soft` | `#DCEFE2` | Icon wells, secondary button |
| `accent` | `#B91C1C` Christmas Red | Festive CTAs, destructive actions |
| `accent-hover` / `accent-soft` | `#991B1B` / `#FEF2F2` | |
| `gold` | `#D4AF37` Warm Gold | **Decoration only** (2.1:1 on white — fails text contrast) |
| `gold-ink` | `#725A1B` | Gold-toned text (passes AA) |
| `background` | `#F8FAF5` | Page background |
| `surface` | `#FFFFFF` | Cards, dialogs, inputs |
| `surface-muted` | `#EEF2EC` | Subtle fills |
| `surface-inverse` | `#0F3D22` | Footer, dark bands |
| `ink` | `#17251D` | Primary text |
| `ink-muted` | `#647067` | Secondary text (4.9:1 on background) |
| `ink-subtle` | `#9AA59C` | Placeholders, decorative text only |
| `border` / `border-strong` | `#DFE5DC` / `#C6CFC4` | Dividers / input borders |
| `success` `warning` `danger` `info` (+ `-soft`) | green-700, gold-700, red-700, blue-700 | Status |
| `focus` | `#1D6B3F` | Focus outline |

Shadows: `shadow-card`, `shadow-raised`, `shadow-overlay`, `shadow-glow-gold`.
Radii: `rounded-control` (10 px, inputs/buttons), `rounded-card` (16 px), `rounded-panel` (20 px, dialogs).
Easing: `ease-festive` = `cubic-bezier(0.22, 1, 0.36, 1)`.

Dark mode is **not** implemented (optional per brief). Because components use semantic tokens
only, it can be added later by redefining the semantic variables under a `.dark` selector.

## 3. Typography

Font: **Inter Variable**, self-hosted via `@fontsource-variable/inter` (no third-party requests).

| Utility | Role | Size / weight / line-height | Element |
|---|---|---|---|
| `text-display` | Display | clamp(40–64 px) / 700 / 1.05 | Hero headline |
| `text-title` | Page heading | clamp(28–36 px) / 700 / 1.15 | `h1` on app pages (PageHeader) |
| `text-heading` | Section heading | 24 px / 600 / 1.25 | `h2` |
| `text-subheading` | Subheading | 18 px / 600 / 1.4 | `h3`, card and dialog titles |
| `text-body-lg` | Lead | 18 px / 400 / 1.65 | Intros |
| `text-body` | Body | 16 px / 400 / 1.6 | Default text |
| `text-body-sm` | Small body | 14 px / 400 / 1.5 | Dense UI, tables |
| `text-label` | Label | 14 px / 500 / 1.25 | Form labels, nav, buttons |
| `text-helper` | Helper | 13 px / 400 / 1.4 | Hints, validation messages |
| `text-caption` | Caption | 12 px / 500 / 1.35 | Metadata, badges |
| `eyebrow` | Eyebrow | 12 px / 600 / uppercase / 0.12em | Above headings |

Inputs use 16 px text below `sm` to prevent iOS zoom-on-focus.

## 4. Components

All in `frontend/src/components/`. Import directly (no barrel files).

| Component | File | Variants / key props |
|---|---|---|
| `Button`, `ButtonLink` | `ui/Button.tsx` (+ `buttonStyles`) | `variant`: primary, secondary, outline, ghost, danger, festive · `size`: sm, md, lg, icon, icon-sm · `isLoading`, `leftIcon`, `rightIcon`, `fullWidth` |
| `Card`, `CardHeader`, `CardFooter` | `ui/Card.tsx` | `variant`: default, muted, outline, festive, inverse · `interactive` (hover lift) · `padding` |
| `Badge` | `ui/Badge.tsx` | `tone`: neutral, primary, success, warning, danger, info, gold · `dot` · `size` |
| `Avatar`, `AvatarGroup` | `ui/Avatar.tsx` | `size` xs–xl · `src` with initials fallback · `status` · **`anonymous`** (Secret Santa: never shows name/photo) |
| `Table` + `TableHead/Body/Row/HeaderCell/Cell` | `ui/Table.tsx` | Horizontally scrolling wrapper, `caption` (+`hideCaption`) |
| `StatCard` | `ui/StatCard.tsx` | `value` (`null` → "—"), `isLoading`, `icon` |
| `TextField` | `forms/TextField.tsx` | `label` (required), `hint`, `error`, `optional`, `hideLabel`, `leading`, `trailing` |
| `TextareaField` | `forms/TextareaField.tsx` | `showCount` + `maxLength` live counter |
| `SelectField` | `forms/SelectField.tsx` | Styled native select, `options`, `placeholder` |
| `DateTimeField` | `forms/DateTimeField.tsx` | `mode`: date, time, datetime (native pickers, ISO values) |
| `Checkbox` | `forms/Checkbox.tsx` | `label`, `description`, `error` |
| `FileUpload` | `forms/FileUpload.tsx` | `variant`: image (thumbnail grid) / file (list) · `accept`, `multiple`, `maxFiles`, `maxSizeBytes`; drag-and-drop; client validation |
| `FieldShell` | `forms/Field.tsx` | Build new controls: label + hint + error + ARIA wiring |
| `Dialog` | `overlay/Dialog.tsx` | `size` sm/md/lg · `footer` · `dismissible` · bottom sheet on mobile · `data-autofocus` for initial focus |
| `ConfirmDialog` | `overlay/ConfirmDialog.tsx` | `tone`: default/danger · `isPending` (blocks dismissal) · Cancel focused first |
| `Drawer` | `overlay/Drawer.tsx` | `side`: left/right — mobile nav, filters |
| `DropdownMenu` | `overlay/DropdownMenu.tsx` | Items: item (`onSelect` or `to`, `tone`, `disabled`), separator, label · `align` · `header` |
| `Tooltip` | `overlay/Tooltip.tsx` | `side`: top/bottom · supplementary text only |
| `Tabs`, `TabList`, `Tab`, `TabPanel` | `navigation/Tabs.tsx` | `variant`: underline, pills · controlled or uncontrolled · animated indicator |
| `Pagination` | `navigation/Pagination.tsx` | 0-based `page` (matches API `PageResponse`), optional "Showing x–y of n" |
| `ToastProvider`, `useToast` | `feedback/Toast.tsx`, `feedback/useToast.ts` | `success`, `error`, `info`, `show({tone:'warning'…})`; pauses on hover/focus; max 4 |
| `Skeleton`, `SkeletonText`, `SkeletonCard`, `SkeletonList`, `SkeletonGroup` | `feedback/Skeleton.tsx` | Wrap placeholders in `SkeletonGroup` so "Loading…" is announced once |
| `EmptyState` | `feedback/EmptyState.tsx` | `variant`: card/plain · `action`, `secondaryAction` |
| `ErrorState` | `feedback/ErrorState.tsx` | `variant`: inline/page · shows API message + request id · `onRetry` |
| `LoadingState`, `Spinner` | `feedback/LoadingState.tsx`, `feedback/Progress.tsx` | |
| `ProgressBar`, `Stepper` | `feedback/Progress.tsx` | Determinate/indeterminate, `tone` · steps with complete/current/upcoming |
| `ErrorBoundary` | `feedback/ErrorBoundary.tsx` | App-level render-error fallback |
| `PageHeader`, `Section` | `layout/PageHeader.tsx` | Title (+document title), eyebrow, breadcrumbs, actions, `level` h1/h2 |
| `AnimatedOutlet` | `layout/AnimatedOutlet.tsx` | Route enter transition |
| `FadeIn` | `motion/FadeIn.tsx` | Scroll-reveal once; `as` div/li/section |
| `GiftReveal` | `festive/GiftReveal.tsx` | One-shot lid lift + sparkle burst |
| `FestiveBackdrop`, `RibbonDivider` | `festive/Ornaments.tsx` | Static decorative SVG |
| `Logo`, `LogoMark` | `brand/Logo.tsx` | |

### Usage rules
- One `primary` button per view; `festive` only for celebratory CTAs; `danger` + `ConfirmDialog`
  for destructive or irreversible actions (delete, re-draw, reveal).
- Use `DropdownMenu` for actions, `SelectField` for form values.
- Never convey status by colour alone — badges always contain text.
- Use `Avatar anonymous` wherever a giver's identity must stay hidden (chat, notifications).
- Every data view handles loading (skeleton), empty (`EmptyState` with a next step), error
  (`ErrorState` with retry) and success.

## 5. Layouts

| Layout | Route prefix | Structure |
|---|---|---|
| `PublicLayout` | `/`, `/design-system`, `/login`, `/signup`, `/join` | Sticky header (solid on scroll), section anchors, drawer menu < `md`, dark footer |
| `ParticipantLayout` | `/app/*` | `AppShell` + **bottom tab bar** < `lg` (Home, My events, Wishlist, Messages, Gifts) |
| `OrganizerLayout` | `/organizer/*` | `AppShell` + organization switcher slot + Organization / Events nav groups |
| `EventManagementLayout` | `/organizer/events/:eventId/*` | Nested in organizer: header + scrollable section nav (Overview, Participants, Wishlists, Matching, Announcements, Christmas Wall, Games, Reveal, Settings) |
| `AdminLayout` | `/admin/*` | `AppShell` with Platform / Trust & safety nav; analytics page pattern = period tabs + KPI row + chart panels |

`AppShell` (`layouts/AppShell.tsx`): fixed 16 rem sidebar ≥ `lg`; drawer below; sticky 64 px
header with notifications link (unread badge prop) and profile menu (`user` prop, signed-out
state today); skip link; `main` uses `container-page`.

Navigation is **data-driven** (`layouts/navigation.ts`). The router generates a
`ModulePlaceholderPage` for every nav destination not yet implemented, so no link 404s; adding a
real route for a path removes its placeholder (`implemented` list in `routes/router.tsx`).
Route guards by role arrive with authentication.

## 6. Responsive breakpoints

| Name | Min width | Behaviour |
|---|---|---|
| base | 0 | Single column; drawer navigation; participant bottom nav; dialogs become bottom sheets |
| `sm` | 640 px | Two-column grids; dialogs centred |
| `md` | 768 px | Public header shows section links |
| `lg` | 1024 px | App sidebar visible; bottom nav hidden; landing hero two columns |
| `xl` | 1280 px | Four-column dashboards |

Containers: `container-page` (max 80 rem, gutters 16/24/32 px). Body has `overflow-x: hidden`
as a safety net; tables and tab lists scroll inside their own wrapper. Safe-area insets are
respected by the bottom nav, dialog footers and toasts.

## 7. Motion

| Pattern | Where | Spec |
|---|---|---|
| Page transition | `AnimatedOutlet` | fade + 8 px rise, 250 ms, enter-only |
| Scroll reveal | `FadeIn` | once per element, 500 ms |
| Dialog / drawer | `Dialog`, `Drawer` | 180–250 ms fade + rise / slide |
| Menu, tooltip, toast | | 120–200 ms |
| Card hover | `Card interactive` | 2 px lift + shadow, CSS |
| Button press | `Button` | `scale(0.98)`, CSS |
| Tabs indicator | `Tabs` | spring shared-layout |
| Gift reveal | `GiftReveal` | lid lift 350 ms + one 800 ms sparkle burst |

`MotionConfig reducedMotion="user"` wraps the app, and a global `prefers-reduced-motion` CSS rule
collapses CSS transitions/animations. Nothing loops except loading indicators (spinner, skeleton
shimmer).

## 8. Adding a component

1. Use semantic tokens and the type scale only; compose with `cn()`.
2. Keep helpers that are not components in a separate module (Fast Refresh rule).
3. Provide keyboard support and ARIA per the WAI-ARIA pattern; respect `pointer-coarse` touch sizes.
4. Add it to `/design-system` and to the table above; add a test under the component's folder.
