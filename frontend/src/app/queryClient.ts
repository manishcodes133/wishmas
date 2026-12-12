import { QueryClient } from '@tanstack/react-query'
import { ApiClientError } from '@/services/apiClient'

const MAX_RETRIES = 2

/** Retry only transient failures; a 4xx will not succeed on retry. */
export function shouldRetry(failureCount: number, error: unknown): boolean {
  if (error instanceof ApiClientError && error.isClientError) return false
  return failureCount < MAX_RETRIES
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        retry: shouldRetry,
        refetchOnWindowFocus: false,
      },
      mutations: {
        retry: false,
      },
    },
  })
}
