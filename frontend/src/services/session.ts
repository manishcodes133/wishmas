import type { AuthSession } from '@/features/auth/types'

/**
 * In-memory session store.
 *
 * The access token lives ONLY in this module-level variable: never in localStorage,
 * sessionStorage, cookies or React state that could be serialized. A page reload therefore drops
 * it, and the app silently gets a new one from the HttpOnly refresh cookie (see AuthProvider).
 * An XSS payload can still make requests while the page is open, but it cannot exfiltrate a
 * long-lived credential, because the refresh token is unreadable by scripts.
 */

export type SessionEvent = { type: 'refreshed'; session: AuthSession } | { type: 'expired' }
type Listener = (event: SessionEvent) => void
type Refresher = () => Promise<AuthSession>

let accessToken: string | null = null
let refresher: Refresher | null = null
let inFlight: Promise<AuthSession> | null = null
const listeners = new Set<Listener>()

export function getAccessToken(): string | null {
  return accessToken
}

export function setAccessToken(token: string | null): void {
  accessToken = token
}

/** Registered once by the API client, which owns the HTTP transport. */
export function setRefresher(fn: Refresher): void {
  refresher = fn
}

export function onSessionEvent(listener: Listener): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

function emit(event: SessionEvent): void {
  for (const listener of listeners) listener(event)
}

/**
 * Exchanges the refresh cookie for a new access token. Single-flight: concurrent callers (several
 * requests failing at once, React StrictMode's double effect) share one network call, which matters
 * because refresh tokens rotate and each one can be used only once.
 */
export function refreshSession(): Promise<AuthSession> {
  if (!refresher) return Promise.reject(new Error('Session refresher is not configured'))
  inFlight ??= refresher()
    .then((session) => {
      accessToken = session.accessToken
      emit({ type: 'refreshed', session })
      return session
    })
    .catch((error: unknown) => {
      accessToken = null
      throw error
    })
    .finally(() => {
      inFlight = null
    })
  return inFlight
}

/** The session is over (refresh refused): forget the token and tell the UI to sign the user out. */
export function expireSession(): void {
  accessToken = null
  emit({ type: 'expired' })
}

/** Test helper: reset module state between tests. */
export function resetSessionForTests(): void {
  accessToken = null
  inFlight = null
  listeners.clear()
}
