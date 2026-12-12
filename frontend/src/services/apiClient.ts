import axios, { AxiosError, type AxiosInstance } from 'axios'
import { env } from '@/lib/env'
import type { ApiErrorBody, FieldViolation } from '@/types/api'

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

function createApiClient(): AxiosInstance {
  const client = axios.create({
    baseURL: env.apiBaseUrl,
    timeout: 15_000,
    headers: { Accept: 'application/json' },
  })

  // The auth phase adds a request interceptor here to attach the access token and a response
  // interceptor to refresh it on 401.
  client.interceptors.response.use(
    (response) => response,
    (error: unknown) => Promise.reject(toApiClientError(error)),
  )

  return client
}

/** Shared HTTP client. Feature `api.ts` modules use this; components never call it directly. */
export const apiClient = createApiClient()
