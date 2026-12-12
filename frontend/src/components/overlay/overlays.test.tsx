import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { ConfirmDialog } from './ConfirmDialog'
import { Dialog } from './Dialog'
import { DropdownMenu } from './DropdownMenu'
import { Tooltip } from './Tooltip'

function DialogHarness() {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button onClick={() => setOpen(true)}>Open</button>
      <Dialog open={open} onClose={() => setOpen(false)} title="Invite people" description="Send invitations">
        <input aria-label="Emails" />
      </Dialog>
    </>
  )
}

describe('Dialog', () => {
  it('opens with an accessible name, closes on Escape and restores focus', async () => {
    const user = userEvent.setup()
    render(<DialogHarness />)
    const trigger = screen.getByRole('button', { name: 'Open' })
    await user.click(trigger)

    const dialog = screen.getByRole('dialog', { name: 'Invite people' })
    expect(dialog).toHaveAccessibleDescription('Send invitations')

    dialog.dispatchEvent(new Event('cancel', { cancelable: true })) // what the browser fires on Escape
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(trigger).toHaveFocus()
  })

  it('closes with the close button', async () => {
    const user = userEvent.setup()
    render(<DialogHarness />)
    await user.click(screen.getByRole('button', { name: 'Open' }))
    await user.click(screen.getByRole('button', { name: 'Close dialog' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })
})

describe('ConfirmDialog', () => {
  it('focuses cancel first and calls onConfirm', async () => {
    const onConfirm = vi.fn()
    const user = userEvent.setup()
    render(<ConfirmDialog open onClose={() => {}} onConfirm={onConfirm} title="Delete event?" tone="danger" confirmLabel="Delete" />)
    expect(screen.getByRole('button', { name: 'Cancel' })).toHaveFocus()
    await user.click(screen.getByRole('button', { name: 'Delete' }))
    expect(onConfirm).toHaveBeenCalledOnce()
  })

  it('blocks dismissal while pending', () => {
    render(<ConfirmDialog open onClose={() => {}} onConfirm={() => {}} title="Delete?" isPending />)
    expect(screen.getByRole('button', { name: 'Cancel' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Confirm' })).toHaveAttribute('aria-busy', 'true')
  })
})

describe('DropdownMenu', () => {
  it('supports the keyboard menu-button pattern', async () => {
    const onEdit = vi.fn()
    const user = userEvent.setup()
    render(
      <MemoryRouter>
        <DropdownMenu
          items={[
            { label: 'Edit', onSelect: onEdit },
            { label: 'Archive', disabled: true },
            { type: 'separator' },
            { label: 'Delete', tone: 'danger' },
          ]}
          trigger={(props) => (
            <button type="button" {...props}>
              Actions
            </button>
          )}
        />
      </MemoryRouter>,
    )
    const trigger = screen.getByRole('button', { name: 'Actions' })
    trigger.focus()
    await user.keyboard('{ArrowDown}')

    expect(trigger).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('menuitem', { name: 'Edit' })).toHaveFocus()

    await user.keyboard('{ArrowDown}') // skips the disabled item
    expect(screen.getByRole('menuitem', { name: 'Delete' })).toHaveFocus()

    await user.keyboard('{Escape}')
    await waitFor(() => expect(screen.queryByRole('menu')).not.toBeInTheDocument())
    expect(trigger).toHaveFocus()

    await user.click(trigger)
    await user.click(screen.getByRole('menuitem', { name: 'Edit' }))
    expect(onEdit).toHaveBeenCalledOnce()
  })
})

describe('Tooltip', () => {
  it('describes its trigger and shows on focus', async () => {
    const user = userEvent.setup()
    render(
      <Tooltip content="Share this event">
        <button type="button" aria-label="Share" />
      </Tooltip>,
    )
    await user.tab()
    expect(screen.getByRole('tooltip')).toHaveTextContent('Share this event')
    expect(screen.getByRole('button', { name: 'Share' })).toHaveAccessibleDescription('Share this event')
  })
})
