import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { Pagination } from './Pagination'
import { Tab, TabList, TabPanel, Tabs } from './Tabs'

describe('Tabs', () => {
  it('moves selection with arrow keys and shows the matching panel', async () => {
    const user = userEvent.setup()
    render(
      <Tabs defaultValue="a">
        <TabList label="Sections">
          <Tab value="a">Alpha</Tab>
          <Tab value="b">Beta</Tab>
          <Tab value="c" disabled>
            Gamma
          </Tab>
        </TabList>
        <TabPanel value="a">Panel A</TabPanel>
        <TabPanel value="b">Panel B</TabPanel>
      </Tabs>,
    )
    expect(screen.getByRole('tab', { name: 'Alpha' })).toHaveAttribute('aria-selected', 'true')
    expect(screen.getByRole('tabpanel', { name: 'Alpha' })).toHaveTextContent('Panel A')

    await user.click(screen.getByRole('tab', { name: 'Alpha' }))
    await user.keyboard('{ArrowRight}')
    expect(screen.getByRole('tab', { name: 'Beta' })).toHaveFocus()
    expect(screen.getByRole('tabpanel', { name: 'Beta' })).toHaveTextContent('Panel B')

    await user.keyboard('{ArrowRight}') // wraps, skipping the disabled tab
    expect(screen.getByRole('tab', { name: 'Alpha' })).toHaveAttribute('aria-selected', 'true')
  })
})

describe('Pagination', () => {
  it('marks the current page and navigates', async () => {
    const onPageChange = vi.fn()
    const user = userEvent.setup()
    render(<Pagination page={0} totalPages={3} onPageChange={onPageChange} totalItems={45} pageSize={20} />)
    expect(screen.getByRole('button', { name: 'Page 1' })).toHaveAttribute('aria-current', 'page')
    expect(screen.getByRole('button', { name: 'Previous page' })).toBeDisabled()
    expect(screen.getByRole('navigation', { name: 'Pagination' })).toHaveTextContent('Showing 1–20 of 45')
    await user.click(screen.getByRole('button', { name: 'Next page' }))
    expect(onPageChange).toHaveBeenCalledWith(1)
  })
})
