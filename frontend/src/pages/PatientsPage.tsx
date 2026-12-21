import { useQuery } from '@tanstack/react-query'
import { Search, UserPlus } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { PageHeader } from '@/components/layout/AppShell'
import { GroupBadge, SectionBadge, StatusBadge } from '@/components/ui/badge'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Input, Label } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get } from '@/lib/api'
import { formatDate } from '@/lib/format'
import type { PatientSummary } from '@/lib/types'

export function PatientsPage() {
  const [params, setParams] = useSearchParams()
  const query = params.get('q') ?? ''
  const [text, setText] = useState(query)
  const q = useQuery({
    queryKey: ['patients', query],
    queryFn: () => get<PatientSummary[]>(`/api/patients?q=${encodeURIComponent(query)}`),
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setParams(text.trim() ? { q: text.trim() } : {})
  }

  return (
    <>
      <PageHeader
        title="Patients"
        description="Search by name or unique patient ID (MRN)."
        actions={
          <ButtonLink to="/patients/new">
            <UserPlus className="size-4" aria-hidden /> Register patient
          </ButtonLink>
        }
      />
      <Card className="mb-6">
        <CardContent>
          <form onSubmit={submit} role="search" className="flex flex-col gap-2 sm:flex-row sm:items-end">
            <div className="flex flex-1 flex-col gap-1.5">
              <Label htmlFor="patient-search">Name or MRN</Label>
              <Input id="patient-search" value={text} onChange={(e) => setText(e.target.value)} placeholder="e.g. MRN-1003 or Farooq" />
            </div>
            <div className="flex gap-2">
              <Button type="submit">
                <Search className="size-4" aria-hidden /> Search
              </Button>
              {query && (
                <Button
                  variant="outline"
                  onClick={() => {
                    setText('')
                    setParams({})
                  }}
                >
                  Show all
                </Button>
              )}
            </div>
          </form>
        </CardContent>
      </Card>

      {q.isPending && <Spinner />}
      {q.isError && <Alert tone="error" title="Search failed">{errorMessage(q.error)}</Alert>}
      {q.isSuccess && q.data.length === 0 && (
        <EmptyState
          title="No matching patients"
          action={<ButtonLink to="/patients/new" variant="outline">Register a new patient</ButtonLink>}
        >
          Try another name or MRN, or register a new patient.
        </EmptyState>
      )}
      {q.isSuccess && q.data.length > 0 && (
        <Card>
          <Table>
            <caption className="sr-only">Patients{query ? ` matching ${query}` : ''}</caption>
            <thead>
              <tr>
                <Th>Patient</Th>
                <Th>Age / sex</Th>
                <Th>Last visit</Th>
                <Th>Clinical state</Th>
                <Th>Decision</Th>
                <Th className="text-right">Action</Th>
              </tr>
            </thead>
            <tbody>
              {q.data.map((p) => (
                <tr key={p.id} className="hover:bg-paper">
                  <Td>
                    <p className="m-0 font-bold">{p.fullName}</p>
                    <p className="m-0 text-xs text-muted">{p.mrn}</p>
                  </Td>
                  <Td>
                    {p.age} · {p.sex.charAt(0) + p.sex.slice(1).toLowerCase()}
                  </Td>
                  <Td>{formatDate(p.latestVisit?.visitDate)}</Td>
                  <Td>
                    <div className="flex flex-wrap gap-1">
                      <GroupBadge group={p.latestVisit?.group} />
                      <SectionBadge section={p.latestVisit?.pthSection} />
                      {!p.latestVisit && <span className="text-muted">No visits</span>}
                    </div>
                  </Td>
                  <Td>{p.latestVisit ? <StatusBadge status={p.latestVisit.prescriptionStatus} /> : '—'}</Td>
                  <Td className="text-right">
                    <Link to={`/patients/${p.id}`} className="font-bold" aria-label={`Open ${p.fullName}`}>
                      Open
                    </Link>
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
