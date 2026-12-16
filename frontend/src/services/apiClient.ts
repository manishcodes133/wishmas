import axios, { AxiosError, type AxiosInstance } from 'axios'
import type { AuthSession } from '@/features/auth/types'
import { env } from '@/lib/env'
import type { ApiErrorBody, FieldViolation } from '@/types/api'
import { expireSession, getAccessToken, refreshSession, setRefresher } from './session'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** Set once a request has been replayed after a token refresh, so it is never replayed twice. */
    _retried?: boolean
  }
}

/** Header the backend requires on cookie-authenticated endpoints (CSRF defence). */
export const CLIENT_HEADER = 'X-Wishmas-Client'

/** Codes produced on the client when no ApiError body is available. */
export type ClientErrorCode = 'NETWORK_ERROR' | 'TIMEOUT' | 'UNKNOWN_ERROR'

/**
 * The only error type feature code needs to handle. Every failed request is normalized into it,
 * whether the backend answered with an ApiError body, an unexpected body, or not at all.
 */
export class ApiClientError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: FieldViolation[]
  readonly requestId: string | undefined

  constructor(params: {
    status: number
    code: string
    message: string
    fieldErrors?: FieldViolation[]
    requestId?: string
  }) {
    super(params.message)
    this.name = 'ApiClientError'
    this.status = params.status
    this.code = params.code
    this.fieldErrors = params.fieldErrors ?? []
    this.requestId = params.requestId
  }

  get isClientError(): boolean {
    return this.status >= 400 && this.status < 500
  }
}

function isApiErrorBody(data: unknown): data is ApiErrorBody {
  return (
    typeof data === 'object' &&
    data !== null &&
    typeof (data as ApiErrorBody).code === 'string' &&
    typeof (data as ApiErrorBody).message === 'string'
  )
}

export function toApiClientError(error: unknown): ApiClientError {
  if (error instanceof ApiClientError) return error

  if (axios.isAxiosError(error)) {
    const axiosError = error as AxiosError<unknown>
    const response = axiosError.response
    if (response) {
      const requestId = response.headers?.['x-request-id'] as string | undefined
      if (isApiErrorBody(response.data)) {
        return new ApiClientError({
          status: response.status,
          code: response.data.code,
          message: response.data.message,
          fieldErrors: response.data.errors,
          requestId: response.data.requestId ?? requestId,
        })
      }
      return new ApiClientError({
        status: response.status,
        code: 'UNKNOWN_ERROR' satisfies ClientErrorCode,
        message: `Request failed with status ${response.status}`,
        requestId,
      })
    }
    if (axiosError.code === AxiosError.ECONNABORTED || axiosError.code === AxiosError.ETIMEDOUT) {
      return new ApiClientError({ status: 0, code: 'TIMEOUT', message: 'The server took too long to respond' })
    }
    return new ApiClientError({ status: 0, code: 'NETWORK_ERROR', message: 'Unable to reach the server' })
  }

  return new ApiClientError({
    status: 0,
    code: 'UNKNOWN_ERROR',
    message: error instanceof Error ? error.message : 'Unexpected error',
  })
}

const AUTH_PREFIX = '/api/v1/auth/'

/**
 * Public auth endpoints never carry (or need) an access token and must never trigger a refresh.
 * `change-password` is the one authenticated endpoint under the same prefix.
 */
function isPublicAuthEndpoint(url: string | undefined): boolean {
  if (!url) return false
  const path = url.startsWith('http') ? new URL(url).pathname : url
  return path.startsWith(AUTH_PREFIX) && !path.endsWith('/change-password')
}

function usesRefreshCookie(url: string | undefined): boolean {
  return !!url && (url.endsWith('/auth/refresh') || url.endsWith('/auth/logout'))
}

function createApiClient(): AxiosInstance {
  const client = axios.create({
    baseURL: env.apiBaseUrl,
    timeout: 15_000,
    headers: { Accept: 'application/json' },
    // Sends the HttpOnly refresh cookie when the API is on another origin (ignored same-origin).
    withCredentials: true,
  })

  client.interceptors.request.use((config) => {
    const token = getAccessToken()
    if (token && !isPublicAuthEndpoint(config.url)) {
      config.headers.set('Authorization', `Bearer ${token}`)
    }
    if (usesRefreshCookie(config.url)) {
      config.headers.set(CLIENT_HEADER, 'web')
    }
    return config
  })

  client.interceptors.response.use(
    (response) => response,
    async (error: unknown) => {
      if (axios.isAxiosError(error) && error.response?.status === 401 && error.config) {
        const original = error.config
        // An expired access token: renew it once and replay the request transparently.
        if (!original._retried && !isPublicAuthEndpoint(original.url) && getAccessToken() !== null) {
          try {
            await refreshSession()
          } catch (refreshError) {
            const failure = toApiClientError(refreshError)
            // Only a definitive refusal ends the session; a network blip does not sign anyone out.
            if (failure.status === 401 || failure.status === 403) expireSession()
            throw toApiClientError(error)
          }
          return client.request({ ...original, _retried: true })
        }
      }
      const normalized = toApiClientError(error)
      // A suspended account is signed out at once (the server rejects every further request).
      if (normalized.status === 403 && normalized.code === 'ACCOUNT_SUSPENDED' && getAccessToken() !== null) expireSession()
      throw normalized
    },
  )

  setRefresher(async () => {
    const { data } = await client.post<AuthSession>(`${AUTH_PREFIX}refresh`)
    return data
  })

  return client
}

/** Shared HTTP client. Feature `api.ts` modules use this; components never call it directly. */
export const apiClient = createApiClient()
