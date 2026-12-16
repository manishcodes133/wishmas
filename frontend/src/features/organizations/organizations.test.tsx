import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import { AuthProvider } from '@/features/auth/AuthProvider'
import type { AuthSession } from '@/features/auth/types'
import { ApiClientError } from '@/services/apiClient'
import { refreshSession, resetSessionForTests } from '@/services/session'
import { routes } from '@/routes/router'
import * as api from './api'
import { organizationSchema } from './schemas'
import type { Member, MembershipRole, Organization, OrganizationSummary, Permissions } from './types'

vi.mock('@/services/session', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/services/session')>()), refreshSession: vi.fn() }))
vi.mock('./api')

const ID = '0198f1a0-0000-7000-8000-0000000000aa'

const session: AuthSession = {
  accessToken: 't',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: {
    id: 'me',
    email: 'me@example.com',
    fullName: 'Me Myself',
    effectiveName: 'Me Myself',
    emailVerified: true,
    role: 'USER',
    hasAvatar: false,
    preferences: { timeZone: 'UTC', emailNotifications: true, reminderEmails: true },
    createdAt: '2026-12-01T00:00:00Z',
  },
}

function permissionsFor(role: MembershipRole | null): Permissions {
  const admin = role === 'OWNER' || role === 'ADMIN'
  const owner = role === 'OWNER'
  return {
    canUpdateDetails: admin,
    canChangeTypeAndVisibility: owner,
    canViewMembers: role !== null,
    canManageMembers: admin,
    canChangeRoles: owner,
    canArchive: owner,
    canLeave: role === 'ADMIN' || role === 'MEMBER',
  }
}

function organization(role: MembershipRole | null, overrides: Partial<Organization> = {}): Organization {
  return {
    id: ID,
    name: 'Acme Corp',
    slug: 'acme-corp',
    type: 'COMPANY',
    description: 'Our team',
    visibility: 'PRIVATE',
    status: 'ACTIVE',
    memberCount: 4,
    currentUserRole: role ?? undefined,
    currentUserMembershipStatus: role ? 'ACTIVE' : undefined,
    permissions: permissionsFor(role),
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-02T00:00:00Z',
    ...overrides,
  }
}

const member = (over: Partial<Member>): Member => ({
  membershipId: 'm-x',
  userId: 'u-x',
  displayName: 'Someone',
  hasAvatar: false,
  role: 'MEMBER',
  status: 'ACTIVE',
  joinedAt: '2026-02-01T00:00:00Z',
  isCurrentUser: false,
  ...over,
})

const members: Member[] = [
  member({ membershipId: 'm-owner', userId: 'u-owner', displayName: 'Olivia Owner', role: 'OWNER' }),
  member({ membershipId: 'm-admin', userId: 'u-admin', displayName: 'Adam Admin', role: 'ADMIN' }),
  member({ membershipId: 'm-member', userId: 'u-member', displayName: 'Mia Member', role: 'MEMBER' }),
]

function mockMembers(items: Member[]) {
  vi.mocked(api.listMembers).mockResolvedValue({ items, page: 0, size: 20, totalItems: items.length, totalPages: 1, hasNext: false })
}

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <ToastProvider>
        <AuthProvider>
          <RouterProvider router={router} />
        </AuthProvider>
      </ToastProvider>
    </QueryClientProvider>,
  )
  return router
}

beforeEach(() => {
  resetSessionForTests()
  vi.resetAllMocks()
  vi.mocked(refreshSession).mockResolvedValue(session)
  vi.mocked(api.listMyOrganizations).mockResolvedValue([])
})

describe('organization list', () => {
  it('invites you to create one when you have none', async () => {
    renderAt('/app/organizations')
    expect(await screen.findByText('You’re not in an organization yet')).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: 'Create organization' }).length).toBeGreaterThan(0)
  })

  it('shows every organization with the role you hold in it', async () => {
    const summary = (over: Partial<OrganizationSummary>): OrganizationSummary => ({
      id: ID, name: 'X', slug: 'x', type: 'COMPANY', status: 'ACTIVE', role: 'MEMBER', membershipStatus: 'ACTIVE',
      memberCount: 3, joinedAt: '2026-01-01T00:00:00Z', createdAt: '2026-01-01T00:00:00Z', ...over,
    })
    vi.mocked(api.listMyOrganizations).mockResolvedValue([
      summary({ id: 'a', name: 'Acme Corp', role: 'OWNER' }),
      summary({ id: 'b', name: 'Friends', type: 'PRIVATE_GROUP', role: 'MEMBER' }),
      summary({ id: 'c', name: 'Old Club', type: 'COMMUNITY', role: 'ADMIN', status: 'ARCHIVED' }),
    ])
    renderAt('/app/organizations')
    const link = await screen.findByRole('link', { name: 'Acme Corp' })
    expect(link).toHaveAttribute('href', '/app/organizations/a')
    const list = screen.getByRole('main')
    expect(within(list).getByText('Owner')).toBeInTheDocument()
    expect(within(list).getByText('Private group')).toBeInTheDocument()
    expect(within(list).getByText('Archived')).toBeInTheDocument()
  })

  it('reports a load failure with a retry', async () => {
    vi.mocked(api.listMyOrganizations).mockRejectedValue(new ApiClientError({ status: 500, code: 'INTERNAL_ERROR', message: 'boom' }))
    renderAt('/app/organizations')
    expect(await screen.findByText('We couldn’t load your organizations')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /try again|retry/i })).toBeInTheDocument()
  })
})

describe('creating an organization', () => {
  it('validates before calling the API and rejects non-https links', async () => {
    const user = userEvent.setup()
    renderAt('/app/organizations/create')
    await user.type(await screen.findByLabelText(/^Name/), 'A')
    await user.type(screen.getByLabelText(/^Logo link/), 'http://insecure.example/logo.png')
    await user.click(screen.getByRole('button', { name: 'Create organization' }))
    expect(await screen.findByText('Enter at least 2 characters')).toBeInTheDocument()
    expect(screen.getByText('Enter a valid link starting with https://')).toBeInTheDocument()
    expect(api.createOrganization).not.toHaveBeenCalled()
  })

  it('creates the organization and opens it', async () => {
    vi.mocked(api.createOrganization).mockResolvedValue(organization('OWNER'))
    vi.mocked(api.getOrganization).mockResolvedValue(organization('OWNER'))
    const user = userEvent.setup()
    const router = renderAt('/app/organizations/create')
    await user.type(await screen.findByLabelText(/^Name/), 'Acme Corp')
    await user.click(screen.getByRole('button', { name: 'Create organization' }))
    await waitFor(() => expect(router.state.location.pathname).toBe(`/app/organizations/${ID}`))
    expect(vi.mocked(api.createOrganization).mock.calls[0]?.[0]).toMatchObject({ name: 'Acme Corp', type: 'COMPANY', visibility: 'PRIVATE' })
    // The client never sends an owner, slug or user id.
    expect(Object.keys(vi.mocked(api.createOrganization).mock.calls[0]![0])).not.toEqual(expect.arrayContaining(['ownerId']))
    expect(await screen.findByRole('heading', { level: 1, name: 'Acme Corp' })).toBeInTheDocument()
  })

  it('shows a server-side field error on the field', async () => {
    vi.mocked(api.createOrganization).mockRejectedValue(
      new ApiClientError({ status: 400, code: 'VALIDATION_FAILED', message: 'Request validation failed', fieldErrors: [{ field: 'name', message: 'contains invalid characters' }] }),
    )
    const user = userEvent.setup()
    renderAt('/app/organizations/create')
    await user.type(await screen.findByLabelText(/^Name/), 'Acme Corp')
    await user.click(screen.getByRole('button', { name: 'Create organization' }))
    expect(await screen.findByText('contains invalid characters')).toBeInTheDocument()
  })
})

describe('organization details and access', () => {
  it('says not found for an organization you cannot see', async () => {
    vi.mocked(api.getOrganization).mockRejectedValue(new ApiClientError({ status: 404, code: 'RESOURCE_NOT_FOUND', message: 'Organization not found' }))
    renderAt(`/app/organizations/${ID}`)
    expect(await screen.findByText('Organization not found')).toBeInTheDocument()
  })

  it('explains a suspended membership', async () => {
    vi.mocked(api.getOrganization).mockRejectedValue(new ApiClientError({ status: 403, code: 'ACCESS_DENIED', message: 'suspended' }))
    renderAt(`/app/organizations/${ID}`)
    expect(await screen.findByText('You don’t have access right now')).toBeInTheDocument()
  })

  it.each([
    ['OWNER', ['Overview', 'Events', 'Members', 'Invitations', 'Settings']],
    ['ADMIN', ['Overview', 'Events', 'Members', 'Invitations', 'Settings']],
    ['MEMBER', ['Overview', 'Events', 'Members']],
  ] as const)('a %s sees only the sections they may use', async (role, tabs) => {
    vi.mocked(api.getOrganization).mockResolvedValue(organization(role))
    renderAt(`/app/organizations/${ID}`)
    const nav = await screen.findByRole('navigation', { name: 'Acme Corp sections' })
    expect(within(nav).getAllByRole('link').map((l) => l.textContent)).toEqual(tabs)
  })

  it('owners are told they cannot leave and get no leave button', async () => {
    vi.mocked(api.getOrganization).mockResolvedValue(organization('OWNER'))
    renderAt(`/app/organizations/${ID}`)
    await screen.findByRole('heading', { level: 1, name: 'Acme Corp' })
    expect(screen.queryByRole('button', { name: 'Leave organization' })).not.toBeInTheDocument()
    expect(screen.getByText(/Ownership transfer isn’t available yet/)).toBeInTheDocument()
  })

  it('a member leaves only after confirming', async () => {
    const user = userEvent.setup()
    vi.mocked(api.getOrganization).mockResolvedValue(organization('MEMBER'))
    vi.mocked(api.leaveOrganization).mockResolvedValue()
    renderAt(`/app/organizations/${ID}`)
    await user.click(await screen.findByRole('button', { name: 'Leave organization' }))
    expect(api.leaveOrganization).not.toHaveBeenCalled()
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Leave' }))
    await waitFor(() => expect(api.leaveOrganization).toHaveBeenCalledWith(ID))
  })

  it('a public organization is viewable by non-members without private details or actions', async () => {
    vi.mocked(api.getOrganization).mockResolvedValue(organization(null, { visibility: 'PUBLIC' }))
    renderAt(`/app/organizations/${ID}`)
    await screen.findByRole('heading', { level: 1, name: 'Acme Corp' })
    expect(screen.queryByRole('navigation', { name: 'Acme Corp sections' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Leave organization' })).not.toBeInTheDocument()
    expect(screen.getByText(/Joining is by invitation/)).toBeInTheDocument()
  })
})

describe('settings', () => {
  it('shows ordinary members a polite refusal instead of the form', async () => {
    vi.mocked(api.getOrganization).mockResolvedValue(organization('MEMBER'))
    renderAt(`/app/organizations/${ID}/settings`)
    expect(await screen.findByText('Settings are for owners and admins')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Save changes' })).not.toBeInTheDocument()
  })

  it('locks type and visibility for admins and offers no archive button', async () => {
    vi.mocked(api.getOrganization).mockResolvedValue(organization('ADMIN'))
    renderAt(`/app/organizations/${ID}/settings`)
    expect(await screen.findByLabelText(/^Type/)).toBeDisabled()
    expect(screen.getByLabelText(/^Visibility/)).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Archive organization' })).not.toBeInTheDocument()
  })

  it('lets the owner archive only after confirming', async () => {
    const user = userEvent.setup()
    vi.mocked(api.getOrganization).mockResolvedValue(organization('OWNER'))
    vi.mocked(api.changeOrganizationStatus).mockResolvedValue(organization('OWNER', { status: 'ARCHIVED' }))
    renderAt(`/app/organizations/${ID}/settings`)
    await user.click(await screen.findByRole('button', { name: 'Archive organization' }))
    expect(api.changeOrganizationStatus).not.toHaveBeenCalled()
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Archive' }))
    await waitFor(() => expect(api.changeOrganizationStatus).toHaveBeenCalledWith(ID, 'ARCHIVED'))
  })

  it('saves edits through the API', async () => {
    const user = userEvent.setup()
    vi.mocked(api.getOrganization).mockResolvedValue(organization('OWNER'))
    vi.mocked(api.updateOrganization).mockResolvedValue(organization('OWNER', { name: 'Acme Renamed' }))
    renderAt(`/app/organizations/${ID}/settings`)
    const name = await screen.findByLabelText(/^Name/)
    await user.clear(name)
    await user.type(name, 'Acme Renamed')
    await user.click(screen.getByRole('button', { name: 'Save changes' }))
    await waitFor(() => expect(api.updateOrganization).toHaveBeenCalled())
    expect(vi.mocked(api.updateOrganization).mock.calls[0]?.[1]).toMatchObject({ name: 'Acme Renamed', type: 'COMPANY' })
  })
})

describe('member management', () => {
  async function openMembers(role: MembershipRole) {
    vi.mocked(api.getOrganization).mockResolvedValue(organization(role))
    mockMembers(members)
    renderAt(`/app/organizations/${ID}/members`)
    await screen.findByText('Olivia Owner')
  }

  it('shows names and roles but never contact details', async () => {
    await openMembers('MEMBER')
    expect(screen.getByText('Adam Admin')).toBeInTheDocument()
    expect(screen.getByText('Mia Member')).toBeInTheDocument()
    expect(document.body.textContent).not.toMatch(/@example\.com/)
    expect(screen.queryByRole('button', { name: /^Manage / })).not.toBeInTheDocument()
  })

  it('offers an owner actions for admins and members, never for the owner row', async () => {
    await openMembers('OWNER')
    expect(screen.getByRole('button', { name: 'Manage Adam Admin' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Manage Mia Member' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Manage Olivia Owner' })).not.toBeInTheDocument()
  })

  it('offers an admin actions for regular members only', async () => {
    await openMembers('ADMIN')
    expect(screen.getByRole('button', { name: 'Manage Mia Member' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Manage Adam Admin' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Manage Olivia Owner' })).not.toBeInTheDocument()
  })

  it('an admin cannot change roles, only suspend or remove', async () => {
    const user = userEvent.setup()
    await openMembers('ADMIN')
    await user.click(screen.getByRole('button', { name: 'Manage Mia Member' }))
    expect(screen.queryByRole('menuitem', { name: 'Make admin' })).not.toBeInTheDocument()
    expect(screen.getByRole('menuitem', { name: 'Suspend' })).toBeInTheDocument()
    expect(screen.getByRole('menuitem', { name: 'Remove from organization' })).toBeInTheDocument()
  })

  it('changing a role needs confirmation, then calls the API', async () => {
    const user = userEvent.setup()
    vi.mocked(api.changeMemberRole).mockResolvedValue()
    await openMembers('OWNER')
    await user.click(screen.getByRole('button', { name: 'Manage Mia Member' }))
    await user.click(screen.getByRole('menuitem', { name: 'Make admin' }))
    expect(api.changeMemberRole).not.toHaveBeenCalled()
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Make admin' }))
    await waitFor(() => expect(api.changeMemberRole).toHaveBeenCalledWith(ID, 'm-member', 'ADMIN'))
  })

  it('removing a member needs confirmation and can be cancelled', async () => {
    const user = userEvent.setup()
    vi.mocked(api.removeMember).mockResolvedValue()
    await openMembers('OWNER')
    await user.click(screen.getByRole('button', { name: 'Manage Mia Member' }))
    await user.click(screen.getByRole('menuitem', { name: 'Remove from organization' }))
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancel' }))
    expect(api.removeMember).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Manage Mia Member' }))
    await user.click(screen.getByRole('menuitem', { name: 'Remove from organization' }))
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Remove' }))
    await waitFor(() => expect(api.removeMember).toHaveBeenCalledWith(ID, 'm-member'))
  })

  it('shows the server’s refusal when an action is rejected', async () => {
    const user = userEvent.setup()
    vi.mocked(api.removeMember).mockRejectedValue(new ApiClientError({ status: 403, code: 'ACCESS_DENIED', message: 'Admins can only manage regular members' }))
    await openMembers('OWNER')
    await user.click(screen.getByRole('button', { name: 'Manage Mia Member' }))
    await user.click(screen.getByRole('menuitem', { name: 'Remove from organization' }))
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Remove' }))
    expect(await screen.findByText('Admins can only manage regular members')).toBeInTheDocument()
  })
})

describe('organizationSchema', () => {
  const base = { name: 'Acme', type: 'COMPANY', description: '', logoUrl: '', contactEmail: '', websiteUrl: '', visibility: 'PRIVATE' } as const
  it('accepts a minimal organization', () => expect(organizationSchema.safeParse(base).success).toBe(true))
  it.each([
    { name: '<b>x</b>' },
    { name: 'A' },
    { logoUrl: 'http://x.example/a.png' },
    { logoUrl: 'javascript:alert(1)' },
    { websiteUrl: 'https://user:pw@evil.example' },
    { contactEmail: 'nope' },
    { type: 'WRONG' },
  ])('rejects %j', (override) => expect(organizationSchema.safeParse({ ...base, ...override }).success).toBe(false))
})
