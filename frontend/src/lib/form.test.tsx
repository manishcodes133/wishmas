import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { z } from 'zod'
import { Button } from '@/components/ui/Button'
import { TextField } from '@/components/forms/TextField'
import { ApiClientError } from '@/services/apiClient'
import { applyServerFieldErrors, useZodForm } from './form'

const schema = z.object({ name: z.string().trim().min(1, 'Name is required') })

function DemoForm({ onValid }: { onValid: (values: z.output<typeof schema>) => void }) {
  const form = useZodForm(schema, { defaultValues: { name: '' } })
  return (
    <form
      onSubmit={form.handleSubmit((values) => {
        onValid(values)
        applyServerFieldErrors(
          form,
          new ApiClientError({
            status: 400,
            code: 'VALIDATION_FAILED',
            message: 'Request validation failed',
            fieldErrors: [{ field: 'name', message: 'Name is already taken' }],
          }),
        )
      })}
    >
      <TextField label="Name" {...form.register('name')} error={form.formState.errors.name?.message} />
      <Button type="submit">Save</Button>
    </form>
  )
}

describe('useZodForm + TextField', () => {
  it('shows schema errors accessibly and blocks submission', async () => {
    const onValid = vi.fn()
    render(<DemoForm onValid={onValid} />)

    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Name is required')
    expect(screen.getByLabelText('Name')).toHaveAttribute('aria-invalid', 'true')
    expect(onValid).not.toHaveBeenCalled()
  })

  it('submits parsed values and maps server field errors onto fields', async () => {
    const onValid = vi.fn()
    render(<DemoForm onValid={onValid} />)

    await userEvent.type(screen.getByLabelText('Name'), '  Office party  ')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(onValid).toHaveBeenCalledWith({ name: 'Office party' })
    expect(await screen.findByRole('alert')).toHaveTextContent('Name is already taken')
  })
})
