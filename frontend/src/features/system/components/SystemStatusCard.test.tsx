import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiClientError } from '@/services/apiClient'
import * as api from '../api'
import { SystemStatusCard } from './SystemStatusCard'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof api>()
  return { ...actual, fetchSystemInfo: vi.fn(), fetchHealth: vi.fn() }
})

function renderCard() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <SystemStatusCard />
    </QueryClientProvider>,
  )
}

describe('SystemStatusCard', () => {
  beforeEach(() => vi.resetAllMocks())

  it('shows backend info and component health', async () => {
    vi.mocked(api.fetchSystemInfo).mockResolvedValue({
      name: 'wishmas-backend',
      version: '0.0.1-SNAPSHOT',
      environment: 'local',
      serverTime: '2026-12-12T10:00:00Z',
    })
    vi.mocked(api.fetchHealth).mockResolvedValue({
      status: 'UP',
      components: { db: { status: 'UP' }, redis: { status: 'UP' } },
    })

    renderCard()

    expect(await screen.findByText('wishmas-backend')).toBeInTheDocument()
    expect(screen.getByText('local')).toBeInTheDocument()
    expect(await screen.findByText('db')).toBeInTheDocument()
    expect(screen.getByText('redis')).toBeInTheDocument()
  })

  it('shows an error state with the request id when the API is unreachable', async () => {
    vi.mocked(api.fetchSystemInfo).mockRejectedValue(
      new ApiClientError({ status: 0, code: 'NETWORK_ERROR', message: 'Unable to reach the server', requestId: 'req-abc' }),
    )
    vi.mocked(api.fetchHealth).mockRejectedValue(new Error('down'))

    renderCard()

    expect(await screen.findByText('Cannot reach the Wishmas API')).toBeInTheDocument()
    expect(screen.getByText('Unable to reach the server')).toBeInTheDocument()
    expect(screen.getByText('Reference: req-abc')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })
})
