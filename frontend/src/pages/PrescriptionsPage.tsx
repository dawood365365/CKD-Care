import { useQuery } from '@tanstack/react-query'
import { Link, useSearchParams } from 'react-router'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { StatusBadge } from '@/components/ui/badge'
import { Card } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get } from '@/lib/api'
import { formatDate, formatDateTime } from '@/lib/format'
import type { QueueEntry } from '@/lib/types'
import { cn } from '@/lib/utils'

export function PrescriptionsPage() {
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const scope = params.get('scope') === 'mine' ? 'mine' : 'review'
  const q = useQuery({ queryKey: ['prescriptions', scope], queryFn: () => get<QueueEntry[]>(`/api/prescriptions?scope=${scope}`) })
  const attending = user?.role === 'ATTENDING'

  const tabs = [
    { id: 'review', label: attending ? 'Awaiting my approval' : 'Awaiting approval' },
    { id: 'mine', label: 'My drafts & returned' },
  ]

  return (
    <>
      <PageHeader
        title="Prescriptions"
        description={attending ? 'Approve or return prescriptions submitted by junior doctors.' : 'Track drafts you have written and their approval status.'}
      />
      <div role="tablist" aria-label="Prescription lists" className="mb-4 flex gap-1 border-b border-line">
        {tabs.map((t) => (
          <button
            key={t.id}
            role="tab"
            aria-selected={scope === t.id}
            onClick={() => setParams(t.id === 'mine' ? { scope: 'mine' } : {})}
            className={cn(
              '-mb-px cursor-pointer border-b-2 bg-transparent px-4 py-2 text-[15px] font-bold',
              scope === t.id ? 'border-brand text-nav' : 'border-transparent text-muted hover:text-ink',
            )}
          >
            {t.label}
          </button>
        ))}
      </div>

      {q.isPending && <Spinner />}
      {q.isError && <Alert tone="error">{errorMessage(q.error)}</Alert>}
      {q.isSuccess && q.data.length === 0 && (
        <EmptyState title={scope === 'review' ? 'Nothing waiting for approval' : 'No open drafts'}>
          {scope === 'review' ? 'Submitted prescriptions will appear here.' : 'Drafts you save from a visit review appear here until they are approved.'}
        </EmptyState>
      )}
      {q.isSuccess && q.data.length > 0 && (
        <Card>
          <Table>
            <caption className="sr-only">{tabs.find((t) => t.id === scope)?.label}</caption>
            <thead>
              <tr>
                <Th>Patient</Th>
                <Th>Visit</Th>
                <Th>Author</Th>
                <Th>Status</Th>
                <Th>Updated</Th>
                <Th className="text-right">Action</Th>
              </tr>
            </thead>
            <tbody>
              {q.data.map((e) => (
                <tr key={e.id} className="hover:bg-paper">
                  <Td>
                    <p className="m-0 font-bold">{e.patientName}</p>
                    <p className="m-0 text-xs text-muted">{e.patientMrn}</p>
                  </Td>
                  <Td>{formatDate(e.visitDate)}</Td>
                  <Td>{e.authorName}</Td>
                  <Td>
                    <StatusBadge status={e.status} />
                    {e.returnNote && e.status === 'RETURNED' && <p className="m-0 mt-1 max-w-xs text-xs text-muted">“{e.returnNote}”</p>}
                  </Td>
                  <Td className="whitespace-nowrap">{formatDateTime(e.submittedAt ?? e.updatedAt)}</Td>
                  <Td className="text-right">
                    {e.status === 'DRAFT' || e.status === 'RETURNED' ? (
                      <Link to={`/visits/${e.visitId}/prescription`} className="font-bold">
                        Continue editing
                      </Link>
                    ) : (
                      <Link to={`/prescriptions/${e.id}`} className="font-bold">
                        {attending && e.status === 'SUBMITTED' ? 'Review' : 'Open'}
                      </Link>
                    )}
                  </Td>
                </tr>
              ))}
            </tbody>
          </Table>
        </Card>
      )}
    </>
  )
}
