import { ApiClientError } from '@/services/apiClient'

/** A message that is safe and useful to show for a failed auth request. */
export function describeAuthError(error: unknown): string {
  if (error instanceof ApiClientError) {
    switch (error.code) {
      case 'RATE_LIMITED':
        return 'Too many attempts. Please wait a minute and try again.'
      case 'NETWORK_ERROR':
        return 'We can’t reach the server. Check your connection and try again.'
      case 'TIMEOUT':
        return 'The server took too long to respond. Please try again.'
      case 'INTERNAL_ERROR':
      case 'UNKNOWN_ERROR':
        return 'Something went wrong on our side. Please try again in a moment.'
      default:
        return error.message
    }
  }
  return 'Something went wrong. Please try again.'
}
