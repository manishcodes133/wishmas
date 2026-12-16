import { Clock, Mail, Send, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Dialog } from '@/components/overlay/Dialog'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { cn } from '@/lib/cn'
import { describeAuthError } from '@/features/auth/errors'
import { useCurrentEvent } from '@/features/events/useCurrentEvent'
import { CardArt } from './CardArt'
import { CardComposerDialog } from './CardComposerDialog'
import { useCardSettings, useMarkCardRead, useReceivedCards, useRemoveCard, useSentCards } from './hooks'
import type { CardStatus, ReceivedCard, SentCard } from './types'

const when = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' })
const statusTone: Record<CardStatus, 'success' | 'info' | 'neutral'> = { DELIVERED: 'success', SCHEDULED: 'info', CANCELLED: 'neutral' }
const statusLabel: Record<CardStatus, string> = { DELIVERED: 'Delivered', SCHEDULED: 'Scheduled', CANCELLED: 'Cancelled' }

/** Greeting card gallery: cards received (opened full size) and sent (with scheduled ones cancellable). */
export function CardsPage() {
  const event = useCurrentEvent()
  const settings = useCardSettings(event.id)
  const [view, setView] = useState<'received' | 'sent'>('received')
  const [composing, setComposing] = useState(false)
  const enabled = settings.data?.enabled ?? false

  if (settings.isPending) return <SkeletonList rows={3} />
  if (settings.isError) return <ErrorState title="We couldn’t load greeting cards" error={settings.error} onRetry={() => void settings.refetch()} />
  if (!enabled) {
    return (
      <EmptyState
        icon={<Mail aria-hidden="true" />}
        title="Greeting cards are switched off"
        description={event.permissions.isOrganizer ? 'Switch them on under Games → Set up activities.' : 'The organizers haven’t switched on greeting cards for this event.'}
      />
    )
  }

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div role="group" aria-label="Cards" className="flex gap-2">
          {(['received', 'sent'] as const).map((v) => (
            <button
              key={v}
              type="button"
              aria-pressed={view === v}
              onClick={() => setView(v)}
              className={cn(
                'rounded-full border px-4 py-1.5 text-label transition-colors',
                view === v ? 'border-primary bg-primary-soft text-primary-ink' : 'border-border text-ink-muted hover:bg-surface-muted',
              )}
            >
              {v === 'received' ? 'Received' : 'Sent'}
            </button>
          ))}
        </div>
        {settings.data.canSend && (
          <Button leftIcon={<Send aria-hidden="true" />} onClick={() => setComposing(true)}>
            Send a card
          </Button>
        )}
      </div>
      {settings.data.readOnlyReason && (
        <Alert tone="info" title="Cards are paused">
          {settings.data.readOnlyReason}
        </Alert>
      )}
      {view === 'received' ? <Received eventId={event.id} /> : <Sent eventId={event.id} />}
      <CardComposerDialog eventId={event.id} settings={settings.data} open={composing} onClose={() => setComposing(false)} />
    </div>
  )
}

function Received({ eventId }: { eventId: string }) {
  const cards = useReceivedCards(eventId, true)
  const read = useMarkCardRead(eventId)
  const remove = useRemoveCard(eventId)
  const toast = useToast()
  const [open, setOpen] = useState<ReceivedCard | null>(null)
  const [removing, setRemoving] = useState<ReceivedCard | null>(null)

  if (cards.isPending) return <SkeletonList rows={2} />
  if (cards.isError) return <ErrorState title="We couldn’t load your cards" error={cards.error} onRetry={() => void cards.refetch()} />
  if (cards.data.length === 0) {
    return <EmptyState icon={<Mail aria-hidden="true" />} title="No cards yet" description="Cards other participants send you will appear here." />
  }
  const from = (c: ReceivedCard) => (c.from ? c.from.displayName : 'a secret well-wisher')

  return (
    <>
      <ul className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
        {cards.data.map((c) => (
          <li key={c.id} className="flex flex-col gap-2">
            <button
              type="button"
              className="relative rounded-card text-left focus-visible:outline-2 focus-visible:outline-focus"
              aria-label={`Open card from ${from(c)}`}
              onClick={() => {
                setOpen(c)
                if (!c.read) read.mutate(c.id)
              }}
            >
              <CardArt template={c.template} message={c.message} compact />
              {!c.read && (
                <Badge tone="gold" className="absolute left-2 top-2">
                  New
                </Badge>
              )}
            </button>
            <p className="text-helper text-ink-muted">
              From {from(c)} · {when.format(new Date(c.deliveredAt))}
            </p>
          </li>
        ))}
      </ul>
      <Dialog
        open={!!open}
        onClose={() => setOpen(null)}
        title={open ? `A card from ${from(open)}` : ''}
        footer={
          <>
            <Button
              variant="ghost"
              leftIcon={<Trash2 aria-hidden="true" />}
              onClick={() => {
                setRemoving(open)
                setOpen(null)
              }}
            >
              Remove
            </Button>
            <Button onClick={() => setOpen(null)}>Close</Button>
          </>
        }
      >
        {open && <CardArt template={open.template} message={open.message} signature={from(open)} />}
      </Dialog>
      <ConfirmDialog
        open={!!removing}
        onClose={() => setRemoving(null)}
        title="Remove this card?"
        description="It disappears from your cards. The sender isn’t told."
        confirmLabel="Remove"
        tone="danger"
        isPending={remove.isPending}
        onConfirm={() =>
          removing &&
          remove.mutate(removing.id, {
            onSuccess: () => setRemoving(null),
            onError: (e) => toast.error('Couldn’t remove the card', describeAuthError(e)),
          })
        }
      />
    </>
  )
}

function Sent({ eventId }: { eventId: string }) {
  const cards = useSentCards(eventId, true)
  const remove = useRemoveCard(eventId)
  const toast = useToast()
  const [cancelling, setCancelling] = useState<SentCard | null>(null)

  if (cards.isPending) return <SkeletonList rows={2} />
  if (cards.isError) return <ErrorState title="We couldn’t load your sent cards" error={cards.error} onRetry={() => void cards.refetch()} />
  if (cards.data.length === 0) {
    return <EmptyState icon={<Send aria-hidden="true" />} title="You haven’t sent any cards" description="Send one to brighten someone’s day." />
  }
  return (
    <>
      <ul className="flex flex-col gap-3">
        {cards.data.map((c) => (
          <li key={c.id}>
            <Card padding="sm" className="flex items-center gap-4">
              <CardArt template={c.template} message={c.message} compact className="w-20 shrink-0" />
              <div className="min-w-0 flex-1">
                <p className="text-label text-ink">
                  To {c.to.displayName}
                  {c.anonymous && <span className="text-ink-subtle"> · anonymous</span>}
                </p>
                <p className="line-clamp-2 text-helper text-ink-muted">{c.message}</p>
                <p className="mt-1 inline-flex items-center gap-1 text-caption text-ink-subtle">
                  <Clock className="size-3.5" aria-hidden="true" />
                  {c.status === 'DELIVERED' && c.deliveredAt ? `Delivered ${when.format(new Date(c.deliveredAt))}` : `For ${when.format(new Date(c.deliverAt))}`}
                </p>
              </div>
              <div className="flex flex-col items-end gap-2">
                <Badge tone={statusTone[c.status]}>{statusLabel[c.status]}</Badge>
                {c.status === 'SCHEDULED' && (
                  <Button size="sm" variant="ghost" onClick={() => setCancelling(c)}>
                    Cancel
                  </Button>
                )}
              </div>
            </Card>
          </li>
        ))}
      </ul>
      <ConfirmDialog
        open={!!cancelling}
        onClose={() => setCancelling(null)}
        title="Cancel this card?"
        description="It won’t be delivered."
        confirmLabel="Cancel card"
        cancelLabel="Keep it"
        tone="danger"
        isPending={remove.isPending}
        onConfirm={() =>
          cancelling &&
          remove.mutate(cancelling.id, {
            onSuccess: () => {
              setCancelling(null)
              toast.success('Card cancelled')
            },
            onError: (e) => toast.error('Couldn’t cancel the card', describeAuthError(e)),
          })
        }
      />
    </>
  )
}
