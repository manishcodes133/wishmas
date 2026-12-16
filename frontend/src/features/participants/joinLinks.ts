const INVITATION = /^\/invitations\/([^/?#]+)\/?$/
const EVENT_JOIN = /^\/app\/events\/([0-9a-f-]{36})\/join\/?$/i

/**
 * Turns a pasted Wishmas link into its in-app route:
 * - an organization invitation, `/invitations/<token>`
 * - an event join link, `/app/events/<id>/join#t=<token>`
 *
 * Only the path and fragment are used, so a link copied from any Wishmas host works. Nothing is sent
 * anywhere from here: the target page does the checking.
 */
export function parseWishmasLink(raw: string): { pathname: string; hash?: string } | null {
  const text = raw.trim()
  if (!text) return null
  let url: URL
  try {
    url = new URL(text, window.location.origin)
  } catch {
    return null
  }
  const invitation = INVITATION.exec(url.pathname)
  if (invitation) return { pathname: `/invitations/${invitation[1]}` }
  const join = EVENT_JOIN.exec(url.pathname)
  if (join && /^#t=[^&]+/.test(url.hash)) return { pathname: `/app/events/${join[1]}/join`, hash: url.hash }
  return null
}
