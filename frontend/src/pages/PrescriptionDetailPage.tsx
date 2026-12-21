import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Undo2 } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { toast } from 'sonner'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { StatusBadge } from '@/components/ui/badge'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, Spinner } from '@/components/ui/feedback'
import { Field, Textarea } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { ApiError, errorMessage, get, post } from '@/lib/api'
import { formatDate, formatDateTime, formatNumber, UNITS } from '@/lib/format'
import type { Prescription } from '@/lib/types'

export function PrescriptionDetailPage() {
  const { prescriptionId } = useParams()
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const q = useQuery({ queryKey: ['prescription', prescriptionId], queryFn: () => get<Prescription>(`/api/prescriptions/${prescriptionId}`) })
  const [returning, setReturning] = useState(false)
  const [note, setNote] = useState('')
  const [noteError, setNoteError] = useState<string | null>(null)

  const act = useMutation({
    mutationFn: (kind: 'approve' | 'return') =>
      post<Prescription>(`/api/prescriptions/${prescriptionId}/${kind}`, kind === 'return' ? { note } : undefined),
    onSuccess: (p, kind) => {
      queryClient.setQueryData(['prescription', prescriptionId], p)
      queryClient.invalidateQueries({ queryKey: ['prescriptions'] })
      queryClient.invalidateQueries({ queryKey: ['overview'] })
      queryClient.invalidateQueries({ queryKey: ['review', String(p.visitId)] })
      queryClient.invalidateQueries({ queryKey: ['prescription-for-visit', String(p.visitId)] })
      setReturning(false)
      toast.success(kind === 'approve' ? 'Prescription approved' : 'Returned to the author')
    },
    onError: (e) => {
      if (e instanceof ApiError && e.fieldErrors.note) setNoteError(e.fieldErrors.note)
    },
  })

  if (q.isPending) return <Spinner />
  if (q.isError) return <Alert tone="error" title="Prescription not available">{errorMessage(q.error)}</Alert>
  const p = q.data
  const canDecide = user?.role === 'ATTENDING' && p.status === 'SUBMITTED'
  const canEdit = (p.status === 'DRAFT' || p.status === 'RETURNED') && p.authorId === user?.id

  return (
    <>
      <PageHeader
        title="Prescription"
        back={<Link to="/prescriptions">← Prescriptions</Link>}
        description={
          <span className="flex flex-wrap items-center gap-2">
            <Link to={`/patients/${p.patientId}`}>{p.patientName}</Link> · {p.patientMrn} · visit {formatDate(p.visitDate)} <StatusBadge status={p.status} />
          </span>
        }
        actions={
          <>
            <ButtonLink to={`/visits/${p.visitId}/review`} variant="outline">
              Visit review
            </ButtonLink>
            {canEdit && <ButtonLink to={`/visits/${p.visitId}/prescription`}>Edit draft</ButtonLink>}
          </>
        }
      />

      {p.status === 'APPROVED' && (
        <Alert tone="success" title="Approved" className="mb-6">
          Approved by {p.approverName} on {formatDateTime(p.approvedAt)}. Approved prescriptions cannot be changed.
        </Alert>
      )}
      {p.status === 'RETURNED' && p.returnNote && (
        <Alert tone="warning" title="Returned for changes" className="mb-6">
          {p.returnNote}
        </Alert>
      )}
      {act.isError && !noteError && (
        <Alert tone="error" className="mb-6">
          {errorMessage(act.error)}
        </Alert>
      )}

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        <div className="flex flex-col gap-6">
          <Card>
            <CardHeader>
              <CardTitle>Medications</CardTitle>
            </CardHeader>
            {p.items.length === 0 ? (
              <CardContent>
                <p className="m-0 text-muted">No medications.</p>
              </CardContent>
            ) : (
              <Table>
                <thead>
                  <tr>
                    <Th>Medication</Th>
                    <Th className="text-right">Dose</Th>
                    <Th>Frequency</Th>
                    <Th className="text-right">Per day</Th>
                  </tr>
                </thead>
                <tbody>
                  {p.items.map((i) => (
                    <tr key={i.id}>
                      <Td className="font-bold">{i.drugName}</Td>
                      <Td className="text-right">
                        {formatNumber(i.dose)} {i.unit}
                      </Td>
                      <Td>{i.frequencyLabel}</Td>
                      <Td className="text-right">
                        {formatNumber(i.dailyEquivalent, 2)} {i.unit}
                      </Td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            )}
            <CardContent className="flex flex-wrap gap-x-8 gap-y-2 border-t border-line text-sm">
              <p className="m-0">
                Elemental calcium: <span className="font-bold">{formatNumber(p.elementalCalciumMgPerDay, 0)} mg/day</span>
              </p>
              <p className="m-0">
                Dialysate calcium: <span className="font-bold">{p.dialysateCalcium != null ? `${p.dialysateCalcium} ${UNITS.dialysate}` : 'Not set'}</span>
              </p>
            </CardContent>
            {p.clinicianNote && (
              <CardContent className="border-t border-line text-sm">
                <p className="m-0 text-xs font-bold tracking-wide text-muted uppercase">Note from {p.authorName}</p>
                <p className="m-0 mt-1 whitespace-pre-line">{p.clinicianNote}</p>
              </CardContent>
            )}
          </Card>

          {canDecide && (
            <Card>
              <CardHeader>
                <CardTitle>Decision</CardTitle>
              </CardHeader>
              {returning && (
                <CardContent>
                  <Field id="return-note" label="What needs to change?" error={noteError ?? undefined}>
                    <Textarea
                      id="return-note"
                      rows={3}
                      maxLength={2000}
                      value={note}
                      aria-invalid={noteError ? true : undefined}
                      onChange={(e) => setNote(e.target.value)}
                    />
                  </Field>
                </CardContent>
              )}
              <CardFooter className={returning ? '' : 'border-t-0'}>
                {returning ? (
                  <>
                    <Button variant="outline" onClick={() => setReturning(false)}>
                      Cancel
                    </Button>
                    <Button
                      variant="danger"
                      disabled={act.isPending}
                      onClick={() => {
                        if (!note.trim()) return setNoteError('Explain what needs to change')
                        setNoteError(null)
                        act.mutate('return')
                      }}
                    >
                      <Undo2 className="size-4" aria-hidden /> Return to author
                    </Button>
                  </>
                ) : (
                  <>
                    <Button variant="outline" onClick={() => setReturning(true)}>
                      <Undo2 className="size-4" aria-hidden /> Return with note
                    </Button>
                    <Button disabled={act.isPending} onClick={() => act.mutate('approve')}>
                      <CheckCircle2 className="size-4" aria-hidden /> Approve
                    </Button>
                  </>
                )}
              </CardFooter>
            </Card>
          )}
        </div>

        <div className="flex flex-col gap-6">
          <Card>
            <CardHeader>
              <CardTitle>Protocol suggestion at the time</CardTitle>
            </CardHeader>
            <CardContent className="flex flex-col gap-2 text-sm">
              {p.recommendations.length === 0 && <p className="m-0 text-muted">No suggestion recorded.</p>}
              {p.recommendations.map((r) => (
                <div key={r.target}>
                  <p className={r.applicable ? 'm-0' : 'm-0 text-muted line-through'}>
                    <span className="font-bold">{r.targetLabel}:</span> {r.action.replaceAll('_', ' ').toLowerCase()}
                  </p>
                  {r.note && <p className="m-0 text-xs text-muted">{r.note}</p>}
                </div>
              ))}
            </CardContent>
          </Card>
          <Card>
            <CardHeader>
              <CardTitle>History</CardTitle>
            </CardHeader>
            <CardContent>
              <ol className="m-0 flex list-none flex-col gap-2 p-0 text-sm">
                <li>
                  Drafted by <span className="font-bold">{p.authorName}</span> · {formatDateTime(p.createdAt)}
                </li>
                {p.submittedAt && <li>Submitted · {formatDateTime(p.submittedAt)}</li>}
                {p.approvedAt && (
                  <li>
                    Approved by <span className="font-bold">{p.approverName}</span> · {formatDateTime(p.approvedAt)}
                  </li>
                )}
                <li className="text-muted">Last updated · {formatDateTime(p.updatedAt)}</li>
              </ol>
            </CardContent>
          </Card>
        </div>
      </div>
    </>
  )
}
