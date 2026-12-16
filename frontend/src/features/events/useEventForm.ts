import type { UseFormReturn } from 'react-hook-form'
import type { z } from 'zod'
import { useZodForm } from '@/lib/form'
import { eventSchema, type EventValues } from './schema'

export type EventForm = UseFormReturn<EventValues, unknown, z.output<typeof eventSchema>>

export function useEventForm(defaultValues: EventValues): EventForm {
  return useZodForm(eventSchema, { defaultValues, mode: 'onTouched' })
}
