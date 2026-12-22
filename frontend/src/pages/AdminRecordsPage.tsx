import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Search } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { PageHeader } from '@/components/layout/AppShell'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Input, Label } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get, post } from '@/lib/api'
import { formatDate } from '@/lib/format'

interface AdminPatientRow {
  id: number
  mrn: string
  fullName: string
  archived: boolean
}
interface AdminVisitRow {
  id: number
  visitDate: string
  archived: boolean
}

function Visits({ patient }: { patient: AdminPatientRow }) {
  const queryClient = useQueryClient()
  const q = useQuery({ queryKey: ['admin-visits', patient.id], queryFn: () => get<AdminVisitRow[]>(`/api/admin/patients/${patient.id}/visits`) })
  const archive = useMutation({
    mutationFn: (id: number) => post(`/api/admin/visits/${id}/archive`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin-visits', patient.id] })
      toast.success('Visit archived')
    },
    onError: (e) => toast.error(errorMessage(e)),
  })
  return (
    <Card>
      <CardHeader>
        <CardTitle>Visits · {patient.fullName}</CardTitle>
      </CardHeader>
      <CardContent>
        {q.isPending && <Spinner />}
        {q.isError && <Alert tone="error">{errorMessage(q.error)}</Alert>}
        {q.isSuccess && q.data.length === 0 && <p className="m-0 text-sm text-muted">No visits.</p>}
        {q.isSuccess && q.data.length > 0 && (
          <ul className="m-0 flex list-none flex-col gap-2 p-0">
            {q.data.map((v) => (
              <li key={v.id} className="flex items-center justify-between gap-3 text-sm">
                <span>{formatDate(v.visitDate)}</span>
                {v.archived ? (
                  <Badge>Archived</Badge>
                ) : (
                  <Button
                    size="sm"
                    variant="outline"
                    disabled={archive.isPending}
                    onClick={() => {
                      if (window.confirm(`Archive the visit of ${formatDate(v.visitDate)}? It will be hidden from clinicians.`)) archive.mutate(v.id)
                    }}
                  >
                    Archive
                  </Button>
                )}
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  )
}

export function AdminRecordsPage() {
  const queryClient = useQueryClient()
  const [text, setText] = useState('')
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<AdminPatientRow | null>(null)
  const q = useQuery({
    queryKey: ['admin-patients', query],
    queryFn: () => get<AdminPatientRow[]>(`/api/admin/patients?q=${encodeURIComponent(query)}`),
  })

  const toggle = useMutation({
    mutationFn: (p: AdminPatientRow) => post<AdminPatientRow>(`/api/admin/patients/${p.id}/${p.archived ? 'restore' : 'archive'}`),
    onSuccess: (p) => {
      queryClient.invalidateQueries({ queryKey: ['admin-patients'] })
      queryClient.invalidateQueries({ queryKey: ['overview'] })
      toast.success(`${p.fullName} ${p.archived ? 'archived' : 'restored'}`)
    },
    onError: (e) => toast.error(errorMessage(e)),
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setQuery(text.trim())
  }

  return (
    <>
      <PageHeader
        title="Records"
        description="Archive records entered by mistake. Archived records are hidden from clinicians but kept for audit; patients can be restored."
      />
      <Card className="mb-6">
        <CardContent>
          <form onSubmit={submit} role="search" className="flex flex-col gap-2 sm:flex-row sm:items-end">
            <div className="flex flex-1 flex-col gap-1.5">
              <Label htmlFor="admin-search">Name or MRN</Label>
              <Input id="admin-search" value={text} onChange={(e) => setText(e.target.value)} />
            </div>
            <Button type="submit">
              <Search className="size-4" aria-hidden /> Search
            </Button>
          </form>
        </CardContent>
      </Card>

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        <div>
          {q.isPending && <Spinner />}
          {q.isError && <Alert tone="error">{errorMessage(q.error)}</Alert>}
          {q.isSuccess && q.data.length === 0 && <EmptyState title="No patients found" />}
          {q.isSuccess && q.data.length > 0 && (
            <Card>
              <Table>
                <caption className="sr-only">Patient records</caption>
                <thead>
                  <tr>
                    <Th>Patient</Th>
                    <Th>Status</Th>
                    <Th className="text-right">Actions</Th>
                  </tr>
                </thead>
                <tbody>
                  {q.data.map((p) => (
                    <tr key={p.id} className={selected?.id === p.id ? 'bg-pale' : undefined}>
                      <Td>
                        <p className="m-0 font-bold">{p.fullName}</p>
                        <p className="m-0 text-xs text-muted">{p.mrn}</p>
                      </Td>
                      <Td>{p.archived ? <Badge>Archived</Badge> : <Badge tone="success">Active</Badge>}</Td>
                      <Td className="text-right whitespace-nowrap">
                        <div className="flex justify-end gap-2">
                          <Button size="sm" variant="ghost" onClick={() => setSelected(p)}>
                            Visits
                          </Button>
                          <Button
                            size="sm"
                            variant={p.archived ? 'secondary' : 'outline'}
                            disabled={toggle.isPending}
                            onClick={() => {
                              if (p.archived || window.confirm(`Archive ${p.fullName} (${p.mrn})? Clinicians will no longer see this patient.`)) toggle.mutate(p)
                            }}
                          >
                            {p.archived ? 'Restore' : 'Archive'}
                          </Button>
                        </div>
                      </Td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            </Card>
          )}
        </div>
        <div>{selected ? <Visits key={selected.id} patient={selected} /> : <EmptyState title="Select a patient">Choose “Visits” to archive a single visit.</EmptyState>}</div>
      </div>
    </>
  )
}
