import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it } from 'vitest'
import { PatientFormPage } from './PatientFormPage'

function renderPage() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/patients/new']}>
        <Routes>
          <Route path="/patients/new" element={<PatientFormPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('PatientFormPage', () => {
  it('validates required fields before calling the API', async () => {
    renderPage()
    await userEvent.click(screen.getByRole('button', { name: 'Create patient' }))
    expect(await screen.findByText('There is a problem')).toBeInTheDocument()
    expect(screen.getAllByText('Enter the medical record number').length).toBeGreaterThan(0)
    expect(screen.getByLabelText(/Patient ID/)).toHaveAttribute('aria-invalid', 'true')
  })

  it('rejects MRNs with unsupported characters', async () => {
    renderPage()
    await userEvent.type(screen.getByLabelText(/Patient ID/), 'MRN 12/3')
    await userEvent.click(screen.getByRole('button', { name: 'Create patient' }))
    expect((await screen.findAllByText('MRN may contain letters, numbers and dashes only')).length).toBeGreaterThan(0)
  })
})
