import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { describe, expect, it } from 'vitest'
import { shouldRetry } from '@/app/queryClient'
import { ApiClientError, toApiClientError } from './apiClient'

function axiosErrorWithResponse(status: number, data: unknown, headers: Record<string, string> = {}): AxiosError {
  const config = { headers: new AxiosHeaders() }
  const response = { status, data, headers, config, statusText: '' } as AxiosResponse
  return new AxiosError('failed', 'ERR_BAD_RESPONSE', config, null, response)
}

describe('toApiClientError', () => {
  it('maps a backend ApiError body, including field errors and request id', () => {
    const error = toApiClientError(
      axiosErrorWithResponse(400, {
        timestamp: '2026-12-12T00:00:00Z',
        status: 400,
        code: 'VALIDATION_FAILED',
        message: 'Request validation failed',
        path: '/api/v1/events',
        requestId: 'req-12345678',
        errors: [{ field: 'name', message: 'must not be blank' }],
      }),
    )
    expect(error).toBeInstanceOf(ApiClientError)
    expect(error.status).toBe(400)
    expect(error.code).toBe('VALIDATION_FAILED')
    expect(error.fieldErrors).toEqual([{ field: 'name', message: 'must not be blank' }])
    expect(error.requestId).toBe('req-12345678')
    expect(error.isClientError).toBe(true)
  })

  it('handles a non-ApiError body using the X-Request-Id header', () => {
    const error = toApiClientError(axiosErrorWithResponse(502, '<html>Bad gateway</html>', { 'x-request-id': 'hdr-12345678' }))
    expect(error.code).toBe('UNKNOWN_ERROR')
    expect(error.status).toBe(502)
    expect(error.requestId).toBe('hdr-12345678')
  })

  it('maps a request without a response to NETWORK_ERROR', () => {
    const error = toApiClientError(new AxiosError('Network Error', AxiosError.ERR_NETWORK))
    expect(error.code).toBe('NETWORK_ERROR')
    expect(error.status).toBe(0)
  })

  it('maps a timeout to TIMEOUT', () => {
    expect(toApiClientError(new AxiosError('timeout', AxiosError.ECONNABORTED)).code).toBe('TIMEOUT')
  })
})

describe('shouldRetry', () => {
  it('never retries client errors', () => {
    expect(shouldRetry(0, new ApiClientError({ status: 404, code: 'RESOURCE_NOT_FOUND', message: 'x' }))).toBe(false)
  })

  it('retries transient failures a limited number of times', () => {
    const transient = new ApiClientError({ status: 0, code: 'NETWORK_ERROR', message: 'x' })
    expect(shouldRetry(0, transient)).toBe(true)
    expect(shouldRetry(2, transient)).toBe(false)
  })
})
