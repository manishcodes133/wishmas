/**
 * Keeps a URL fragment (a join link's `#t=<token>`) across the sign-in detour without putting it in a
 * query string, where it would reach server logs and history. Session storage: this tab only, gone
 * when it closes, and read at most once.
 */
const KEY = 'wishmas.pendingFragment'
const MAX_AGE_MS = 30 * 60 * 1000

export function stashFragment(pathname: string, hash: string) {
  if (!/^#t=/.test(hash)) return
  try {
    sessionStorage.setItem(KEY, JSON.stringify({ pathname, hash, at: Date.now() }))
  } catch {
    // Storage unavailable (private mode quota): the person can open the link again after signing in.
  }
}

export function takeStashedFragment(pathname: string): string | undefined {
  try {
    const raw = sessionStorage.getItem(KEY)
    if (!raw) return undefined
    sessionStorage.removeItem(KEY)
    const saved = JSON.parse(raw) as { pathname?: string; hash?: string; at?: number }
    if (saved.pathname !== pathname || typeof saved.hash !== 'string' || !saved.at || Date.now() - saved.at > MAX_AGE_MS) return undefined
    return saved.hash
  } catch {
    return undefined
  }
}
