import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import { AuthProvider } from '@/features/auth/AuthProvider'
import type { AuthSession, PlatformRole, UserProfile } from '@/features/auth/types'
import { ApiClientError } from '@/services/apiClient'
import { refreshSession, resetSessionForTests } from '@/services/session'
import { routes } from './router'

vi.mock('@/features/system/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/features/system/api')>()
  return {
    ...actual,
    fetchSystemInfo: vi.fn().mockResolvedValue({ name: 'wishmas-backend', version: 'test', environment: 'test', serverTime: '2026-12-12T00:00:00Z' }),
    fetchHealth: vi.fn().mockResolvedValue({ status: 'UP' }),
  }
})

// The session bootstrap (silent refresh from the HttpOnly cookie) is the one auth call the router
// tests control: it either yields a signed-in user or a 401, exactly like the backend would.
vi.mock('@/features/organizations/api', () => ({ listMyOrganizations: vi.fn().mockResolvedValue([]) }))

// Pages under test read real endpoints; here they answer with empty data rather than reaching a network.
vi.mock('@/features/participants/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/features/participants/api')>()
  return { ...actual, listMyEvents: vi.fn().mockResolvedValue({ items: [], page: 0, size: 12, totalItems: 0, totalPages: 0, hasNext: false }) }
})
vi.mock('@/features/admin/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/features/admin/api')>()
  return { ...actual, getOverview: vi.fn().mockRejectedValue(new Error('not under test')) }
})

vi.mock('@/services/session', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/services/session')>()
  return { ...actual, refreshSession: vi.fn() }
})

function profile(overrides: Partial<UserProfile> = {}): UserProfile {
  return {
    id: '0198f1a0-0000-7000-8000-000000000001',
    email: 'amelia@example.com',
    fullName: 'Amelia Santos',
    effectiveName: 'Amelia Santos',
    emailVerified: true,
    role: 'USER',
    hasAvatar: false,
    preferences: { timeZone: 'UTC', emailNotifications: true, reminderEmails: true },
    createdAt: '2026-12-01T00:00:00Z',
    ...overrides,
  }
}

function signedInAs(role: PlatformRole = 'USER', overrides: Partial<UserProfile> = {}) {
  const session: AuthSession = { accessToken: 'test-access-token', tokenType: 'Bearer', expiresIn: 900, user: profile({ role, ...overrides }) }
  vi.mocked(refreshSession).mockResolvedValue(session)
}

function signedOut() {
  vi.mocked(refreshSession).mockRejectedValue(new ApiClientError({ status: 401, code: 'UNAUTHENTICATED', message: 'You are not signed in' }))
}

beforeEach(() => {
  resetSessionForTests()
  signedInAs()
})

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <ToastProvider>
        <AuthProvider>
          <RouterProvider router={router} />
        </AuthProvider>
      </ToastProvider>
    </QueryClientProvider>,
  )
  return router
}

describe('public routes', () => {
  it('landing page has the hero, both CTAs and all sections', async () => {
    renderAt('/')
    expect(await screen.findByRole('heading', { level: 1, name: /Draw names/ })).toBeInTheDocument()
    const hero = screen.getByRole('region', { name: /Draw names/ })
    expect(within(hero).getByRole('link', { name: 'Create an event' })).toHaveAttribute('href', '/signup?intent=create-event')
    expect(within(hero).getByRole('link', { name: 'Join with an invitation' })).toHaveAttribute('href', '/join')
    for (const name of [
      'How a Wishmas exchange works',
      'Something for every week of the season',
      'The secret stays a secret',
      'Less admin for organizers, better gifts for everyone',
      'Start your exchange',
    ]) {
      expect(screen.getByRole('heading', { level: 2, name })).toBeInTheDocument()
    }
    expect(screen.getByRole('contentinfo')).toBeInTheDocument()
  })

  it('hero draw never picks the excluded partner', async () => {
    const user = userEvent.setup()
    renderAt('/')
    const button = await screen.findByRole('button', { name: 'Draw a name' })
    for (let i = 0; i < 3; i++) {
      await user.click(screen.getByRole('button', { name: /Draw (a name|again)/ }))
      const result = await screen.findByText(/You’re giving to/, undefined, { timeout: 3000 })
      expect(result.textContent).not.toMatch(/Ben/)
      await screen.findByRole('button', { name: 'Draw again' })
    }
    expect(button).toHaveTextContent('Draw again')
  }, 15000)

  it('renders the 404 page for unknown paths', async () => {
    renderAt('/nope')
    expect(await screen.findByRole('heading', { name: 'This page wandered off' })).toBeInTheDocument()
  })
})

describe('application layouts', () => {
  it.each([
    ['/app', 'Hello, Amelia Santos', ['Home', 'My events', 'Wishlist', 'Messages']],
    ['/admin', 'Platform overview', ['Overview', 'Analytics', 'Moderation', 'Audit log']],
  ])('%s renders its navigation and page heading', async (path, heading, links) => {
    signedInAs('PLATFORM_ADMIN')
    renderAt(path)
    expect(await screen.findByRole('heading', { level: 1, name: heading })).toBeInTheDocument()
    const nav = screen.getAllByRole('navigation', { name: 'Main' })[0]!
    for (const link of links) expect(within(nav).getByRole('link', { name: link })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Account menu for/ })).toBeInTheDocument()
  })

  it('participant area has a mobile bottom navigation and marks the active link', async () => {
    renderAt('/app/wishlist')
    expect(await screen.findByRole('heading', { level: 1, name: 'Wishlist' })).toBeInTheDocument()
    const bottom = screen.getByRole('navigation', { name: 'Quick navigation' })
    expect(within(bottom).getByRole('link', { name: 'Wishlist' })).toHaveAttribute('aria-current', 'page')
  })

  it('retired organizer links lead to the organization pages', async () => {
    const router = renderAt('/organizer/events/abc/matching')
    await waitFor(() => expect(router.state.location.pathname).toBe('/app/events/abc/dashboard'))
    const other = renderAt('/organizer/members')
    await waitFor(() => expect(other.state.location.pathname).toBe('/app/organizations'))
  })

  it('profile menu shows the account and offers sign-out; admin area only for admins', async () => {
    const user = userEvent.setup()
    renderAt('/app')
    await user.click(await screen.findByRole('button', { name: 'Account menu for Amelia Santos' }))
    expect(screen.getByText('amelia@example.com')).toBeInTheDocument()
    expect(screen.getByRole('menuitem', { name: 'My profile' })).toHaveAttribute('href', '/app/profile')
    expect(screen.getByRole('menuitem', { name: 'Settings' })).toHaveAttribute('href', '/app/settings')
    expect(screen.getByRole('menuitem', { name: 'Sign out' })).toBeInTheDocument()
    expect(screen.queryByRole('menuitem', { name: 'Platform admin' })).not.toBeInTheDocument()
  })

  it('signing out leaves the protected area and ends the session', async () => {
    const user = userEvent.setup()
    const router = renderAt('/app')
    await user.click(await screen.findByRole('button', { name: /Account menu for/ }))
    await user.click(screen.getByRole('menuitem', { name: 'Sign out' }))
    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
    expect((await screen.findAllByRole('link', { name: 'Sign in' })).length).toBeGreaterThan(0)
  })
})

describe('protected routes', () => {
  it.each(['/app', '/app/wishlist', '/app/events/abc/chat', '/admin', '/app/settings'])(
    'redirects a guest from %s to the login page and remembers where they were going',
    async (path) => {
      signedOut()
      const router = renderAt(path)
      expect(await screen.findByRole('heading', { level: 1, name: 'Sign in' })).toBeInTheDocument()
      expect(router.state.location.pathname).toBe('/login')
      expect(new URLSearchParams(router.state.location.search).get('next')).toBe(path)
    },
  )

  it('shows a loading state, not protected content, while the session is being restored', async () => {
    vi.mocked(refreshSession).mockReturnValue(new Promise(() => {}))
    renderAt('/app')
    expect(await screen.findByText('Loading your account…')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: /Hello/ })).not.toBeInTheDocument()
  })

  it('keeps ordinary users out of the admin area', async () => {
    renderAt('/admin')
    expect(await screen.findByRole('heading', { name: 'You don’t have access to this area' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Platform overview' })).not.toBeInTheDocument()
  })

  it('tells signed-in users with an unverified email to verify it', async () => {
    signedInAs('USER', { emailVerified: false })
    renderAt('/app')
    expect(await screen.findByText('Verify your email to join events')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Resend verification email' })).toBeInTheDocument()
  })

  it('does not show the verification banner to verified users', async () => {
    renderAt('/app')
    await screen.findByRole('heading', { level: 1, name: 'Hello, Amelia Santos' })
    expect(screen.queryByText('Verify your email to join events')).not.toBeInTheDocument()
  })

  it('sends a signed-in user from the login page straight to where they were heading', async () => {
    const router = renderAt('/login?next=%2Fapp%2Fwishlist')
    expect(await screen.findByRole('heading', { level: 1, name: 'Wishlist' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/app/wishlist')
  })
})
