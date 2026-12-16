import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import * as authApi from '@/features/auth/api'
import { AuthProvider } from '@/features/auth/AuthProvider'
import type { AuthSession } from '@/features/auth/types'
import { ApiClientError } from '@/services/apiClient'
import { refreshSession, resetSessionForTests } from '@/services/session'
import { routes } from '@/routes/router'
import * as api from './api'
import { profileFormSchema } from './schemas'
import type { Profile } from './types'

vi.mock('@/services/session', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/services/session')>()), refreshSession: vi.fn() }))
vi.mock('./api')
vi.mock('@/features/organizations/api', () => ({ listMyOrganizations: vi.fn().mockResolvedValue([]) }))
vi.mock('@/features/auth/api', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/features/auth/api')>()), fetchMe: vi.fn() }))

const account = {
  id: 'me', email: 'amelia@example.com', fullName: 'Amelia Santos', effectiveName: 'Amelia Santos', emailVerified: true,
  role: 'USER' as const, hasAvatar: false, preferences: { timeZone: 'UTC', emailNotifications: true, reminderEmails: true }, createdAt: '2026-12-01T00:00:00Z',
}
const session: AuthSession = { accessToken: 't', tokenType: 'Bearer', expiresIn: 900, user: account }

const profile: Profile = {
  userId: 'me', firstName: 'Amelia', lastName: 'Santos', fullName: 'Amelia Santos', effectiveName: 'Amelia Santos',
  username: 'amelia', email: 'amelia@example.com', emailVerified: true, phoneNumber: '+44 20 7946 0958', bio: 'Loves wrapping paper.',
  timeZone: 'Europe/London', preferredLanguage: 'en', hasAvatar: false, createdAt: '2026-12-01T00:00:00Z', updatedAt: '2026-12-02T00:00:00Z',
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
  vi.mocked(api.fetchMyProfile).mockResolvedValue(profile)
  vi.mocked(authApi.fetchMe).mockResolvedValue(account)
})

describe('profile overview', () => {
  it('shows my details, a read-only email and what others can see', async () => {
    renderAt('/app/profile')
    expect(await screen.findByRole('heading', { level: 2, name: 'Amelia Santos' })).toBeInTheDocument()
    expect(screen.getByText('@amelia')).toBeInTheDocument()
    expect(screen.getByText('Loves wrapping paper.')).toBeInTheDocument()
    expect(screen.getByText('Email (read-only)')).toBeInTheDocument()
    expect(screen.getByText('amelia@example.com')).toBeInTheDocument()
    expect(screen.getByText('Europe/London')).toBeInTheDocument()
    expect(screen.getByText(/never your email, phone, time zone or language/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Edit profile' })).toHaveAttribute('href', '/app/profile/edit')
  })

  it('reports a load failure with a retry', async () => {
    vi.mocked(api.fetchMyProfile).mockRejectedValue(new ApiClientError({ status: 500, code: 'INTERNAL_ERROR', message: 'boom' }))
    renderAt('/app/profile')
    expect(await screen.findByText('We couldn’t load your profile')).toBeInTheDocument()
  })
})

describe('edit profile', () => {
  it('cannot edit the email address', async () => {
    renderAt('/app/profile/edit')
    const email = await screen.findByLabelText(/^Email/)
    expect(email).toBeDisabled()
    expect(email).toHaveValue('amelia@example.com')
  })

  it('validates, then saves without ever sending an email field', async () => {
    const user = userEvent.setup()
    vi.mocked(api.updateMyProfile).mockResolvedValue({ ...profile, displayName: 'Mia' })
    const router = renderAt('/app/profile/edit')
    const first = await screen.findByLabelText(/^First name/)
    await user.clear(first)
    await user.click(screen.getByRole('button', { name: 'Save profile' }))
    expect(await screen.findByText('Enter your first name')).toBeInTheDocument()
    expect(api.updateMyProfile).not.toHaveBeenCalled()

    await user.type(first, 'Amelia')
    await user.type(screen.getByLabelText(/^Display name/), 'Mia')
    await user.click(screen.getByRole('button', { name: 'Save profile' }))
    await waitFor(() => expect(api.updateMyProfile).toHaveBeenCalled())
    const sent = vi.mocked(api.updateMyProfile).mock.calls[0]![0]
    expect(sent).toMatchObject({ firstName: 'Amelia', displayName: 'Mia', timeZone: 'Europe/London', preferredLanguage: 'en' })
    expect(Object.keys(sent)).not.toContain('email')
    await waitFor(() => expect(router.state.location.pathname).toBe('/app/profile'))
    expect(authApi.fetchMe).toHaveBeenCalled()
  })

  it('shows the server’s message when the username is taken', async () => {
    const user = userEvent.setup()
    vi.mocked(api.updateMyProfile).mockRejectedValue(
      new ApiClientError({ status: 400, code: 'VALIDATION_FAILED', message: 'Request validation failed', fieldErrors: [{ field: 'username', message: 'This username is already taken' }] }),
    )
    renderAt('/app/profile/edit')
    await user.click(await screen.findByRole('button', { name: 'Save profile' }))
    expect(await screen.findByText('This username is already taken')).toBeInTheDocument()
  })
})

describe('profileFormSchema', () => {
  const ok = { firstName: 'A', lastName: '', displayName: '', username: '', phoneNumber: '', bio: '', timeZone: 'UTC', preferredLanguage: 'en' }
  it('accepts a minimal profile', () => expect(profileFormSchema.safeParse(ok).success).toBe(true))
  it.each([
    { firstName: '' },
    { firstName: '<b>' },
    { username: 'x' },
    { username: 'has space' },
    { phoneNumber: 'call me' },
    { bio: '<script>' },
    { bio: 'x'.repeat(501) },
    { preferredLanguage: 'not a language' },
  ])('rejects %j', (override) => expect(profileFormSchema.safeParse({ ...ok, ...override }).success).toBe(false))
})
