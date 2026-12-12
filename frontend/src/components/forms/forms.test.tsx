import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it } from 'vitest'
import { Checkbox } from './Checkbox'
import { DateTimeField } from './DateTimeField'
import { FileUpload } from './FileUpload'
import { SelectField } from './SelectField'
import { TextareaField } from './TextareaField'
import { TextField } from './TextField'

describe('form controls accessibility', () => {
  it('associates labels, hints and errors with every control', () => {
    render(
      <>
        <TextField label="Event name" hint="Shown to participants" error="Required" required />
        <TextareaField label="Message" />
        <SelectField label="Currency" options={[{ value: 'EUR', label: 'Euro' }]} />
        <DateTimeField label="Deadline" mode="date" />
        <Checkbox label="Send reminders" description="Email only" />
      </>,
    )
    const name = screen.getByLabelText(/Event name/)
    expect(name).toHaveAccessibleDescription('Shown to participants Required')
    expect(name).toHaveAttribute('aria-invalid', 'true')
    expect(name).toBeRequired()
    expect(screen.getByLabelText('Message').tagName).toBe('TEXTAREA')
    expect(screen.getByLabelText('Currency').tagName).toBe('SELECT')
    expect(screen.getByLabelText('Deadline')).toHaveAttribute('type', 'date')
    expect(screen.getByRole('checkbox', { name: /Send reminders/ })).toHaveAccessibleDescription('Email only')
  })

  it('shows a live character counter', async () => {
    render(<TextareaField label="Bio" maxLength={20} showCount />)
    await userEvent.type(screen.getByLabelText('Bio'), 'Hello')
    expect(screen.getByText('5 / 20')).toBeInTheDocument()
  })
})

function UploadHarness() {
  const [files, setFiles] = useState<File[]>([])
  return <FileUpload label="Cover image" value={files} onChange={setFiles} accept="image/png" maxSizeBytes={1024} variant="file" />
}

describe('FileUpload', () => {
  it('rejects invalid files, previews valid ones and removes them', async () => {
    const user = userEvent.setup({ applyAccept: false })
    render(<UploadHarness />)
    const input = screen.getByLabelText('Cover image')

    await user.upload(input, new File(['x'.repeat(2048)], 'big.png', { type: 'image/png' }))
    expect(screen.getByRole('alert')).toHaveTextContent('big.png: larger than 1 KB')

    await user.upload(input, new File(['x'], 'doc.pdf', { type: 'application/pdf' }))
    expect(screen.getByRole('alert')).toHaveTextContent('doc.pdf: file type not allowed')

    await user.upload(input, new File(['x'], 'ok.png', { type: 'image/png' }))
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(screen.getByText('ok.png')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Remove ok.png' }))
    expect(screen.queryByText('ok.png')).not.toBeInTheDocument()
  })
})
