import { z } from 'zod'
import { apiClient } from '@/services/apiClient'

/** Runtime-validated so a backend contract change surfaces as a clear error, not undefined values. */
export const systemInfoSchema = z.object({
  name: z.string(),
  version: z.string(),
  environment: z.string(),
  serverTime: z.string(),
})
export type SystemInfo = z.infer<typeof systemInfoSchema>

export const healthSchema = z.object({
  status: z.string(),
  components: z.record(z.string(), z.object({ status: z.string() }).loose()).optional(),
})
export type Health = z.infer<typeof healthSchema>

export async function fetchSystemInfo(): Promise<SystemInfo> {
  const { data } = await apiClient.get<unknown>('/api/v1/system/info')
  return systemInfoSchema.parse(data)
}

export async function fetchHealth(): Promise<Health> {
  // Actuator answers 503 with the same body when DOWN; treat that as data, not an error.
  const { data } = await apiClient.get<unknown>('/actuator/health', {
    validateStatus: (status) => status === 200 || status === 503,
  })
  return healthSchema.parse(data)
}
