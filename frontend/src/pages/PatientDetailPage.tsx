import { useQuery } from '@tanstack/react-query'
import { Activity, FlaskConical, Pencil } from 'lucide-react'
import { Link, useParams } from 'react-router'
import { PageHeader } from '@/components/layout/AppShell'
import { GroupBadge, SectionBadge, StatusBadge } from '@/components/ui/badge'
import { ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get } from '@/lib/api'
import { formatDate, formatNumber } from '@/lib/format'
import type { PatientDetail, Visit } from '@/lib/types'

export function PatientDetailPage() {
  const { patientId } = useParams()
  const patient = useQuery({ queryKey: ['patient', patientId], queryFn: () => get<PatientDetail>(`/api/patients/${patientId}`) })
  const visits = useQuery({ queryKey: ['visits', patientId], queryFn: () => get<Visit[]>(`/api/patients/${patientId}/visits`) })

  if (patient.isPending) return <Spinner />
  if (patient.isError) return <Alert tone="error" title="Patient not available">{errorMessage(patient.error)}</Alert>
  const p = patient.data
  const history = [...(visits.data ?? [])].reverse()

  return (
    <>
      <PageHeader
        title={p.fullName}
        back={<Link to="/patients">← Patients</Link>}
        description={
          <span>
            {p.mrn} · {p.age} years · {p.sex.charAt(0) + p.sex.slice(1).toLowerCase()} · Hemodialysis
          </span>
        }
        actions={
          <>
            <ButtonLink to={`/patients/${p.id}/edit`} variant="outline">
              <Pencil className="size-4" aria-hidden /> Edit details
            </ButtonLink>
            <ButtonLink to={`/patients/${p.id}/trends`} variant="outline">
              <Activity className="size-4" aria-hidden /> Lab trends
            </ButtonLink>
            <ButtonLink to={`/patients/${p.id}/visits/new`}>
              <FlaskConical className="size-4" aria-hidden /> New visit & labs
            </ButtonLink>
          </>
        }
      />

      {p.latestVisit && (
        <Card className="mb-6">
          <CardContent className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <p className="m-0 text-xs font-bold tracking-wide text-muted uppercase">Latest visit</p>
              <p className="m-0 text-lg font-bold">{formatDate(p.latestVisit.visitDate)}</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <GroupBadge group={p.latestVisit.group} />
              <SectionBadge section={p.latestVisit.pthSection} />
              <StatusBadge status={p.latestVisit.prescriptionStatus} />
            </div>
            <ButtonLink to={`/visits/${p.latestVisit.visitId}/review`} variant="secondary">
              Review latest visit
            </ButtonLink>
          </CardContent>
        </Card>
      )}

      <Card>
        <CardHeader>
          <CardTitle>Laboratory history</CardTitle>
        </CardHeader>
        {visits.isPending && <Spinner className="p-6" />}
        {visits.isError && <Alert tone="error" className="m-6">{errorMessage(visits.error)}</Alert>}
        {visits.isSuccess && history.length === 0 && (
          <CardContent>
            <EmptyState title="No visits yet" action={<ButtonLink to={`/patients/${p.id}/visits/new`}>Enter first results</ButtonLink>}>
              Enter the first dated laboratory results to see the group, protocol suggestions and trends.
            </EmptyState>
          </CardContent>
        )}
        {history.length > 0 && (
          <Table>
            <caption className="sr-only">Visits, newest first</caption>
            <thead>
              <tr>
                <Th>Visit</Th>
                <Th className="text-right">iPTH</Th>
                <Th className="text-right">Corr. Ca</Th>
                <Th className="text-right">P</Th>
                <Th className="text-right">Alb</Th>
                <Th className="text-right">LAR</Th>
                <Th>Echo</Th>
                <Th>Assessment</Th>
                <Th>Decision</Th>
                <Th className="text-right">Actions</Th>
              </tr>
            </thead>
            <tbody>
              {history.map((v) => (
                <tr key={v.id} className="hover:bg-paper">
                  <Td className="font-bold whitespace-nowrap">{formatDate(v.visitDate)}</Td>
                  <Td className="text-right">{formatNumber(v.pth, 0)}</Td>
                  <Td className="text-right">{formatNumber(v.correctedCalcium, 2)}</Td>
                  <Td className="text-right">{formatNumber(v.phosphate)}</Td>
                  <Td className="text-right">{formatNumber(v.albumin)}</Td>
                  <Td className="text-right">{formatNumber(v.larScore)}</Td>
                  <Td>{v.echoResult === 'POSITIVE' ? 'Positive' : 'Negative'}</Td>
                  <Td>
                    <div className="flex flex-wrap gap-1">
                      <GroupBadge group={v.group} />
                      <SectionBadge section={v.pthSection} />
                    </div>
                  </Td>
                  <Td>
                    <StatusBadge status={v.prescriptionStatus} />
                  </Td>
                  <Td className="text-right whitespace-nowrap">
                    <Link to={`/visits/${v.id}/review`} className="font-bold">
                      Review
                    </Link>
                    {v.prescriptionStatus !== 'APPROVED' && (
                      <>
                        {' · '}
                        <Link to={`/visits/${v.id}/edit`}>Correct</Link>
                      </>
                    )}
                  </Td>
                </tr>
              ))}
            </tbody>
          </Table>
        )}
      </Card>
      <p className="mt-3 text-xs text-muted">
        Units: iPTH pg/mL · corrected calcium and phosphate mg/dL · albumin g/dL · LAR = Kauppila score (0–24).
      </p>
    </>
  )
}
