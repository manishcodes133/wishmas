import { useEffect } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { Checkbox } from '@/components/forms/Checkbox'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { TextField } from '@/components/forms/TextField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { currencyOptions } from '@/features/events/labels'
import { applyServerFieldErrors, useZodForm } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { itemDefaults, itemSchema, toItemInput } from './schema'
import type { ItemInput, WishlistItem } from './types'
import { priorityLabels } from './labels'

const priorityOptions = (['HIGH', 'MEDIUM', 'LOW'] as const).map((value) => ({ value, label: priorityLabels[value] }))

/** Add or edit one item. Links are optional references; nothing is fetched from the shop. */
export function ItemDialog({
  open,
  onClose,
  item,
  defaultCurrency,
  onSubmit,
  isPending,
  error,
}: {
  open: boolean
  onClose: () => void
  item: WishlistItem | null
  defaultCurrency: string | null
  onSubmit: (input: ItemInput) => void
  isPending: boolean
  error: unknown
}) {
  const form = useZodForm(itemSchema, { defaultValues: itemDefaults(item, defaultCurrency) })
  const { errors } = form.formState
  const hasPrice = form.watch('estimatedPrice').trim() !== ''
  const { reset, setError } = form

  useEffect(() => {
    if (open) reset(itemDefaults(item, defaultCurrency))
  }, [open, item, defaultCurrency, reset])

  useEffect(() => {
    if (error instanceof ApiClientError) applyServerFieldErrors({ setError }, error)
  }, [error, setError])

  const unmapped = error && !(error instanceof ApiClientError && error.fieldErrors.length > 0)
  const submit = form.handleSubmit((values) => onSubmit(toItemInput(values)))

  return (
    <Dialog
      open={open}
      onClose={() => !isPending && onClose()}
      size="lg"
      title={item ? 'Edit item' : 'Add an item'}
      description="Links are just a reference for your Secret Santa — Wishmas doesn’t check prices or buy anything."
      footer={
        <>
          <Button variant="ghost" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button onClick={() => void submit()} isLoading={isPending}>
            {item ? 'Save item' : 'Add item'}
          </Button>
        </>
      }
    >
      <form noValidate onSubmit={(e) => { e.preventDefault(); void submit() }} className="flex flex-col gap-4">
        {!!unmapped && (
          <Alert tone="danger" title="The item couldn’t be saved">
            {describeAuthError(error)}
          </Alert>
        )}
        <TextField label="What would you like?" required maxLength={150} error={errors.productName?.message} {...form.register('productName')} />
        <TextField
          label="Product link"
          optional
          type="url"
          inputMode="url"
          placeholder="https://www.amazon.in/…"
          hint="Any shop: Amazon, Flipkart, Myntra or another."
          error={errors.productUrl?.message}
          {...form.register('productUrl')}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <SelectField label="How much do you want it?" options={priorityOptions} {...form.register('priority')} />
          <TextField label="Category" optional maxLength={60} placeholder="e.g. Books" error={errors.category?.message} {...form.register('category')} />
          <TextField label="Approximate price" optional inputMode="decimal" error={errors.estimatedPrice?.message} {...form.register('estimatedPrice')} />
          {hasPrice && <SelectField label="Currency" options={currencyOptions} error={errors.currency?.message} {...form.register('currency')} />}
        </div>
        <TextareaField label="Details" optional rows={3} maxLength={1000} hint="Colour, size, edition…" error={errors.description?.message} {...form.register('description')} />
        <TextField label="Image link" optional type="url" inputMode="url" placeholder="https://" error={errors.imageUrl?.message} {...form.register('imageUrl')} />
        <TextField label="Note for your Santa" optional maxLength={500} error={errors.notes?.message} {...form.register('notes')} />
        {item && <Checkbox label="I already have this" description="It stays on the list, marked so nobody buys it twice." {...form.register('purchased')} />}
      </form>
    </Dialog>
  )
}
