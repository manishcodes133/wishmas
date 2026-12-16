import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import { AuthProvider } from '@/features/auth/AuthProvider'
import type { AuthSession } from '@/features/auth/types'
import * as orgApi from '@/features/organizations/api'
import type { MembershipRole, Organization, Permissions } from '@/features/organizations/types'
import { routes } from '@/routes/router'
import { ApiClientError } from '@/services/apiClient'
import { refreshSession, resetSessionForTests } from '@/services/session'
import * as api from './api'
import { inviteSchema, maskEmail, parseEmails } from './emails'
import type { Invitation, InvitationPreview } from './types'

vi.mock('@/services/session', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/services/session')>()), refreshSession: vi.fn() }))
vi.mock('./api')
vi.mock('@/features/organizations/api')

const ORG = '0198f1a0-0000-7000-8000-0000000000aa'
const TOKEN = 'A_valid-looking-token_0123456789abcdefghij'

const session = (email: string, emailVerified = true): AuthSession => ({
  accessToken: 't',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: {
    id: 'me',
    email,
    fullName: 'Me Myself',
    effectiveName: 'Me Myself',
    emailVerified,
    role: 'USER',
    hasAvatar: false,
    preferences: { timeZone: 'UTC', emailNotifications: true, reminderEmails: true },
    createdAt: '2026-12-01T00:00:00Z',
  },
})

const guest = () => vi.mocked(refreshSession).mockRejectedValue(new ApiClientError({ status: 401, code: 'UNAUTHENTICATED', message: 'none' }))

function permissionsFor(role: MembershipRole): Permissions {
  const admin = role === 'OWNER' || role === 'ADMIN'
  return {
    canUpdateDetails: admin,
    canChangeTypeAndVisibility: role === 'OWNER',
    canViewMembers: true,
    canManageMembers: admin,
    canChangeRoles: role === 'OWNER',
    canArchive: role === 'OWNER',
    canLeave: role !== 'OWNER',
  }
}

const organization = (role: MembershipRole): Organization => ({
  id: ORG,
  name: 'Acme Corp',
  slug: 'acme-corp',
  type: 'COMPANY',
  visibility: 'PRIVATE',
  status: 'ACTIVE',
  memberCount: 4,
  currentUserRole: role,
  currentUserMembershipStatus: 'ACTIVE',
  permissions: permissionsFor(role),
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-02T00:00:00Z',
})

const preview = (over: Partial<InvitationPreview> = {}): InvitationPreview => ({
  status: 'PENDING',
  organizationName: 'Acme Corp',
  organizationDescription: 'Our team',
  type: 'ORGANIZATION',
  role: 'MEMBER',
  invitedBy: 'Olivia Owner',
  invitedEmailHint: 'p***@example.com',
  expiresAt: '2027-01-10T09:30:00Z',
  ...over,
})

const invitation = (over: Partial<Invitation>): Invitation => ({
  id: 'i-1',
  invitedEmail: 'pat@example.com',
  role: 'MEMBER',
  type: 'ORGANIZATION',
  status: 'PENDING',
  deliveryStatus: 'SENT',
  invitedBy: 'Olivia Owner',
  createdAt: '2026-12-01T00:00:00Z',
  expiresAt: '2026-12-08T00:00:00Z',
  sendCount: 1,
  canManage: true,
  ...over,
})

function mockList(items: Invitation[]) {
  vi.mocked(api.listInvitations).mockResolvedValue({ items, page: 0, size: 20, totalItems: items.length, totalPages: 1, hasNext: false })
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
  vi.mocked(refreshSession).mockResolvedValue(session('pat@example.com'))
  vi.mocked(orgApi.listMyOrganizations).mockResolvedValue([])
})

describe('email parsing', () => {
  it('splits on commas, spaces and new lines, lower-cases and removes repeats', () => {
    const result = parseEmails('A@x.com, b@x.com;\n a@X.com  c@x.com')
    expect(result.valid).toEqual(['a@x.com', 'b@x.com', 'c@x.com'])
    expect(result.duplicates).toBe(1)
    expect(result.invalid).toEqual([])
  })

  it('reports addresses that are not valid', () => {
    const result = parseEmails('ok@x.com, nope, also@bad')
    expect(result.valid).toEqual(['ok@x.com'])
    expect(result.invalid).toEqual(['nope', 'also@bad'])
  })

  it('the form schema needs at least one valid address and at most 20', () => {
    const base = { role: 'MEMBER', delivery: 'EMAIL', message: '' } as const
    expect(inviteSchema.safeParse({ ...base, emailsText: '' }).success).toBe(false)
    expect(inviteSchema.safeParse({ ...base, emailsText: 'a@x.com, bad' }).success).toBe(false)
    expect(inviteSchema.safeParse({ ...base, emailsText: 'a@x.com' }).success).toBe(true)
    const many = Array.from({ length: 21 }, (_, i) => `u${i}@x.com`).join(',')
    expect(inviteSchema.safeParse({ ...base, emailsText: many }).success).toBe(false)
    expect(inviteSchema.safeParse({ ...base, emailsText: 'a@x.com', message: '<script>' }).success).toBe(false)
  })

  it('masks an address the way the server does', () => {
    expect(maskEmail('pat@example.com')).toBe('p***@example.com')
  })
})

describe('invitation page: states', () => {
  it('a guest sees the safe details and is sent through sign-in / sign-up with a way back', async () => {
    guest()
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    renderAt(`/invitations/${TOKEN}`)

    expect(await screen.findByText('Acme Corp')).toBeInTheDocument()
    expect(screen.getByText('Our team')).toBeInTheDocument()
    expect(screen.getByText(/Olivia Owner invited you/)).toBeInTheDocument()
    expect(screen.getAllByText('p***@example.com').length).toBeGreaterThan(0)
    const back = encodeURIComponent(`/invitations/${TOKEN}`)
    const main = within(screen.getByRole('main'))
    expect(main.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', `/login?next=${back}`)
    expect(main.getByRole('link', { name: 'Create account' })).toHaveAttribute('href', `/signup?next=${back}`)
    expect(screen.queryByRole('button', { name: 'Accept invitation' })).not.toBeInTheDocument()
    // the link page asks the browser not to send a referrer
    expect(document.head.querySelector('meta[name="referrer"]')).toHaveAttribute('content', 'no-referrer')
  })

  it.each([
    ['REVOKED', /withdrawn/],
    ['EXPIRED', /has expired/],
    ['DECLINED', /Invitation declined/],
    ['ACCEPTED', /already used/],
  ] as const)('explains a %s invitation and offers no way to accept it', async (status, text) => {
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview({ status, ...(status === 'REVOKED' ? { organizationName: undefined, invitedBy: undefined } : {}) }))
    renderAt(`/invitations/${TOKEN}`)
    expect(await screen.findByRole('heading', { level: 1, name: text })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Accept invitation' })).not.toBeInTheDocument()
  })

  it('treats an unknown link as invalid', async () => {
    vi.mocked(api.getInvitationPreview).mockRejectedValue(new ApiClientError({ status: 404, code: 'RESOURCE_NOT_FOUND', message: 'not found' }))
    renderAt(`/invitations/${TOKEN}`)
    expect(await screen.findByRole('heading', { level: 1, name: /isn’t valid/ })).toBeInTheDocument()
  })

  it('reports a server problem with a retry instead of calling the link invalid', async () => {
    vi.mocked(api.getInvitationPreview).mockRejectedValue(new ApiClientError({ status: 500, code: 'INTERNAL_ERROR', message: 'boom' }))
    renderAt(`/invitations/${TOKEN}`)
    expect(await screen.findByText('We couldn’t open this invitation')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /try again|retry/i })).toBeInTheDocument()
  })
})

describe('invitation page: accepting', () => {
  it('the invited account accepts and lands in the organization', async () => {
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    vi.mocked(api.acceptInvitation).mockResolvedValue({ organizationId: ORG, organizationName: 'Acme Corp', role: 'MEMBER' })
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('MEMBER'))
    const user = userEvent.setup()
    const router = renderAt(`/invitations/${TOKEN}`)

    await user.click(await screen.findByRole('button', { name: 'Accept invitation' }))
    await waitFor(() => expect(router.state.location.pathname).toBe(`/app/organizations/${ORG}`))
    expect(api.acceptInvitation).toHaveBeenCalledWith(TOKEN)
  })

  it('a different account is told why and cannot accept; it can switch account', async () => {
    vi.mocked(refreshSession).mockResolvedValue(session('someone.else@example.com'))
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    renderAt(`/invitations/${TOKEN}`)

    expect(await screen.findByText('This invitation is for a different email address')).toBeInTheDocument()
    expect(screen.getByText('someone.else@example.com')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Accept invitation' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Sign out and switch account' })).toBeInTheDocument()
  })

  it('an unverified account must verify first', async () => {
    vi.mocked(refreshSession).mockResolvedValue(session('pat@example.com', false))
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    renderAt(`/invitations/${TOKEN}`)
    expect(await screen.findByText('Verify your email address first')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Accept invitation' })).not.toBeInTheDocument()
  })

  it('shows the server’s reason when accepting fails', async () => {
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    vi.mocked(api.acceptInvitation).mockRejectedValue(new ApiClientError({ status: 409, code: 'CONFLICT', message: 'This invitation has expired. Ask for a new one.' }))
    const user = userEvent.setup()
    renderAt(`/invitations/${TOKEN}`)
    await user.click(await screen.findByRole('button', { name: 'Accept invitation' }))
    expect(await screen.findByText('This invitation has expired. Ask for a new one.')).toBeInTheDocument()
  })

  it('declining asks for confirmation first', async () => {
    vi.mocked(api.getInvitationPreview).mockResolvedValue(preview())
    vi.mocked(api.declineInvitation).mockResolvedValue()
    const user = userEvent.setup()
    renderAt(`/invitations/${TOKEN}`)

    await user.click(await screen.findByRole('button', { name: 'Decline' }))
    expect(api.declineInvitation).not.toHaveBeenCalled()
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: 'Decline' }))
    await waitFor(() => expect(api.declineInvitation).toHaveBeenCalledWith(TOKEN))
    expect(await screen.findByRole('heading', { level: 1, name: 'Invitation declined' })).toBeInTheDocument()
  })
})

describe('managing invitations', () => {
  const path = `/app/organizations/${ORG}/invitations`

  it('lists invitations with their status and offers actions only where allowed', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('OWNER'))
    mockList([
      invitation({ id: 'a', invitedEmail: 'pending@example.com' }),
      invitation({ id: 'b', invitedEmail: 'done@example.com', status: 'ACCEPTED', acceptedAt: '2026-12-02T00:00:00Z', canManage: false }),
      invitation({ id: 'c', invitedEmail: 'bounced@example.com', deliveryStatus: 'FAILED' }),
    ])
    renderAt(path)

    expect(await screen.findByText('pending@example.com')).toBeInTheDocument()
    // once as the filter option, once as the row's badge
    expect(screen.getAllByText('Accepted')).toHaveLength(2)
    expect(screen.getByText('Email failed')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Manage invitation for pending@example.com' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Manage invitation for done@example.com' })).not.toBeInTheDocument()
  })

  it('shows members no invitation controls and does not even ask the server', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('MEMBER'))
    renderAt(path)
    expect(await screen.findByText('Only owners and admins can manage invitations')).toBeInTheDocument()
    expect(api.listInvitations).not.toHaveBeenCalled()
    expect(screen.queryByRole('link', { name: 'Invitations' })).not.toBeInTheDocument()
  })

  it('has an empty state that points to the next step', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('OWNER'))
    mockList([])
    renderAt(path)
    expect(await screen.findByText('No invitations yet')).toBeInTheDocument()
  })

  it('revoking asks for confirmation, then calls the API', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('OWNER'))
    mockList([invitation({ id: 'a', invitedEmail: 'pending@example.com' })])
    vi.mocked(api.revokeInvitation).mockResolvedValue()
    const user = userEvent.setup()
    renderAt(path)

    await user.click(await screen.findByRole('button', { name: 'Manage invitation for pending@example.com' }))
    await user.click(await screen.findByRole('menuitem', { name: 'Revoke invitation' }))
    expect(api.revokeInvitation).not.toHaveBeenCalled()
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: 'Revoke' }))
    await waitFor(() => expect(api.revokeInvitation).toHaveBeenCalledWith(ORG, 'a'))
  })

  it('resending explains the cooldown when the server says to wait', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('OWNER'))
    mockList([invitation({ id: 'a', invitedEmail: 'pending@example.com' })])
    vi.mocked(api.resendInvitation).mockRejectedValue(new ApiClientError({ status: 429, code: 'RATE_LIMITED', message: 'slow down' }))
    const user = userEvent.setup()
    renderAt(path)

    await user.click(await screen.findByRole('button', { name: 'Manage invitation for pending@example.com' }))
    await user.click(await screen.findByRole('menuitem', { name: 'Resend email' }))
    expect(await screen.findByText('Please wait a moment')).toBeInTheDocument()
    expect(api.resendInvitation).toHaveBeenCalledWith(ORG, 'a', true)
  })

  it('a new link is shown once with a warning', async () => {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization('OWNER'))
    mockList([invitation({ id: 'a', invitedEmail: 'pending@example.com' })])
    vi.mocked(api.resendInvitation).mockResolvedValue({ invitation: invitation({ id: 'a' }), inviteLink: 'http://localhost:5173/invitations/NEWTOKEN' })
    const user = userEvent.setup()
    renderAt(path)

    await user.click(await screen.findByRole('button', { name: 'Manage invitation for pending@example.com' }))
    await user.click(await screen.findByRole('menuitem', { name: 'Get a new link to share' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByLabelText('Invitation link for pending@example.com')).toHaveValue('http://localhost:5173/invitations/NEWTOKEN')
    expect(within(dialog).getByText(/Anyone who gets this link may try to use it/)).toBeInTheDocument()
    expect(api.resendInvitation).toHaveBeenCalledWith(ORG, 'a', false)
  })
})

describe('inviting people', () => {
  const path = `/app/organizations/${ORG}/invitations`

  async function openInvite(role: MembershipRole) {
    vi.mocked(orgApi.getOrganization).mockResolvedValue(organization(role))
    mockList([])
    const user = userEvent.setup()
    renderAt(path)
    await user.click((await screen.findAllByRole('button', { name: 'Invite people' }))[0]!)
    return { user, dialog: await screen.findByRole('dialog') }
  }

  it('validates addresses before anything is sent', async () => {
    const { user, dialog } = await openInvite('OWNER')
    await user.type(within(dialog).getByLabelText(/Email addresses/), 'good@example.com, not-an-email')
    await user.click(within(dialog).getByRole('button', { name: 'Review' }))
    expect(await within(dialog).findByText(/Not a valid email address: not-an-email/)).toBeInTheDocument()
    expect(api.createInvitations).not.toHaveBeenCalled()
  })

  it('reviews the recipients, sends once, and reports each person’s result', async () => {
    vi.mocked(api.createInvitations).mockResolvedValue({
      created: 1,
      failed: 1,
      results: [
        { email: 'new@example.com', outcome: 'CREATED', invitation: invitation({ invitedEmail: 'new@example.com' }) },
        { email: 'member@example.com', outcome: 'ALREADY_MEMBER', message: 'This person is already a member.' },
      ],
    })
    const { user, dialog } = await openInvite('OWNER')
    await user.type(within(dialog).getByLabelText(/Email addresses/), 'New@Example.com, member@example.com, new@example.com')
    await user.click(within(dialog).getByRole('button', { name: 'Review' }))

    const recipients = await within(dialog).findByRole('list', { name: 'Recipients' })
    expect(within(recipients).getAllByRole('listitem').map((li) => li.textContent)).toEqual(['new@example.com', 'member@example.com'])
    expect(api.createInvitations).not.toHaveBeenCalled()

    await user.click(within(dialog).getByRole('button', { name: 'Send 2 invitations' }))
    await waitFor(() =>
      expect(api.createInvitations).toHaveBeenCalledWith(ORG, { emails: ['new@example.com', 'member@example.com'], role: 'MEMBER', message: undefined, sendEmail: true }),
    )
    expect(await within(dialog).findByText('1 of 2 invitations created')).toBeInTheDocument()
    expect(within(dialog).getByText('This person is already a member.')).toBeInTheDocument()
  })

  it('only the owner can choose the admin role', async () => {
    const owner = await openInvite('OWNER')
    expect(within(owner.dialog).getByRole('option', { name: /Admin/ })).toBeInTheDocument()
  })

  it('an admin is only offered the member role', async () => {
    const { dialog } = await openInvite('ADMIN')
    expect(within(dialog).queryByRole('option', { name: /Admin/ })).not.toBeInTheDocument()
    expect(within(dialog).getByRole('option', { name: /Member/ })).toBeInTheDocument()
  })

  it('link mode shows each link once with the warning', async () => {
    vi.mocked(api.createInvitations).mockResolvedValue({
      created: 1,
      failed: 0,
      results: [{ email: 'pat@example.com', outcome: 'CREATED', invitation: invitation({ deliveryStatus: 'NOT_SENT' }), inviteLink: 'http://localhost:5173/invitations/XYZ' }],
    })
    const { user, dialog } = await openInvite('OWNER')
    await user.type(within(dialog).getByLabelText(/Email addresses/), 'pat@example.com')
    await user.selectOptions(within(dialog).getByLabelText('How should they receive it?'), 'LINK')
    await user.click(within(dialog).getByRole('button', { name: 'Review' }))
    await user.click(await within(dialog).findByRole('button', { name: 'Create links' }))

    expect(await within(dialog).findByLabelText('Invitation link for pat@example.com')).toHaveValue('http://localhost:5173/invitations/XYZ')
    expect(within(dialog).getByText(/Anyone who gets this link may try to use it/)).toBeInTheDocument()
    expect(vi.mocked(api.createInvitations).mock.calls[0]![1].sendEmail).toBe(false)
  })
})
