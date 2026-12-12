import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { EmptyState } from './EmptyState'
import { ProgressBar, Stepper } from './Progress'
import { SkeletonCard, SkeletonGroup } from './Skeleton'
import { ToastProvider } from './Toast'
import { useToast } from './useToast'

function ToastButton() {
  const toast = useToast()
  return <button onClick={() => toast.success('Wishlist saved', 'Your Secret Santa can see it')}>Save</button>
}

describe('Toast', () => {
  it('announces a toast and dismisses it', async () => {
    const user = userEvent.setup()
    render(
      <ToastProvider>
        <ToastButton />
      </ToastProvider>,
    )
    await user.click(screen.getByRole('button', { name: 'Save' }))
    const region = screen.getByRole('list', { name: 'Notifications' })
    expect(region).toHaveAttribute('aria-live', 'polite')
    expect(region).toHaveTextContent('Wishlist saved')

    await user.click(screen.getByRole('button', { name: 'Dismiss notification' }))
    await waitFor(() => expect(region).not.toHaveTextContent('Wishlist saved'))
  })
})

describe('loading and empty states', () => {
  it('skeleton groups announce loading once and hide placeholders', () => {
    const { container } = render(
      <SkeletonGroup label="Loading events…">
        <SkeletonCard />
      </SkeletonGroup>,
    )
    expect(screen.getByRole('status')).toHaveTextContent('Loading events…')
    expect(container.querySelector('[aria-hidden="true"]')).toBeInTheDocument()
  })

  it('empty state renders title, description and action', () => {
    render(<EmptyState title="No events yet" description="Create one" action={<button>Create</button>} />)
    expect(screen.getByRole('heading', { name: 'No events yet' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Create' })).toBeInTheDocument()
  })
})

describe('progress', () => {
  it('exposes progressbar values', () => {
    render(<ProgressBar label="Setup" value={3} max={4} />)
    const bar = screen.getByRole('progressbar', { name: 'Setup' })
    expect(bar).toHaveAttribute('aria-valuenow', '3')
    expect(bar).toHaveAttribute('aria-valuemax', '4')
  })

  it('marks the current step', () => {
    render(<Stepper currentIndex={1} steps={[{ id: 'a', label: 'Invite' }, { id: 'b', label: 'Draw' }]} />)
    expect(screen.getByText('Draw').closest('li')).toHaveAttribute('aria-current', 'step')
    expect(screen.getByText('(complete)')).toBeInTheDocument()
  })
})
