import { z } from 'zod'

/** Same ceiling as the server's default; the server enforces its own (configurable) limit. */
export const MAX_RECIPIENTS = 20

const emailCheck = z.email()

export interface ParsedEmails {
  /** Valid, lower-cased, de-duplicated addresses in the order typed. */
  valid: string[]
  invalid: string[]
  duplicates: number
}

/** Splits pasted text on commas, semicolons, spaces and line breaks, and sorts addresses into valid / invalid. */
export function parseEmails(text: string): ParsedEmails {
  const seen = new Set<string>()
  const valid: string[] = []
  const invalid: string[] = []
  let duplicates = 0
  for (const raw of text.split(/[\s,;]+/)) {
    const email = raw.trim().toLowerCase()
    if (!email) continue
    if (email.length > 254 || !emailCheck.safeParse(email).success) {
      if (!invalid.includes(raw.trim())) invalid.push(raw.trim())
      continue
    }
    if (seen.has(email)) {
      duplicates++
      continue
    }
    seen.add(email)
    valid.push(email)
  }
  return { valid, invalid, duplicates }
}

export const inviteSchema = z
  .object({
    emailsText: z.string(),
    role: z.enum(['ADMIN', 'MEMBER']),
    delivery: z.enum(['EMAIL', 'LINK']),
    message: z
      .string()
      .trim()
      .max(500, 'Keep the message under 500 characters')
      .regex(/^[^<>\p{Cc}]*(?:[\r\n]+[^<>\p{Cc}]*)*$/u, 'Message contains invalid characters'),
  })
  .superRefine((value, ctx) => {
    const { valid, invalid } = parseEmails(value.emailsText)
    if (invalid.length > 0) {
      ctx.addIssue({ code: 'custom', path: ['emailsText'], message: `Not a valid email address: ${invalid.slice(0, 3).join(', ')}${invalid.length > 3 ? '…' : ''}` })
    } else if (valid.length === 0) {
      ctx.addIssue({ code: 'custom', path: ['emailsText'], message: 'Enter at least one email address' })
    } else if (valid.length > MAX_RECIPIENTS) {
      ctx.addIssue({ code: 'custom', path: ['emailsText'], message: `You can invite up to ${MAX_RECIPIENTS} people at a time` })
    }
  })
export type InviteValues = z.infer<typeof inviteSchema>

/** The same masking the server applies, so the page can tell early whether the signed-in account is the invited one. */
export function maskEmail(email: string): string {
  const at = email.indexOf('@')
  return at < 1 ? '***' : `${email[0]}***${email.slice(at)}`
}
