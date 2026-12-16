import { CheckCircle2, CircleAlert } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { CopyLink, LINK_WARNING } from './CopyLink'
import { useCreateInvitations } from './hooks'
import { inviteSchema, MAX_RECIPIENTS, parseEmails, type InviteValues } from './emails'
import type { InvitationBatch, InviteRole } from './types'

type Step = 'compose' | 'review' | 'result'

/**
 * Invite people: compose, review the recipients, send, then see a per-person result. Validation
 * here is for speed only; the server validates again and reports each address individually.
 */
export function InviteDialog({
  open,
  onClose,
  organizationId,
  organizationName,
  canInviteAdmins,
}: {
  open: boolean
  onClose: () => void
  organizationId: string
  organizationName: string
  canInviteAdmins: boolean
}) {
  const [step, setStep] = useState<Step>('compose')
  const [batch, setBatch] = useState<InvitationBatch | null>(null)
  const create = useCreateInvitations(organizationId)
  const form = useZodForm(inviteSchema, { defaultValues: { emailsText: '', role: 'MEMBER', delivery: 'EMAIL', message: '' } })

  const values = form.watch()
  const parsed = parseEmails(values.emailsText ?? '')

  const close = () => {
    if (create.isPending) return
    onClose()
    // Reset after the closing animation so the dialog never flashes its old content.
    window.setTimeout(() => {
      form.reset()
      create.reset()
      setBatch(null)
      setStep('compose')
    }, 250)
  }

  const review = async () => {
    if (await form.trigger()) setStep('review')
  }

  const send = (data: InviteValues) => {
    create.mutate(
      {
        emails: parseEmails(data.emailsText).valid,
        role: data.role as InviteRole,
        message: data.message || undefined,
        sendEmail: data.delivery === 'EMAIL',
      },
      {
        onSuccess: (result) => {
          setBatch(result)
          setStep('result')
        },
        onError: (error) => {
          if (error instanceof ApiClientError && applyServerFieldErrors(form, error)) setStep('compose')
        },
      },
    )
  }

  const { errors } = form.formState
  const linkMode = values.delivery === 'LINK'
  const roleOptions = [
    { value: 'MEMBER', label: 'Member: can see the organization' },
    ...(canInviteAdmins ? [{ value: 'ADMIN', label: 'Admin: can also edit details and manage members' }] : []),
  ]

  return (
    <Dialog
      open={open}
      onClose={close}
      size="md"
      dismissible={!create.isPending}
      title={step === 'result' ? 'Invitations' : `Invite people to ${organizationName}`}
      description={
        step === 'compose'
          ? `Up to ${MAX_RECIPIENTS} people at a time. Each invitation works once and expires (after 7 days by default).`
          : step === 'review'
            ? 'Check the recipients before anything is sent.'
            : undefined
      }
      footer={
        step === 'compose' ? (
          <>
            <Button variant="outline" onClick={close}>
              Cancel
            </Button>
            <Button onClick={() => void review()}>Review</Button>
          </>
        ) : step === 'review' ? (
          <>
            <Button variant="outline" onClick={() => setStep('compose')} disabled={create.isPending}>
              Back
            </Button>
            <Button isLoading={create.isPending} onClick={form.handleSubmit(send)}>
              {linkMode ? 'Create links' : `Send ${parsed.valid.length === 1 ? 'invitation' : `${parsed.valid.length} invitations`}`}
            </Button>
          </>
        ) : (
          <Button onClick={close}>Done</Button>
        )
      }
    >
      {step === 'compose' && (
        <form noValidate onSubmit={(event) => event.preventDefault()} className="flex flex-col gap-4">
          <TextareaField
            label="Email addresses"
            rows={3}
            data-autofocus
            hint="Separate several addresses with commas, spaces or new lines."
            error={errors.emailsText?.message}
            {...form.register('emailsText')}
          />
          {parsed.valid.length > 0 && !errors.emailsText && (
            <p className="-mt-2 text-body-sm text-ink-muted">
              {parsed.valid.length} {parsed.valid.length === 1 ? 'person' : 'people'}
              {parsed.duplicates > 0 && ` (${parsed.duplicates} repeated ${parsed.duplicates === 1 ? 'address' : 'addresses'} ignored)`}
            </p>
          )}
          <SelectField label="Role" options={roleOptions} error={errors.role?.message} {...form.register('role')} />
          <SelectField
            label="How should they receive it?"
            options={[
              { value: 'EMAIL', label: 'Send an email invitation' },
              { value: 'LINK', label: 'Don’t email: give me a link to share' },
            ]}
            {...form.register('delivery')}
          />
          <TextareaField label="Personal message" optional rows={2} hint="Shown in the email." error={errors.message?.message} {...form.register('message')} />
        </form>
      )}

      {step === 'review' && (
        <div className="flex flex-col gap-4">
          {create.isError && !(create.error instanceof ApiClientError && create.error.fieldErrors.length > 0) && (
            <Alert tone="danger" title="We couldn’t send the invitations">
              {describeAuthError(create.error)}
            </Alert>
          )}
          <ul aria-label="Recipients" className="max-h-56 divide-y divide-border overflow-y-auto rounded-control border border-border">
            {parsed.valid.map((email) => (
              <li key={email} className="px-3 py-2 text-body-sm text-ink">
                {email}
              </li>
            ))}
          </ul>
          <p className="text-body-sm text-ink-muted">
            They will join as <strong className="text-ink">{values.role === 'ADMIN' ? 'admins' : 'members'}</strong>.{' '}
            {linkMode ? 'No email is sent; you get a link for each person.' : 'We email each person a link that only works for their address.'}
          </p>
        </div>
      )}

      {step === 'result' && batch && (
        <div className="flex flex-col gap-4">
          <Alert tone={batch.failed === 0 ? 'success' : batch.created === 0 ? 'danger' : 'warning'} title={summary(batch)}>
            {batch.failed > 0 && 'See what happened with each address below.'}
          </Alert>
          <ul aria-label="Results" className="flex flex-col gap-3">
            {batch.results.map((result) => (
              <li key={result.email} className="rounded-control border border-border p-3">
                <div className="flex items-start gap-2">
                  {result.outcome === 'CREATED' ? (
                    <CheckCircle2 className="mt-0.5 size-4 shrink-0 text-success" aria-hidden="true" />
                  ) : (
                    <CircleAlert className="mt-0.5 size-4 shrink-0 text-danger" aria-hidden="true" />
                  )}
                  <div className="min-w-0 flex-1">
                    <p className="break-all text-body-sm font-medium text-ink">{result.email}</p>
                    <p className="text-body-sm text-ink-muted">
                      {result.outcome === 'CREATED'
                        ? result.inviteLink
                          ? 'Link created. Copy it now: it is not shown again.'
                          : 'Invitation queued for sending.'
                        : (result.message ?? 'Not invited.')}
                    </p>
                  </div>
                </div>
                {result.inviteLink && (
                  <div className="mt-3">
                    <CopyLink link={result.inviteLink} label={`Invitation link for ${result.email}`} />
                  </div>
                )}
              </li>
            ))}
          </ul>
          {batch.results.some((r) => r.inviteLink) && <p className="text-body-sm text-ink-muted">{LINK_WARNING}</p>}
        </div>
      )}
    </Dialog>
  )
}

function summary(batch: InvitationBatch): string {
  const total = batch.results.length
  if (batch.failed === 0) return total === 1 ? 'Invitation created' : `All ${total} invitations created`
  if (batch.created === 0) return total === 1 ? 'Invitation not created' : 'No invitations were created'
  return `${batch.created} of ${total} invitations created`
}
