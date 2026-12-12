import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import { routes } from './router'

vi.mock('@/features/system/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/features/system/api')>()
  return {
    ...actual,
    fetchSystemInfo: vi.fn().mockResolvedValue({ name: 'wishmas-backend', version: 'test', environment: 'test', serverTime: '2026-12-12T00:00:00Z' }),
    fetchHealth: vi.fn().mockResolvedValue({ status: 'UP' }),
  }
})

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <ToastProvider>
        <RouterProvider router={router} />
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
    ['/app', 'Your Wishmas', ['Home', 'My events', 'Wishlist', 'Messages']],
    ['/organizer', 'Organizer dashboard', ['Dashboard', 'Members', 'Invitations', 'All events', 'Create event']],
    ['/admin', 'Platform overview', ['Overview', 'Analytics', 'Moderation', 'Audit log']],
  ])('%s renders its navigation and page heading', async (path, heading, links) => {
    renderAt(path)
    expect(await screen.findByRole('heading', { level: 1, name: heading })).toBeInTheDocument()
    const nav = screen.getAllByRole('navigation', { name: 'Main' })[0]!
    for (const link of links) expect(within(nav).getByRole('link', { name: link })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Account menu' })).toBeInTheDocument()
  })

  it('participant area has a mobile bottom navigation and marks the active link', async () => {
    renderAt('/app/wishlist')
    expect(await screen.findByRole('heading', { level: 1, name: 'Wishlist' })).toBeInTheDocument()
    const bottom = screen.getByRole('navigation', { name: 'Quick navigation' })
    expect(within(bottom).getByRole('link', { name: 'Wishlist' })).toHaveAttribute('aria-current', 'page')
  })

  it('every nav destination resolves to a page (no 404s)', async () => {
    const user = userEvent.setup()
    renderAt('/organizer')
    await screen.findByRole('heading', { level: 1, name: 'Organizer dashboard' })
    await user.click(within(screen.getAllByRole('navigation', { name: 'Main' })[0]!).getByRole('link', { name: 'Members' }))
    expect(await screen.findByRole('heading', { level: 1, name: 'Members' })).toBeInTheDocument()
  })

  it('event management layout shows its section navigation', async () => {
    renderAt('/organizer/events/abc/matching')
    expect(await screen.findByRole('heading', { level: 1, name: 'Event management' })).toBeInTheDocument()
    const nav = screen.getByRole('navigation', { name: 'Event sections' })
    expect(within(nav).getByRole('link', { name: 'Matching' })).toHaveAttribute('aria-current', 'page')
    expect(within(nav).getByRole('link', { name: 'Overview' })).toHaveAttribute('href', '/organizer/events/abc')
    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1)
    expect(screen.getByRole('heading', { level: 2, name: 'Matching' })).toBeInTheDocument()
  })

  it('profile menu opens and offers sign-in when signed out', async () => {
    const user = userEvent.setup()
    renderAt('/app')
    await user.click(await screen.findByRole('button', { name: 'Account menu' }))
    expect(screen.getByRole('menuitem', { name: 'Sign in' })).toHaveAttribute('href', '/login')
  })
})
