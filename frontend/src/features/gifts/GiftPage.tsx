import { Gift as GiftIcon, ListChecks, PackageCheck, Wallet } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Stepper } from '@/components/feedback/Progress'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { currencyOptions, formatInZone } from '@/features/events/labels'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { formatPrice } from '@/features/wishlists/labels'
import { isSafeLink } from '@/features/wishlists/schema'
import { ApiClientError } from '@/services/apiClient'
import { GiftSelectionDialog } from './GiftSelectionDialog'
import { useConfirmReceived, useIncomingGift, useMyGift, useSaveGift, useSetGiftStatus } from './hooks'
import { budgetMessages, budgetRange, giftStatuses, giftStatusLabels, giftSteps, stageLabels } from './labels'
import type { GiftInput, GiftStatus, MyGift } from './types'

/** My gift preparation (as Santa) and the progress of the gift coming to me. */
export function GiftPage() {
  const event = useCurrentEvent()
  const mine = useMyGift(event.id)

  if (mine.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <Skeleton className="h-28 w-full" />
        <Skeleton className="h-72 w-full" />
      </div>
    )
  }
  if (mine.isError) {
    return <ErrorState title="We couldn’t load your gift" error={mine.error} onRetry={() => void mine.refetch()} />
  }
  if (!mine.data.participating) {
    return <EmptyState title="You’re not taking part" description="Gift tracking is for confirmed participants." />
  }

  return (
    <div className="flex flex-col gap-6">
      {mine.data.matched ? (
        <GiftPreparation data={mine.data} />
      ) : (
        <EmptyState title="Not matched yet" description="Once the organizers run the matching you can plan the gift for your recipient here." />
      )}
      <IncomingGiftCard />
    </div>
  )
}

function emptyInput(data: MyGift): GiftInput {
  const g = data.gift
  return {
    wishlistItemId: g?.wishlistItemId ?? null,
    name: g?.name ?? null,
    description: g?.description ?? null,
    estimatedPrice: g?.estimatedPrice ?? null,
    currency: g?.currency ?? data.budget.currency,
    productUrl: g?.productUrl ?? null,
    privateNotes: g?.privateNotes ?? null,
  }
}

function GiftPreparation({ data }: { data: MyGift }) {
  const event = useCurrentEvent()
  const toast = useToast()
  const save = useSaveGift(event.id)
  const setStatus = useSetGiftStatus(event.id)
  const [form, setForm] = useState<GiftInput>(() => emptyInput(data))
  const [priceText, setPriceText] = useState(data.gift?.estimatedPrice?.toString() ?? '')
  const [choosing, setChoosing] = useState(false)
  const status: GiftStatus = data.gift?.status ?? 'NOT_STARTED'
  const range = budgetRange(data.budget)
  const budgetMessage = budgetMessages[data.budgetCheck]
  const fieldError = (field: string) =>
    save.error instanceof ApiClientError ? save.error.fieldErrors.find((e) => e.field === field)?.message : undefined
  const chosenItem = data.recipientWishlist?.items.find((i) => i.id === form.wishlistItemId) ?? null
  const set = (patch: Partial<GiftInput>) => setForm((f) => ({ ...f, ...patch }))

  const submit = () => {
    const price = priceText.trim() === '' ? null : Number(priceText.replace(',', '.'))
    if (price !== null && (!Number.isFinite(price) || price < 0)) {
      toast.error('Enter a valid price')
      return
    }
    save.mutate(
      { ...form, estimatedPrice: price, currency: price === null ? null : form.currency },
      {
        onSuccess: (next) => {
          setForm(emptyInput(next))
          setPriceText(next.gift?.estimatedPrice?.toString() ?? '')
          toast.success('Gift saved')
        },
      },
    )
  }

  const nextStatuses = giftStatuses.filter((s) => s !== status && s !== 'NOT_STARTED')

  return (
    <>
      <Card>
        <CardHeader
          icon={<GiftIcon aria-hidden="true" />}
          title={`Your gift for ${data.recipientName}`}
          description="Only you can see this. Your recipient and the organizers never see what you’re giving."
        />
        <Stepper steps={giftSteps} currentIndex={giftStatuses.indexOf(status)} />
        {data.readOnlyReason && (
          <Alert tone="info" className="mt-4">
            {data.readOnlyReason}
          </Alert>
        )}
        {data.editable && (
          <div className="mt-5 flex flex-wrap items-end gap-2 border-t border-border pt-4">
            <SelectField
              label="Update progress"
              containerClassName="min-w-56"
              placeholder="Choose a status"
              value=""
              options={nextStatuses.map((s) => ({
                value: s,
                label: giftStatusLabels[s],
                disabled: (s !== 'PLANNING' && !data.gift?.name) || (s === 'EXCHANGED' && !data.canMarkExchanged),
              }))}
              onChange={(e) =>
                e.target.value &&
                setStatus.mutate(e.target.value as GiftStatus, {
                  onSuccess: (next) => toast.success(`Marked as ${giftStatusLabels[next.gift?.status ?? 'NOT_STARTED'].toLowerCase()}`),
                  onError: (err) => toast.error(describeAuthError(err)),
                })
              }
              disabled={setStatus.isPending}
            />
            {!data.gift?.name && <p className="text-helper text-ink-muted">Choose and save a gift to move past “Planning”.</p>}
            {!data.canMarkExchanged && data.exchangeAt && (
              <p className="text-helper text-ink-muted">“Exchanged” is available from {formatInZone(data.exchangeAt, event.timeZone)}.</p>
            )}
          </div>
        )}
      </Card>

      <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
        <Card>
          <CardHeader icon={<ListChecks aria-hidden="true" />} title="Gift details" />
          {save.isError && !(save.error instanceof ApiClientError && save.error.fieldErrors.length > 0) && (
            <Alert tone="danger" className="mb-3" title="The gift wasn’t saved">
              {describeAuthError(save.error)}
            </Alert>
          )}
          <fieldset disabled={!data.editable || save.isPending} className="flex flex-col gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Button variant="outline" size="sm" onClick={() => setChoosing(true)}>
                Choose from their wishlist
              </Button>
              {chosenItem ? (
                <Badge tone="gold">From wishlist: {chosenItem.productName}</Badge>
              ) : form.wishlistItemId ? (
                <Badge>Wishlist item no longer listed</Badge>
              ) : (
                <span className="text-helper text-ink-muted">or describe a custom gift below</span>
              )}
              {form.wishlistItemId && (
                <Button size="sm" variant="ghost" onClick={() => set({ wishlistItemId: null })}>
                  Make it custom
                </Button>
              )}
            </div>
            <TextField label="Gift" maxLength={150} value={form.name ?? ''} onChange={(e) => set({ name: e.target.value })} error={fieldError('name')} />
            <TextareaField
              label="Description"
              optional
              rows={3}
              maxLength={1000}
              value={form.description ?? ''}
              onChange={(e) => set({ description: e.target.value })}
              error={fieldError('description')}
            />
            <div className="grid gap-3 sm:grid-cols-2">
              <TextField
                label="Estimated price"
                optional
                inputMode="decimal"
                value={priceText}
                onChange={(e) => setPriceText(e.target.value)}
                error={fieldError('estimatedPrice')}
              />
              <SelectField
                label="Currency"
                options={currencyOptions}
                value={form.currency ?? ''}
                placeholder="Choose"
                onChange={(e) => set({ currency: e.target.value || null })}
                error={fieldError('currency')}
              />
            </div>
            <TextField
              label="Product link"
              optional
              type="url"
              maxLength={2000}
              value={form.productUrl ?? ''}
              onChange={(e) => set({ productUrl: e.target.value })}
              error={fieldError('productUrl')}
              hint={form.productUrl && isSafeLink(form.productUrl) ? undefined : 'A reference for yourself. Wishmas never buys anything.'}
            />
            <TextareaField
              label="Private notes"
              optional
              rows={3}
              maxLength={1000}
              showCount
              value={form.privateNotes ?? ''}
              onChange={(e) => set({ privateNotes: e.target.value })}
              hint="Only you can see these — order numbers, wrapping ideas, reminders."
              error={fieldError('privateNotes')}
            />
            {data.editable && (
              <div className="flex justify-end">
                <Button isLoading={save.isPending} onClick={submit}>
                  Save gift
                </Button>
              </div>
            )}
          </fieldset>
        </Card>

        <Card>
          <CardHeader icon={<Wallet aria-hidden="true" />} title="Budget" />
          <dl className="flex flex-col gap-3 text-body-sm">
            <div>
              <dt className="text-ink-muted">Event budget</dt>
              <dd className="font-semibold text-ink">{range ?? 'No budget limit'}</dd>
            </div>
            <div>
              <dt className="text-ink-muted">Your estimate</dt>
              <dd className="font-semibold text-ink">{formatPrice(data.gift?.estimatedPrice ?? null, data.gift?.currency ?? null) ?? 'Not set'}</dd>
            </div>
            {data.purchaseDeadline && (
              <div>
                <dt className="text-ink-muted">Buy by</dt>
                <dd className="text-ink">{formatInZone(data.purchaseDeadline, event.timeZone)}</dd>
              </div>
            )}
            {data.exchangeAt && (
              <div>
                <dt className="text-ink-muted">Gift exchange</dt>
                <dd className="text-ink">{formatInZone(data.exchangeAt, event.timeZone)}</dd>
              </div>
            )}
          </dl>
          {budgetMessage && (
            <Alert tone={budgetMessage.tone} className="mt-4">
              {budgetMessage.text}
            </Alert>
          )}
          {data.gift?.receivedConfirmedAt && (
            <Alert tone="success" className="mt-4" title="Received!">
              Your recipient confirmed they got their gift.
            </Alert>
          )}
        </Card>
      </div>

      <GiftSelectionDialog
        open={choosing}
        onClose={() => setChoosing(false)}
        wishlist={data.recipientWishlist}
        recipientName={data.recipientName ?? 'your recipient'}
        selectedId={form.wishlistItemId}
        onSelect={(item) => {
          set({
            wishlistItemId: item.id,
            name: item.productName,
            description: item.description,
            productUrl: item.productUrl,
            currency: item.currency ?? form.currency,
          })
          setPriceText(item.estimatedPrice?.toString() ?? '')
        }}
      />
    </>
  )
}

function IncomingGiftCard() {
  const event = useCurrentEvent()
  const toast = useToast()
  const { data, isPending, isError, error, refetch } = useIncomingGift(event.id)
  const confirm = useConfirmReceived(event.id)

  if (isPending) return <Skeleton className="h-28 w-full" />
  if (isError) return <ErrorState title="We couldn’t load your incoming gift" error={error} onRetry={() => void refetch()} />
  if (data.stage === 'NOT_MATCHED') return null
  const label = stageLabels[data.stage]

  return (
    <Card>
      <CardHeader icon={<PackageCheck aria-hidden="true" />} title="Your incoming gift" description="Progress only — what it is stays a surprise until the reveal." />
      <p className="text-label font-semibold text-ink">{label.title}</p>
      <p className="text-body-sm text-ink-muted">{label.description}</p>
      {data.revealed && data.giftName && (
        <p className="mt-3 text-body-sm text-ink">
          It was: <strong className="font-semibold">{data.giftName}</strong>
          {data.giftDescription && <span className="block text-ink-muted">{data.giftDescription}</span>}
        </p>
      )}
      {data.exchangeAt && !data.revealed && <p className="mt-2 text-helper text-ink-muted">Exchange: {formatInZone(data.exchangeAt, event.timeZone)}</p>}
      {data.receivedConfirmed ? (
        <Badge tone="success" className="mt-3">
          You confirmed you received it
        </Badge>
      ) : (
        data.canConfirmReceived && (
          <div className="mt-4">
            <Button
              variant="outline"
              isLoading={confirm.isPending}
              onClick={() => confirm.mutate(undefined, { onSuccess: () => toast.success('Thanks! Your Santa will see it arrived.'), onError: (err) => toast.error(describeAuthError(err)) })}
            >
              I received my gift
            </Button>
          </div>
        )
      )}
    </Card>
  )
}
