import { Building2, Check, ChevronsUpDown, Plus } from 'lucide-react'
import { useMatch, useNavigate } from 'react-router'
import { DropdownMenu, type DropdownItem } from '@/components/overlay/DropdownMenu'
import { useMyOrganizations } from './hooks'
import { OrganizationLogo } from './OrganizationLogo'

/**
 * Header control for moving between the organizations and groups the user belongs to. The current
 * organization is simply the one in the URL, so there is no hidden "active organization" state.
 */
export function OrganizationSwitcher() {
  const { data } = useMyOrganizations()
  const navigate = useNavigate()
  const match = useMatch('/app/organizations/:organizationId/*')
  const currentId = match?.params.organizationId
  if (!data) return null

  const current = data.find((org) => org.id === currentId)
  const items: DropdownItem[] = [
    { type: 'label', label: 'Your organizations' },
    ...data.map((org) => ({
      label: org.name,
      icon: org.id === currentId ? <Check aria-hidden="true" /> : <OrganizationLogo name={org.name} type={org.type} src={org.logoUrl} size="sm" className="size-5 [&_svg]:size-3" />,
      onSelect: () => navigate(`/app/organizations/${org.id}`),
    })),
    ...(data.length === 0 ? [{ type: 'label' as const, label: 'You’re not in any yet' }] : []),
    { type: 'separator' },
    { label: 'All organizations', icon: <Building2 aria-hidden="true" />, to: '/app/organizations' },
    { label: 'Create organization', icon: <Plus aria-hidden="true" />, to: '/app/organizations/create' },
  ]

  return (
    <DropdownMenu
      items={items}
      align="end"
      trigger={(props) => (
        <button
          type="button"
          aria-label={current ? `Organization: ${current.name}. Switch organization` : 'Switch organization'}
          className="hidden h-10 max-w-48 items-center gap-2 rounded-full border border-border-strong bg-surface px-3 text-label text-ink transition-colors hover:border-gold hover:bg-surface-muted focus-visible:outline-2 focus-visible:outline-focus sm:flex"
          {...props}
        >
          <Building2 className="size-4 shrink-0 text-primary" aria-hidden="true" />
          <span className="truncate">{current?.name ?? 'Organizations'}</span>
          <ChevronsUpDown className="size-3.5 shrink-0 text-ink-muted" aria-hidden="true" />
        </button>
      )}
    />
  )
}
