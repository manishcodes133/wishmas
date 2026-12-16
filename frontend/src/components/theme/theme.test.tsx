import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { ThemeProvider } from './ThemeProvider'
import { ThemeToggle } from './ThemeToggle'

describe('day / night mode', () => {
  beforeEach(() => {
    localStorage.clear()
    document.documentElement.classList.remove('dark')
  })

  it('switches to night mode, remembers it, and switches back', async () => {
    const user = userEvent.setup()
    render(
      <ThemeProvider>
        <ThemeToggle />
      </ThemeProvider>,
    )
    await user.click(screen.getByRole('button', { name: 'Switch to night mode' }))
    expect(document.documentElement).toHaveClass('dark')
    expect(localStorage.getItem('wishmas-theme')).toBe('dark')

    await user.click(screen.getByRole('button', { name: 'Switch to day mode' }))
    expect(document.documentElement).not.toHaveClass('dark')
    expect(localStorage.getItem('wishmas-theme')).toBe('light')
  })

  it('starts in night mode when the page was already marked dark', () => {
    document.documentElement.classList.add('dark')
    render(
      <ThemeProvider>
        <ThemeToggle />
      </ThemeProvider>,
    )
    expect(screen.getByRole('button', { name: 'Switch to day mode' })).toBeInTheDocument()
  })
})
