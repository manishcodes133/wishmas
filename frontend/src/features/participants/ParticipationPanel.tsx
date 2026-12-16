import { CheckCircle2, Clock, Gift, LogOut, PartyPopper, UserPlus, XCircle } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { Skeleton } from '@/components/feedback/Skeleton'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { formatBudget, formatInZone } from '@/features/events/labels'
import type { WishmasEvent } from '@/features/events/types'
import { useCompleteOnboarding, useJoinEvent, useLeaveEvent, useMyParticipation } from './hooks'

/**
 * The signed-in member's place in the event: join, pending, declined, taking part (with onboarding)
 * or withdrawn. Every state and permission comes from the server (`/participants/me`).
 */
export function ParticipationPanel({ event, linkToken, redirectOnJoin = true }: { event: WishmasEvent; linkToken?: string; redirectOnJoin?: boolean }) {
  const navigate = useNavigate()
  const toast = useToast()
  const { data, isPending, isError, error } = useMyParticipation(event.id)
  const join = useJoinEvent(event.id)
  const leave = useLeaveEvent(event.id)
  const onboard = useCompleteOnboarding(event.id)
  const [confirm, setConfirm] = useState<'join' | 'leave' | null>(null)

  if (event.status === 'DRAFT') return null
  if (isPending) return <Skeleton className="h-28 w-full" />
  if (isError) return <Alert tone="danger" title="We couldn’t load your registration">{describeAuthError(error)}</Alert>

  const { participant, eligibility } = data
  const status = participant?.status
  const budget = formatBudget(event.budget)

  const doJoin = () =>
    join.mutate(linkToken, {
      onSuccess: (result) => {
        setConfirm(null)
        const pending = result.participant?.status === 'PENDING_APPROVAL'
        toast.success(pending ? 'Request sent' : 'You’re in!', pending ? 'An organizer will review your registration.' : `Welcome to ${event.name}.`)
        if (redirectOnJoin) void navigate(`/app/events/${event.id}/dashboard`)
      },
      onError: (e) => {
        setConfirm(null)
        toast.error('You couldn’t join', describeAuthError(e))
      },
    })

  const doLeave = () =>
    leave.mutate(undefined, {
      onSuccess: () => {
        setConfirm(null)
        toast.success(status === 'PENDING_APPROVAL' ? 'Request cancelled' : 'You left the event')
      },
      onError: (e) => {
        setConfirm(null)
        toast.error('That didn’t work', describeAuthError(e))
      },
    })

  let icon = <UserPlus aria-hidden="true" />
  let title = 'Join this event'
  let body: React.ReactNode = eligibility.canJoin
    ? eligibility.requiresApproval
      ? 'An organizer approves each registration.'
      : 'Sign up to take part.'
    : eligibility.reason

  if (status === 'APPROVED') {
    icon = <CheckCircle2 aria-hidden="true" />
    title = 'You’re taking part'
    body = event.schedule.giftExchangeAt ? `Gift exchange: ${formatInZone(event.schedule.giftExchangeAt, event.timeZone)}.` : 'The organizers will share the dates.'
  } else if (status === 'PENDING_APPROVAL') {
    icon = <Clock aria-hidden="true" />
    title = 'Waiting for approval'
    body = 'An organizer will review your registration. You can cancel your request while you wait.'
  } else if (status === 'REJECTED') {
    icon = <XCircle aria-hidden="true" />
    title = 'Registration declined'
    body = participant?.decisionReason ? `Reason: ${participant.decisionReason}` : eligibility.reason
  } else if (status === 'REMOVED') {
    icon = <XCircle aria-hidden="true" />
    title = 'You were removed from this event'
    body = participant?.decisionReason ? `Reason: ${participant.decisionReason}` : eligibility.reason
  } else if (status === 'WITHDRAWN') {
    title = 'You left this event'
    body = eligibility.canJoin ? 'Changed your mind? You can join again.' : eligibility.reason
  }

  return (
    <>
      <Card variant={status === 'APPROVED' ? 'festive' : 'default'}>
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
          <span className="flex size-11 shrink-0 items-center justify-center rounded-full bg-primary-soft text-primary [&_svg]:size-5">{icon}</span>
          <div className="min-w-0 flex-1">
            <h2 className="text-subheading text-ink">{title}</h2>
            {body && <p className="mt-0.5 text-body-sm text-ink-muted">{body}</p>}
          </div>
          <div className="flex flex-wrap gap-2">
            {eligibility.canJoin && (
              <Button leftIcon={<UserPlus aria-hidden="true" />} onClick={() => setConfirm('join')}>
                {status === 'WITHDRAWN' ? 'Join again' : 'Join event'}
              </Button>
            )}
            {data.canLeave && (
              <Button variant="ghost" leftIcon={<LogOut aria-hidden="true" />} onClick={() => setConfirm('leave')}>
                {status === 'PENDING_APPROVAL' ? 'Cancel request' : 'Leave event'}
              </Button>
            )}
          </div>
        </div>

        {data.canCompleteOnboarding && (
          <div className="mt-5 rounded-card border border-gold-300 bg-surface p-4">
            <h3 className="flex items-center gap-2 text-label text-ink">
              <PartyPopper className="size-4 text-gold-500" aria-hidden="true" />
              Get ready
            </h3>
            <ul className="mt-2 flex flex-col gap-1 text-body-sm text-ink-muted">
              <li>• Budget: {budget}</li>
              <li>• Buy gifts by: {formatInZone(event.schedule.giftPurchaseDeadline, event.timeZone)}</li>
              <li>• Gift exchange: {formatInZone(event.schedule.giftExchangeAt, event.timeZone)}</li>
              {event.participation.requireWishlist && <li>• This event asks everyone to add a wishlist.</li>}
            </ul>
            <Button
              size="sm"
              className="mt-3"
              leftIcon={<Gift aria-hidden="true" />}
              isLoading={onboard.isPending}
              onClick={() =>
                onboard.mutate(undefined, {
                  onSuccess: () => toast.success('All set', 'You’re ready for the exchange.'),
                  onError: (e) => toast.error('That didn’t work', describeAuthError(e)),
                })
              }
            >
              I’ve read this — I’m ready
            </Button>
          </div>
        )}
      </Card>

      <ConfirmDialog
        open={confirm === 'join'}
        onClose={() => !join.isPending && setConfirm(null)}
        isPending={join.isPending}
        title={`Join ${event.name}?`}
        description={
          <>
            Budget: {budget}. Gift exchange: {formatInZone(event.schedule.giftExchangeAt, event.timeZone)}.
            {eligibility.requiresApproval && ' An organizer will approve your registration.'}
            {!event.registration.allowMemberWithdrawal && ' Once confirmed, you can’t withdraw by yourself.'}
          </>
        }
        confirmLabel={eligibility.requiresApproval ? 'Request to join' : 'Join'}
        onConfirm={doJoin}
      />
      <ConfirmDialog
        open={confirm === 'leave'}
        onClose={() => !leave.isPending && setConfirm(null)}
        isPending={leave.isPending}
        tone="danger"
        title={status === 'PENDING_APPROVAL' ? 'Cancel your request?' : `Leave ${event.name}?`}
        description="Your place is released for someone else. You can join again while registration is open, if there is room."
        confirmLabel={status === 'PENDING_APPROVAL' ? 'Cancel request' : 'Leave'}
        onConfirm={doLeave}
      />
    </>
  )
}
