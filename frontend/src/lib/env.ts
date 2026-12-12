import { z } from 'zod'

/**
 * Validated build-time configuration. Only VITE_* variables reach the browser, so nothing in here
 * may be secret. A misconfiguration fails fast at startup instead of producing confusing requests.
 */
const envSchema = z.object({
  VITE_API_BASE_URL: z
    .union([z.literal(''), z.url()])
    .optional()
    .transform((value) => (value ?? '').replace(/\/+$/, '')),
  MODE: z.string(),
  DEV: z.boolean(),
})

const parsed = envSchema.safeParse(import.meta.env)

if (!parsed.success) {
  throw new Error(`Invalid frontend environment configuration: ${z.prettifyError(parsed.error)}`)
}

export const env = {
  /** Empty string means "same origin" (the Vite dev proxy or a production reverse proxy). */
  apiBaseUrl: parsed.data.VITE_API_BASE_URL,
  mode: parsed.data.MODE,
  isDev: parsed.data.DEV,
} as const
