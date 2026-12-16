import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider } from '@/components/feedback/Toast'
import { ApiClientError } from '@/services/apiClient'
import { refreshSession, resetSessionForTests } from '@/services/session'
import { routes } from '@/routes/router'
import { AuthProvider } from './AuthProvider'
import * as api from './api'

vi.mock('@/services/session', async (importOriginal) => ({ ...(await importOriginal<typeof import('@/services/session')>()), refreshSession: vi.fn() }))
vi.mock('./api', async (importOriginal) => ({ ...(await importOriginal<typeof import('./api')>()), login: vi.fn(), register: vi.fn(), forgotPassword: vi.fn() }))

const guest = () => vi.mocked(refreshSession).mockRejectedValue(new ApiClientError({ status: 401, code: 'UNAUTHENTICATED', message: 'none' }))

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
  vi.clearAllMocks()
  guest()
})

describe('login page', () => {
  it('validates before calling the API', async () => {
    const user = userEvent.setup()
    renderAt('/login')
    await user.click(await screen.findByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Enter your email address')).toBeInTheDocument()
    expect(api.login).not.toHaveBeenCalled()
  })

  it('shows the server error without revealing which field was wrong', async () => {
    vi.mocked(api.login).mockRejectedValue(new ApiClientError({ status: 401, code: 'INVALID_CREDENTIALS', message: 'Invalid email or password' }))
    const user = userEvent.setup()
    renderAt('/login')
    await user.type(await screen.findByLabelText(/^Email/), 'a@example.com')
    await user.type(screen.getByLabelText(/^Password/), 'wrong-password')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument()
  })
})

describe('register page', () => {
  it('blocks mismatched passwords and missing terms on the client', async () => {
    const user = userEvent.setup()
    renderAt('/signup')
    await user.type(await screen.findByLabelText(/^Full name/), 'Amelia Santos')
    await user.type(screen.getByLabelText(/^Email/), 'amelia@example.com')
    await user.type(screen.getByLabelText(/^Password/), 'correct horse battery')
    await user.type(screen.getByLabelText(/^Confirm password/), 'something else entirely')
    await user.click(screen.getByRole('button', { name: 'Create account' }))
    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument()
    expect(screen.getByText('You must accept the terms to create an account')).toBeInTheDocument()
    expect(api.register).not.toHaveBeenCalled()
  })

  it('shows the check-your-email state after a successful registration', async () => {
    vi.mocked(api.register).mockResolvedValue({ email: 'amelia@example.com' } as never)
    const user = userEvent.setup()
    renderAt('/signup')
    await user.type(await screen.findByLabelText(/^Full name/), 'Amelia Santos')
    await user.type(screen.getByLabelText(/^Email/), 'amelia@example.com')
    await user.type(screen.getByLabelText(/^Password/), 'correct horse battery')
    await user.type(screen.getByLabelText(/^Confirm password/), 'correct horse battery')
    await user.click(screen.getByLabelText('I accept the Wishmas terms of use'))
    await user.click(screen.getByRole('button', { name: 'Create account' }))
    expect(await screen.findByText('Check your email')).toBeInTheDocument()
    await waitFor(() => expect(api.register).toHaveBeenCalledTimes(1))
  })

  it('shows a duplicate-email error from the server', async () => {
    vi.mocked(api.register).mockRejectedValue(new ApiClientError({ status: 409, code: 'CONFLICT', message: 'An account with this email already exists' }))
    const user = userEvent.setup()
    renderAt('/signup')
    await user.type(await screen.findByLabelText(/^Full name/), 'Amelia Santos')
    await user.type(screen.getByLabelText(/^Email/), 'amelia@example.com')
    await user.type(screen.getByLabelText(/^Password/), 'correct horse battery')
    await user.type(screen.getByLabelText(/^Confirm password/), 'correct horse battery')
    await user.click(screen.getByLabelText('I accept the Wishmas terms of use'))
    await user.click(screen.getByRole('button', { name: 'Create account' }))
    expect(await screen.findByText('An account with this email already exists. Try signing in instead.')).toBeInTheDocument()
  })
})

describe('forgot password page', () => {
  it('shows the same neutral confirmation whatever the server says', async () => {
    vi.mocked(api.forgotPassword).mockResolvedValue({ message: 'ok' })
    const user = userEvent.setup()
    renderAt('/forgot-password')
    await user.type(await screen.findByLabelText(/^Email/), 'nobody@example.com')
    await user.click(screen.getByRole('button', { name: /send|reset/i }))
    expect(await screen.findByText(/if an account exists/i)).toBeInTheDocument()
  })
})
