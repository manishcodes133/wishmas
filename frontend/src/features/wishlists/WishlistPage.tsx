import { CheckCircle2, Gift, Lock, Plus, RotateCcw, Save } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { ProgressBar } from '@/components/feedback/Progress'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { useAddItem, useCompleteWishlist, useCreateWishlist, useDeleteItem, useMyWishlist, useReorderItems, useUpdateItem, useUpdateWishlist } from './hooks'
import { ItemDialog } from './ItemDialog'
import { toWishlistInput, wishlistDefaults, wishlistSchema } from './schema'
import type { MyWishlist, Wishlist, WishlistItem } from './types'
import { WishlistItemCard } from './WishlistItemCard'

const visibilityOptions = [
  { value: 'SANTA_ONLY', label: 'Only my Secret Santa' },
  { value: 'SANTA_AND_ORGANIZERS', label: 'My Secret Santa and the organizers' },
]

/** The participant's own wishlist for this event. Only they can see or change it here. */
export function WishlistPage() {
  const event = useCurrentEvent()
  const { data, isPending, isError, error, refetch } = useMyWishlist(event.id)

  if (isPending) return <SkeletonList rows={3} />
  if (isError) {
    return error instanceof ApiClientError && error.status === 403 ? (
      <EmptyState icon={<Gift aria-hidden="true" />} title="Wishlists are for confirmed participants" description="Join the event first; once you’re confirmed you can write your wishlist." />
    ) : (
      <ErrorState title="We couldn’t load your wishlist" error={error} onRetry={() => void refetch()} />
    )
  }
  return <WishlistEditor eventId={event.id} data={data} />
}

function WishlistEditor({ eventId, data }: { eventId: string; data: MyWishlist }) {
  const wishlist = data.wishlist
  if (!wishlist) {
    if (!data.canCreate) {
      return <EmptyState icon={<Lock aria-hidden="true" />} title="You can’t create a wishlist right now" description={data.blockedReason ?? undefined} />
    }
    return <DetailsForm eventId={eventId} wishlist={null} />
  }
  return <ExistingWishlist eventId={eventId} wishlist={wishlist} defaultCurrency={data.defaultCurrency} />
}

function DetailsForm({ eventId, wishlist, onDone }: { eventId: string; wishlist: Wishlist | null; onDone?: () => void }) {
  const toast = useToast()
  const create = useCreateWishlist(eventId)
  const update = useUpdateWishlist(eventId)
  const mutation = wishlist ? update : create
  const form = useZodForm(wishlistSchema, { defaultValues: wishlistDefaults(wishlist) })
  const { errors } = form.formState
  const { setError } = form

  useEffect(() => {
    if (mutation.error instanceof ApiClientError) applyServerFieldErrors({ setError }, mutation.error)
  }, [mutation.error, setError])

  const submit = form.handleSubmit((values) =>
    mutation.mutate(toWishlistInput(values), {
      onSuccess: () => {
        toast.success(wishlist ? 'Wishlist updated' : 'Wishlist created', wishlist ? undefined : 'Now add the things you’d love.')
        onDone?.()
      },
    }),
  )

  return (
    <Card>
      <CardHeader icon={<Gift aria-hidden="true" />} title={wishlist ? 'About your wishlist' : 'Start your wishlist'} description="Help your Secret Santa get it right. Only they will see this (and organizers, if you allow it)." />
      <form noValidate onSubmit={submit} className="flex flex-col gap-4">
        {mutation.isError && !(mutation.error instanceof ApiClientError && mutation.error.fieldErrors.length > 0) && (
          <Alert tone="danger" title="That didn’t save">
            {describeAuthError(mutation.error)}
          </Alert>
        )}
        <TextField label="Title" required maxLength={120} error={errors.title?.message} {...form.register('title')} />
        <TextareaField label="A little about you" optional rows={3} maxLength={1000} error={errors.introduction?.message} {...form.register('introduction')} />
        <TextareaField label="Things you like" optional rows={3} maxLength={1000} hint="Colours, hobbies, favourite brands…" error={errors.preferences?.message} {...form.register('preferences')} />
        <div className="grid gap-4 sm:grid-cols-2">
          <TextField label="Sizes" optional maxLength={100} placeholder="e.g. M, shoe 42" error={errors.clothingSize?.message} {...form.register('clothingSize')} />
          <SelectField label="Who can see it" options={visibilityOptions} {...form.register('visibility')} />
        </div>
        <TextareaField label="Good to know" optional rows={2} maxLength={1000} hint="Allergies, dietary needs, things you don’t want…" error={errors.giftNotes?.message} {...form.register('giftNotes')} />
        <div className="flex justify-end gap-2">
          {onDone && (
            <Button variant="ghost" onClick={onDone} disabled={mutation.isPending}>
              Cancel
            </Button>
          )}
          <Button type="submit" leftIcon={<Save aria-hidden="true" />} isLoading={mutation.isPending}>
            {wishlist ? 'Save' : 'Create wishlist'}
          </Button>
        </div>
      </form>
    </Card>
  )
}

function ExistingWishlist({ eventId, wishlist, defaultCurrency }: { eventId: string; wishlist: Wishlist; defaultCurrency: string | null }) {
  const toast = useToast()
  const [editingDetails, setEditingDetails] = useState(false)
  const [dialog, setDialog] = useState<{ item: WishlistItem | null } | null>(null)
  const [deleting, setDeleting] = useState<WishlistItem | null>(null)
  const add = useAddItem(eventId)
  const update = useUpdateItem(eventId, wishlist.id)
  const remove = useDeleteItem(eventId, wishlist.id)
  const reorder = useReorderItems(eventId, wishlist.id)
  const complete = useCompleteWishlist(eventId, wishlist.id)
  const editable = wishlist.editable && !wishlist.completed
  const saving = dialog?.item ? update : add

  const move = (index: number, direction: -1 | 1) => {
    const ids = wishlist.items.map((i) => i.id)
    const target = index + direction
    if (target < 0 || target >= ids.length) return
    ;[ids[index], ids[target]] = [ids[target]!, ids[index]!]
    reorder.mutate(ids, { onError: (e) => toast.error('Couldn’t reorder', describeAuthError(e)) })
  }

  const toggleComplete = () =>
    complete.mutate(!wishlist.completed, {
      onSuccess: (w) => toast.success(w.completed ? 'Wishlist complete' : 'Wishlist reopened', w.completed ? 'Your Secret Santa will see it’s ready.' : 'You can make changes again.'),
      onError: (e) => toast.error('That didn’t work', describeAuthError(e)),
    })

  return (
    <div className="flex flex-col gap-5">
      {wishlist.editBlockedReason && (
        <Alert tone="info" title="Your wishlist is read-only">
          {wishlist.editBlockedReason}
        </Alert>
      )}

      <Card variant={wishlist.completed ? 'festive' : 'default'}>
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-subheading text-ink">{wishlist.title}</h2>
              {wishlist.completed ? (
                <Badge tone="success">
                  <CheckCircle2 className="size-3" aria-hidden="true" /> Complete
                </Badge>
              ) : (
                <Badge tone="gold">In progress</Badge>
              )}
              <Badge tone="neutral">{wishlist.visibility === 'SANTA_ONLY' ? 'Secret Santa only' : 'Santa + organizers'}</Badge>
            </div>
            <ProgressBar className="mt-3" value={wishlist.items.length} max={wishlist.maxItems} label={`${wishlist.items.length} of ${wishlist.maxItems} items`} size="sm" />
          </div>
          <div className="flex flex-wrap gap-2">
            {editable && (
              <Button variant="ghost" onClick={() => setEditingDetails(true)}>
                Edit details
              </Button>
            )}
            {wishlist.editable || wishlist.completed ? (
              <Button
                variant={wishlist.completed ? 'secondary' : 'primary'}
                leftIcon={wishlist.completed ? <RotateCcw aria-hidden="true" /> : <CheckCircle2 aria-hidden="true" />}
                isLoading={complete.isPending}
                disabled={!wishlist.completed && wishlist.items.length === 0}
                onClick={toggleComplete}
              >
                {wishlist.completed ? 'Reopen to edit' : 'Mark complete'}
              </Button>
            ) : null}
          </div>
        </div>
      </Card>

      {editingDetails && <DetailsForm eventId={eventId} wishlist={wishlist} onDone={() => setEditingDetails(false)} />}

      <div className="flex items-center justify-between gap-3">
        <h2 className="text-heading text-ink">Items</h2>
        {editable && (
          <Button leftIcon={<Plus aria-hidden="true" />} disabled={wishlist.items.length >= wishlist.maxItems} onClick={() => setDialog({ item: null })}>
            Add item
          </Button>
        )}
      </div>

      {wishlist.items.length === 0 ? (
        <EmptyState icon={<Gift aria-hidden="true" />} title="No items yet" description="Add a few ideas — big or small — with links if you have them." />
      ) : (
        <ul className={reorder.isPending ? 'flex flex-col gap-3 opacity-70' : 'flex flex-col gap-3'} aria-busy={reorder.isPending || undefined}>
          {wishlist.items.map((item, index) => (
            <li key={item.id}>
              <WishlistItemCard
                item={item}
                onEdit={editable ? () => setDialog({ item }) : undefined}
                onDelete={editable ? () => setDeleting(item) : undefined}
                onMove={editable && wishlist.items.length > 1 ? (d) => move(index, d) : undefined}
                canMoveUp={index > 0 && !reorder.isPending}
                canMoveDown={index < wishlist.items.length - 1 && !reorder.isPending}
              />
            </li>
          ))}
        </ul>
      )}

      <ItemDialog
        open={!!dialog}
        onClose={() => {
          setDialog(null)
          add.reset()
          update.reset()
        }}
        item={dialog?.item ?? null}
        defaultCurrency={defaultCurrency}
        isPending={saving.isPending}
        error={saving.error}
        onSubmit={(input) => {
          const done = { onSuccess: () => { setDialog(null); toast.success(dialog?.item ? 'Item saved' : 'Item added') } }
          if (dialog?.item) update.mutate({ itemId: dialog.item.id, input }, done)
          else add.mutate(input, done)
        }}
      />

      <ConfirmDialog
        open={!!deleting}
        onClose={() => !remove.isPending && setDeleting(null)}
        isPending={remove.isPending}
        tone="danger"
        title={`Delete “${deleting?.productName ?? ''}”?`}
        description="It disappears from your wishlist."
        confirmLabel="Delete"
        onConfirm={() =>
          deleting &&
          remove.mutate(deleting.id, {
            onSuccess: () => setDeleting(null),
            onError: (e) => {
              setDeleting(null)
              toast.error('That didn’t work', describeAuthError(e))
            },
          })
        }
      />
    </div>
  )
}
