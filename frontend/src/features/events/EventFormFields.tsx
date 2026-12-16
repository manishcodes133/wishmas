import { Lock } from 'lucide-react'
import type { ReactNode } from 'react'
import { Checkbox } from '@/components/forms/Checkbox'
import { DateTimeField } from '@/components/forms/DateTimeField'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { currencyOptions, timeZoneOptions, typeDescriptions, typeOptions } from './labels'
import type { EventValues, StepId } from './schema'
import type { EventForm } from './useEventForm'

const LOCKED_HINT = 'Locked at this stage of the event'

function Group({ title, description, children }: { title: string; description?: ReactNode; children: ReactNode }) {
  return (
    <fieldset className="flex flex-col gap-4">
      <legend className="mb-1 text-subheading text-ink">{title}</legend>
      {description && <p className="-mt-2 text-body-sm text-ink-muted">{description}</p>}
      {children}
    </fieldset>
  )
}

/**
 * The fields of one part of the event form. Used one step at a time by the creation wizard and all
 * together by the settings page. `locked` greys out what the server will not change in the current
 * status; the server enforces the same rule.
 */
export function EventFormFields({ form, step, locked = new Set() }: { form: EventForm; step: StepId; locked?: Set<keyof EventValues> }) {
  const { register, watch, formState } = form
  const errors = formState.errors
  const is = (field: keyof EventValues) => locked.has(field)
  const lockHint = (field: keyof EventValues, hint?: ReactNode) =>
    is(field) ? (
      <span className="inline-flex items-center gap-1">
        <Lock className="size-3" aria-hidden="true" />
        {LOCKED_HINT}
      </span>
    ) : (
      hint
    )

  const timeZone = watch('timeZone')
  const zoneNote = <>Times are in {timeZone.replaceAll('_', ' ')}.</>

  if (step === 'basics') {
    const type = watch('eventType')
    return (
      <Group title="Basic information">
        <TextField label="Event name" required maxLength={120} placeholder="e.g. Office Secret Santa 2026" error={errors.name?.message} {...register('name')} />
        <SelectField
          label="Event type"
          required
          options={typeOptions}
          disabled={is('eventType')}
          hint={lockHint('eventType', typeDescriptions[type])}
          error={errors.eventType?.message}
          {...register('eventType')}
        />
        <TextareaField label="Description" optional rows={4} maxLength={2000} error={errors.description?.message} {...register('description')} />
        <TextField
          label="Cover image link"
          optional
          type="url"
          inputMode="url"
          placeholder="https://"
          hint="A picture shown on the event card. Must be an https:// link."
          error={errors.coverImageUrl?.message}
          {...register('coverImageUrl')}
        />
        <TextareaField
          label="Message for participants"
          optional
          rows={3}
          maxLength={1000}
          hint="A welcome note, dress code or anything else people should know."
          error={errors.customMessage?.message}
          {...register('customMessage')}
        />
      </Group>
    )
  }

  if (step === 'budget') {
    const hasBudget = watch('hasBudgetLimit')
    return (
      <Group title="Gift budget" description="A clear budget keeps gifts fair and takes the guesswork out of shopping.">
        <Checkbox
          label="Set a budget for gifts"
          description="Participants see the range when they shop."
          disabled={is('hasBudgetLimit')}
          {...register('hasBudgetLimit')}
        />
        {hasBudget && (
          <div className="grid gap-4 sm:grid-cols-3">
            <SelectField
              label="Currency"
              required
              options={currencyOptions}
              disabled={is('currency')}
              error={errors.currency?.message}
              {...register('currency')}
            />
            <TextField
              label="Minimum"
              optional
              inputMode="decimal"
              placeholder="0"
              disabled={is('minimumBudget')}
              error={errors.minimumBudget?.message}
              {...register('minimumBudget')}
            />
            <TextField
              label="Maximum"
              required
              inputMode="decimal"
              placeholder="25"
              disabled={is('maximumBudget')}
              hint={lockHint('maximumBudget')}
              error={errors.maximumBudget?.message}
              {...register('maximumBudget')}
            />
          </div>
        )}
      </Group>
    )
  }

  if (step === 'registration') {
    const opens = watch('registrationOpensAt')
    return (
      <Group title="Registration" description={zoneNote}>
        <div className="grid gap-4 sm:grid-cols-2">
          <DateTimeField
            mode="datetime"
            label="Registration opens"
            disabled={is('registrationOpensAt')}
            hint={lockHint('registrationOpensAt', 'Needed before publishing')}
            error={errors.registrationOpensAt?.message}
            {...register('registrationOpensAt')}
          />
          <DateTimeField
            mode="datetime"
            label="Registration closes"
            min={opens || undefined}
            disabled={is('registrationClosesAt')}
            hint={lockHint('registrationClosesAt', 'Needed before publishing')}
            error={errors.registrationClosesAt?.message}
            {...register('registrationClosesAt')}
          />
          <TextField
            label="Participant limit"
            optional
            inputMode="numeric"
            placeholder="No limit"
            disabled={is('participantLimit')}
            error={errors.participantLimit?.message}
            {...register('participantLimit')}
          />
          <TextField
            label="Minimum participants"
            required
            inputMode="numeric"
            hint={lockHint('minimumParticipants', 'Secret Santa needs at least 2 people; 3 or more keeps it a surprise.')}
            disabled={is('minimumParticipants')}
            error={errors.minimumParticipants?.message}
            {...register('minimumParticipants')}
          />
        </div>
        <div className="grid gap-1 sm:grid-cols-2">
          <Checkbox label="Members can sign up themselves" disabled={is('allowSelfRegistration')} {...register('allowSelfRegistration')} />
          <Checkbox label="Organizers approve each sign-up" disabled={is('requireOrganizerApproval')} {...register('requireOrganizerApproval')} />
          <Checkbox label="Allow late registration" description="After registration closes, until matching." disabled={is('allowLateRegistration')} {...register('allowLateRegistration')} />
          <Checkbox label="Members may withdraw" description="Before matching." disabled={is('allowMemberWithdrawal')} {...register('allowMemberWithdrawal')} />
        </div>
      </Group>
    )
  }

  const closes = watch('registrationClosesAt')
  const matching = watch('matchingScheduledAt')
  const deadline = watch('giftPurchaseDeadline')
  const exchange = watch('giftExchangeAt')
  return (
    <Group title="Schedule" description="All dates and times use the event’s time zone, whoever is looking at them.">
      <SelectField
        label="Time zone"
        required
        options={timeZoneOptions(timeZone)}
        disabled={is('timeZone')}
        hint={lockHint('timeZone')}
        error={errors.timeZone?.message}
        {...register('timeZone')}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <DateTimeField
          mode="datetime"
          label="Secret Santa matching"
          optional
          min={closes || undefined}
          disabled={is('matchingScheduledAt')}
          hint={lockHint('matchingScheduledAt', 'Planned date. Matching itself arrives in a later release.')}
          error={errors.matchingScheduledAt?.message}
          {...register('matchingScheduledAt')}
        />
        <DateTimeField
          mode="datetime"
          label="Buy gifts by"
          optional
          min={matching || closes || undefined}
          max={exchange || undefined}
          disabled={is('giftPurchaseDeadline')}
          error={errors.giftPurchaseDeadline?.message}
          {...register('giftPurchaseDeadline')}
        />
        <DateTimeField
          mode="datetime"
          label="Gift exchange"
          min={deadline || matching || closes || undefined}
          disabled={is('giftExchangeAt')}
          hint={lockHint('giftExchangeAt', 'Needed before publishing')}
          error={errors.giftExchangeAt?.message}
          {...register('giftExchangeAt')}
        />
        <DateTimeField
          mode="datetime"
          label="Reveal"
          optional
          min={exchange || undefined}
          disabled={is('revealScheduledAt')}
          hint={lockHint('revealScheduledAt', 'When everyone finds out who their Secret Santa was.')}
          error={errors.revealScheduledAt?.message}
          {...register('revealScheduledAt')}
        />
      </div>
      <div className="grid gap-1 sm:grid-cols-2">
        <Checkbox label="Wishlist required to join" disabled={is('requireWishlist')} {...register('requireWishlist')} />
        <Checkbox label="Anonymous chat between giver and receiver" disabled={is('allowAnonymousChat')} {...register('allowAnonymousChat')} />
        <Checkbox
          label="Wishlists can change after matching"
          disabled={is('allowWishlistUpdatesAfterMatching')}
          {...register('allowWishlistUpdatesAfterMatching')}
        />
        <Checkbox
          label="Christmas Wall"
          description="A shared feed for posts, photos and announcements."
          disabled={is('wallEnabled')}
          {...register('wallEnabled')}
        />
        <Checkbox
          label="Anonymous wall posts and comments"
          description="Names are hidden from everyone, organizers included."
          disabled={is('allowAnonymousWallPosts')}
          {...register('allowAnonymousWallPosts')}
        />
      </div>
    </Group>
  )
}
