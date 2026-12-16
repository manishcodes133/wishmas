import { CalendarDays, Globe, Mail, Users } from 'lucide-react'
import { useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useLeaveOrganization, useOrganization } from './hooks'
import { roleLabels, typeLabels, visibilityDescriptions } from './labels'

function Fact({ icon, label, children }: { icon: React.ReactNode; label: string; children: React.ReactNode }) {
  return (
    <div className="flex gap-3">
      <span className="mt-0.5 text-secondary [&_svg]:size-5">{icon}</span>
      <div className="min-w-0">
        <dt className="text-helper text-ink-muted">{label}</dt>
        <dd className="mt-0.5 break-words text-body text-ink">{children}</dd>
      </div>
    </div>
  )
}

export function OrganizationOverviewPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const leave = useLeaveOrganization(organizationId)
  const navigate = useNavigate()
  const toast = useToast()
  const [confirmLeave, setConfirmLeave] = useState(false)
  if (!org) return null

  const doLeave = () =>
    leave.mutate(undefined, {
      onSuccess: () => {
        toast.success('You left the organization', org.name)
        navigate('/app/organizations')
      },
      onError: (error) => {
        setConfirmLeave(false)
        toast.error('Couldn’t leave', describeAuthError(error))
      },
    })

  return (
    <div className="grid gap-6 lg:grid-cols-[2fr_1fr]">
      <Card>
        <CardHeader title="About" />
        {org.description ? (
          <p className="whitespace-pre-line text-body text-ink">{org.description}</p>
        ) : (
          <p className="text-body text-ink-muted">No description yet.</p>
        )}
        <dl className="mt-6 grid gap-5 sm:grid-cols-2">
          <Fact icon={<Users aria-hidden="true" />} label="Members">
            {org.memberCount} {org.memberCount === 1 ? 'person' : 'people'}
          </Fact>
          <Fact icon={<CalendarDays aria-hidden="true" />} label="Created">
            {new Date(org.createdAt).toLocaleDateString(undefined, { dateStyle: 'long' })}
          </Fact>
          {org.websiteUrl && (
            <Fact icon={<Globe aria-hidden="true" />} label="Website">
              <a href={org.websiteUrl} target="_blank" rel="noopener noreferrer nofollow" className="text-primary underline-offset-2 hover:underline">
                {org.websiteUrl.replace(/^https:\/\//, '')}
              </a>
            </Fact>
          )}
          {org.contactEmail && (
            <Fact icon={<Mail aria-hidden="true" />} label="Contact">
              <a href={`mailto:${org.contactEmail}`} className="text-primary underline-offset-2 hover:underline">
                {org.contactEmail}
              </a>
            </Fact>
          )}
        </dl>
      </Card>

      <Card variant="muted">
        <CardHeader title="Your access" />
        {org.currentUserRole ? (
          <>
            <p className="text-body text-ink">
              You’re {org.currentUserRole === 'ADMIN' ? 'an' : 'the'} <strong>{roleLabels[org.currentUserRole].toLowerCase()}</strong>.
            </p>
            <p className="mt-2 text-body-sm text-ink-muted">
              {org.currentUserRole === 'OWNER' && 'You have full control, including roles and archiving.'}
              {org.currentUserRole === 'ADMIN' && 'You can edit details and manage regular members.'}
              {org.currentUserRole === 'MEMBER' && 'You can see the organization and its members.'}
            </p>
          </>
        ) : (
          <p className="text-body text-ink-muted">
            This is a {typeLabels[org.type].toLowerCase()} you can look at. {visibilityDescriptions[org.visibility]} Joining is by invitation.
          </p>
        )}
        {org.permissions.canLeave && (
          <Button variant="outline" className="mt-5" onClick={() => setConfirmLeave(true)}>
            Leave organization
          </Button>
        )}
        {org.currentUserRole === 'OWNER' && (
          <p className="mt-4 text-body-sm text-ink-muted">
            Owners can’t leave. Ownership transfer isn’t available yet; you can archive the organization in Settings instead.
          </p>
        )}
      </Card>

      <ConfirmDialog
        open={confirmLeave}
        onClose={() => setConfirmLeave(false)}
        onConfirm={doLeave}
        isPending={leave.isPending}
        tone="danger"
        title={`Leave ${org.name}?`}
        description="You’ll lose access to it straight away. You can only rejoin if someone invites you again."
        confirmLabel="Leave"
      />
    </div>
  )
}
