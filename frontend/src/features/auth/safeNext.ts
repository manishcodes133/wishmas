/**
 * Validates a post-login return path from the `?next=` query parameter. Only same-site absolute
 * paths are allowed: anything else (other origins, protocol-relative `//host`, `javascript:`) falls
 * back to the default, so the login page cannot be used as an open redirect.
 */
export function safeNextPath(next: string | null | undefined, fallback = '/app'): string {
  if (!next || !next.startsWith('/') || next.startsWith('//') || next.includes('\\')) return fallback
  // Never bounce back to an auth page.
  if (/^\/(login|signup|forgot-password|reset-password|verify-email)(\/|\?|$)/.test(next)) return fallback
  return next
}
