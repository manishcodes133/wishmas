import { Archive, ArchiveRestore } from 'lucide-react'
import { useState } from 'react'
import { useParams } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useChangeOrganizationStatus, useOrganization, useUpdateOrganization } from './hooks'
import { OrganizationForm } from './OrganizationForm'
import type { OrganizationValues } from './schemas'

export function OrganizationSettingsPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const update = useUpdateOrganization(organizationId)
  const status = useChangeOrganizationStatus(organizationId)
  const toast = useToast()
  const [confirmArchive, setConfirmArchive] = useState(false)
  if (!org) return null

  // The server decides; hiding is only courtesy. A member who types the URL sees this message.
  if (!org.permissions.canUpdateDetails && !org.permissions.canArchive) {
    return (
      <EmptyState
        title="Settings are for owners and admins"
        description={org.status === 'ACTIVE' ? 'Ask an owner or admin if something needs changing.' : 'This organization is read-only right now.'}
      />
    )
  }

  const values: OrganizationValues = {
    name: org.name,
    type: org.type,
    description: org.description ?? '',
    logoUrl: org.logoUrl ?? '',
    contactEmail: org.contactEmail ?? '',
    websiteUrl: org.websiteUrl ?? '',
    visibility: org.visibility,
  }
  const archived = org.status === 'ARCHIVED'

  return (
    <div className="grid max-w-2xl gap-6">
      {org.permissions.canUpdateDetails ? (
        <Card padding="lg">
          <CardHeader title="Details" description="How the organization appears to its members." />
          <OrganizationForm
            // Remount when the saved data changes so the form shows what the server stored.
            key={org.updatedAt}
            defaultValues={values}
            submitLabel="Save changes"
            isPending={update.isPending}
            error={update.error}
            lockTypeAndVisibility={!org.permissions.canChangeTypeAndVisibility}
            onSubmit={(input) => update.mutate(input, { onSuccess: () => toast.success('Organization updated') })}
          />
        </Card>
      ) : (
        <EmptyState title="Details are read-only" description="This organization is archived or suspended, so its details can’t be edited." />
      )}

      {org.permissions.canArchive && (
        <Card padding="lg" className="border-red-200">
          <CardHeader
            title={archived ? 'Restore organization' : 'Archive organization'}
            description={
              archived
                ? 'Restoring makes the organization editable again.'
                : 'Archiving makes the organization read-only for everyone. You can restore it at any time.'
            }
          />
          <Button
            variant={archived ? 'primary' : 'danger'}
            leftIcon={archived ? <ArchiveRestore className="size-4" aria-hidden="true" /> : <Archive className="size-4" aria-hidden="true" />}
            onClick={() => setConfirmArchive(true)}
          >
            {archived ? 'Restore organization' : 'Archive organization'}
          </Button>
        </Card>
      )}

      <ConfirmDialog
        open={confirmArchive}
        onClose={() => setConfirmArchive(false)}
        isPending={status.isPending}
        tone={archived ? 'default' : 'danger'}
        title={archived ? `Restore ${org.name}?` : `Archive ${org.name}?`}
        description={archived ? 'Members will be able to make changes again.' : 'Nobody will be able to change its details or members until you restore it.'}
        confirmLabel={archived ? 'Restore' : 'Archive'}
        onConfirm={() =>
          status.mutate(archived ? 'ACTIVE' : 'ARCHIVED', {
            onSuccess: () => {
              setConfirmArchive(false)
              toast.success(archived ? 'Organization restored' : 'Organization archived')
            },
            onError: (error) => {
              setConfirmArchive(false)
              toast.error('That didn’t work', describeAuthError(error))
            },
          })
        }
      />
    </div>
  )
}
