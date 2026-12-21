import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { GroupBadge, SectionBadge, StatusBadge } from './badge'
import { ErrorSummary } from './feedback'

describe('badges', () => {
  it('labels prescription status and missing decisions', () => {
    const { rerender } = render(<StatusBadge status="SUBMITTED" />)
    expect(screen.getByText('Awaiting approval')).toBeInTheDocument()
    rerender(<StatusBadge status={null} />)
    expect(screen.getByText('No decision yet')).toBeInTheDocument()
  })
  it('describes the PTH section and group in words, not colour alone', () => {
    render(
      <>
        <SectionBadge section="HIGH" />
        <GroupBadge group={1} />
      </>,
    )
    expect(screen.getByText('PTH above target')).toBeInTheDocument()
    expect(screen.getByText(/Group 1/)).toBeInTheDocument()
  })
})

describe('ErrorSummary', () => {
  it('renders nothing without errors', () => {
    const { container } = render(<ErrorSummary errors={{}} />)
    expect(container).toBeEmptyDOMElement()
  })
  it('lists each error as a link to its field and takes focus', () => {
    render(<ErrorSummary errors={{ pth: 'Enter iPTH' }} labels={{ pth: 'iPTH' }} />)
    const alert = screen.getByRole('alert')
    expect(alert).toHaveFocus()
    expect(screen.getByRole('link', { name: 'iPTH: Enter iPTH' })).toHaveAttribute('href', '#pth')
  })
})
