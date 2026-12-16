import { useNavigate } from 'react-router'
import { useToast } from '@/components/feedback/useToast'
import { PageHeader } from '@/components/layout/PageHeader'
import { Card } from '@/components/ui/Card'
import { useCreateOrganization } from './hooks'
import { OrganizationForm } from './OrganizationForm'
import { emptyOrganization } from './schemas'

export function CreateOrganizationPage() {
  const navigate = useNavigate()
  const toast = useToast()
  const create = useCreateOrganization()

  return (
    <>
      <PageHeader
        title="Create an organization"
        description="You’ll be its owner. Companies, friends and families can each have their own."
        breadcrumbs={[{ label: 'Organizations', to: '/app/organizations' }, { label: 'Create' }]}
      />
      <Card padding="lg" className="max-w-2xl">
        <OrganizationForm
          defaultValues={emptyOrganization}
          submitLabel="Create organization"
          isPending={create.isPending}
          error={create.error}
          onCancel={() => navigate('/app/organizations')}
          onSubmit={(values) =>
            create.mutate(values, {
              onSuccess: (org) => {
                toast.success('Organization created', `${org.name} is ready.`)
                navigate(`/app/organizations/${org.id}`)
              },
            })
          }
        />
      </Card>
    </>
  )
}
