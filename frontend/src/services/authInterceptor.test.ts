import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient, CLIENT_HEADER } from './apiClient'
import { getAccessToken, onSessionEvent, refreshSession, resetSessionForTests, setAccessToken, type SessionEvent } from './session'

type Reply = { status: number; data?: unknown }
const user = { id: 'u1', email: 'a@example.com', fullName: 'A', effectiveName: 'A', emailVerified: true, role: 'USER' }
const session = (token: string) => ({ accessToken: token, tokenType: 'Bearer', expiresIn: 900, user })

/** Routes every request through a scripted handler so the real interceptors run without a network. */
function script(handler: (config: InternalAxiosRequestConfig) => Reply | Promise<Reply>) {
  const calls: InternalAxiosRequestConfig[] = []
  const adapter: AxiosAdapter = async (config) => {
    calls.push(config)
    const reply = await handler(config)
    const response = { data: reply.data ?? {}, status: reply.status, statusText: '', headers: {}, config }
    if (reply.status >= 400) throw new AxiosError('failed', 'ERR_BAD_RESPONSE', config, null, response)
    return response
  }
  apiClient.defaults.adapter = adapter
  return calls
}

const auth = (config: InternalAxiosRequestConfig) => config.headers.get('Authorization')

describe('access token handling', () => {
  const original = apiClient.defaults.adapter
  beforeEach(() => resetSessionForTests())
  afterEach(() => {
    apiClient.defaults.adapter = original
  })

  it('attaches the bearer token to API calls but not to public auth endpoints', async () => {
    setAccessToken('tok-1')
    const calls = script(() => ({ status: 200 }))
    await apiClient.get('/api/v1/users/me')
    await apiClient.post('/api/v1/auth/login', {})
    expect(auth(calls[0]!)).toBe('Bearer tok-1')
    expect(auth(calls[1]!)).toBeFalsy()
  })

  it('sends the CSRF client header on refresh and logout only', async () => {
    const calls = script(() => ({ status: 200, data: session('tok-2') }))
    await refreshSession()
    await apiClient.post('/api/v1/auth/logout')
    await apiClient.get('/api/v1/users/me')
    expect(calls[0]!.headers.get(CLIENT_HEADER)).toBe('web')
    expect(calls[1]!.headers.get(CLIENT_HEADER)).toBe('web')
    expect(calls[2]!.headers.get(CLIENT_HEADER)).toBeFalsy()
  })

  it('refreshes once on a 401 and replays the original request with the new token', async () => {
    setAccessToken('expired')
    let me = 0
    const calls = script((config) => {
      if (config.url?.endsWith('/auth/refresh')) return { status: 200, data: session('fresh') }
      return me++ === 0 ? { status: 401, data: { code: 'UNAUTHENTICATED', message: 'expired' } } : { status: 200, data: { ok: true } }
    })
    const res = await apiClient.get('/api/v1/users/me')
    expect(res.data).toEqual({ ok: true })
    expect(calls.map((c) => c.url)).toEqual(['/api/v1/users/me', '/api/v1/auth/refresh', '/api/v1/users/me'])
    expect(auth(calls[2]!)).toBe('Bearer fresh')
    expect(getAccessToken()).toBe('fresh')
  })

  it('shares one refresh between concurrent 401s (refresh tokens are single use)', async () => {
    setAccessToken('expired')
    const seen = new Set<string>()
    const calls = script(async (config) => {
      if (config.url?.endsWith('/auth/refresh')) {
        await new Promise((r) => setTimeout(r, 10))
        return { status: 200, data: session('fresh') }
      }
      const key = `${config.url}|${auth(config)}`
      if (auth(config) === 'Bearer expired') return { status: 401, data: { code: 'UNAUTHENTICATED', message: 'x' } }
      seen.add(key)
      return { status: 200 }
    })
    await Promise.all([apiClient.get('/api/v1/a'), apiClient.get('/api/v1/b'), apiClient.get('/api/v1/c')])
    expect(calls.filter((c) => c.url?.endsWith('/auth/refresh'))).toHaveLength(1)
    expect(seen.size).toBe(3)
  })

  it('ends the session when the refresh is refused, and does not loop', async () => {
    setAccessToken('expired')
    const events: SessionEvent[] = []
    onSessionEvent((e) => events.push(e))
    const calls = script((config) =>
      config.url?.endsWith('/auth/refresh')
        ? { status: 401, data: { code: 'UNAUTHENTICATED', message: 'no session' } }
        : { status: 401, data: { code: 'UNAUTHENTICATED', message: 'expired' } },
    )
    await expect(apiClient.get('/api/v1/users/me')).rejects.toMatchObject({ status: 401 })
    expect(events).toEqual([{ type: 'expired' }])
    expect(getAccessToken()).toBeNull()
    expect(calls).toHaveLength(2)
  })

  it('does not sign the user out when the refresh fails for a network reason', async () => {
    setAccessToken('expired')
    const events: SessionEvent[] = []
    onSessionEvent((e) => events.push(e))
    script((config) => {
      if (config.url?.endsWith('/auth/refresh')) throw new AxiosError('Network Error', AxiosError.ERR_NETWORK)
      return { status: 401, data: { code: 'UNAUTHENTICATED', message: 'expired' } }
    })
    await expect(apiClient.get('/api/v1/users/me')).rejects.toBeDefined()
    expect(events).toEqual([])
  })

  it('never tries to refresh when a login attempt itself returns 401', async () => {
    const calls = script(() => ({ status: 401, data: { code: 'INVALID_CREDENTIALS', message: 'Invalid email or password' } }))
    await expect(apiClient.post('/api/v1/auth/login', {})).rejects.toMatchObject({ code: 'INVALID_CREDENTIALS' })
    expect(calls).toHaveLength(1)
  })

  it('keeps tokens out of web storage', async () => {
    const spy = vi.spyOn(Storage.prototype, 'setItem')
    script(() => ({ status: 200, data: session('secret-token') }))
    await refreshSession()
    expect(spy).not.toHaveBeenCalled()
    expect(JSON.stringify({ ...localStorage })).not.toContain('secret-token')
    expect(JSON.stringify({ ...sessionStorage })).not.toContain('secret-token')
    spy.mockRestore()
  })
})
