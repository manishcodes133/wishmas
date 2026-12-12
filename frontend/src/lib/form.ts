import { zodResolver } from '@hookform/resolvers/zod'
import { useForm, type FieldValues, type Path, type UseFormProps, type UseFormReturn } from 'react-hook-form'
import type { z } from 'zod'
import type { ApiClientError } from '@/services/apiClient'

/**
 * React Hook Form wired to a Zod schema: the single way forms are built in Wishmas, so client-side
 * validation rules live next to the type they produce.
 */
export function useZodForm<TSchema extends z.ZodType<FieldValues, FieldValues>>(
  schema: TSchema,
  options?: Omit<UseFormProps<z.input<TSchema>, unknown, z.output<TSchema>>, 'resolver'>,
): UseFormReturn<z.input<TSchema>, unknown, z.output<TSchema>> {
  return useForm<z.input<TSchema>, unknown, z.output<TSchema>>({
    mode: 'onTouched',
    ...options,
    resolver: zodResolver(schema),
  })
}

/** Copies backend validation errors (ApiError.errors) onto the matching form fields. */
export function applyServerFieldErrors<T extends FieldValues>(
  form: Pick<UseFormReturn<T>, 'setError'>,
  error: ApiClientError,
): boolean {
  for (const violation of error.fieldErrors) {
    form.setError(violation.field as Path<T>, { type: 'server', message: violation.message })
  }
  return error.fieldErrors.length > 0
}
