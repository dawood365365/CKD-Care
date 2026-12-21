import { useMutation, useQuery } from '@tanstack/react-query'
import { ArrowDown, ArrowUp, Ban, Equal, FilePenLine, Info, Lightbulb, Users } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { Badge, GroupBadge, SectionBadge, StatusBadge } from '@/components/ui/badge'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, Spinner } from '@/components/ui/feedback'
import { Checkbox, Field, Input } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get, post } from '@/lib/api'
import { actionTone, formatDate, formatNumber, UNITS } from '@/lib/format'
import type { CurrentTreatment, Review, RecommendationItem, Visit } from '@/lib/types'
import { cn } from '@/lib/utils'

const toneIcon = {
  up: <ArrowUp className="size-4" aria-hidden />,
  down: <ArrowDown className="size-4" aria-hidden />,
  stop: <Ban className="size-4" aria-hidden />,
  same: <Equal className="size-4" aria-hidden />,
}
const toneClass = {
  up: 'bg-err-bg text-err',
  down: 'bg-blue-50 text-link',
  stop: 'bg-warn-bg text-warn',
  same: 'bg-pale text-nav',
}

function ItemRow({ item }: { item: RecommendationItem }) {
  const tone = actionTone(item.action)
  return (
    <li className={cn('flex gap-3 px-6 py-3', !item.applicable && 'opacity-70')}>
      <span className={cn('mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-full', item.applicable ? toneClass[tone] : 'bg-slate-100 text-slate-500')}>
        {toneIcon[tone]}
      </span>
      <div className="flex-1">
        <p className="m-0">
          <span className="font-bold">{item.targetLabel}</span>
          {' – '}
          <span className={cn(!item.applicable && 'line-through')}>{item.actionLabel}</span>
          {!item.applicable && (
            <Badge tone="neutral" className="ml-2">
              Not applicable
            </Badge>
          )}
        </p>
        {item.note && <p className="m-0 mt-0.5 text-sm text-muted">{item.note}</p>}
      </div>
    </li>
  )
}

function TreatmentForm({ value, onApply, pending }: { value: CurrentTreatment; onApply: (t: CurrentTreatment) => void; pending: boolean }) {
  const [t, setT] = useState(value)
  const [error, setError] = useState<string | null>(null)
  const submit = (e: FormEvent) => {
    e.preventDefault()
    if (t.cinacalcetMgPerDay < 0 || t.elementalCalciumMgPerDay < 0) return setError('Doses cannot be negative')
    if (t.dialysateCalcium !== null && (t.dialysateCalcium < 1 || t.dialysateCalcium > 2)) return setError('Dialysate calcium must be 1.0–2.0 mmol/L')
    setError(null)
    onApply(t)
  }
  const n = (v: string) => (v === '' ? 0 : Number(v))
  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      {error && <Alert tone="error">{error}</Alert>}
      <div className="grid gap-4 sm:grid-cols-3">
        <Field id="ct-cin" label="Cinacalcet (mg/day)">
          <Input id="ct-cin" type="number" min={0} step={10} value={t.cinacalcetMgPerDay} onChange={(e) => setT({ ...t, cinacalcetMgPerDay: n(e.target.value) })} />
        </Field>
        <Field id="ct-ca" label="Elemental Ca from CPB (mg/day)">
          <Input
            id="ct-ca"
            type="number"
            min={0}
            step={50}
            value={t.elementalCalciumMgPerDay}
            onChange={(e) => setT({ ...t, elementalCalciumMgPerDay: n(e.target.value) })}
          />
        </Field>
        <Field id="ct-dial" label={`Dialysate Ca (${UNITS.dialysate})`} optional>
          <Input
            id="ct-dial"
            type="number"
            min={1}
            max={2}
            step={0.25}
            value={t.dialysateCalcium ?? ''}
            onChange={(e) => setT({ ...t, dialysateCalcium: e.target.value === '' ? null : Number(e.target.value) })}
          />
        </Field>
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        <Checkbox id="ct-cpb" label="Takes calcium-based binder (CPB)" checked={t.takesCpb} onChange={(e) => setT({ ...t, takesCpb: e.target.checked })} />
        <Checkbox id="ct-ncpb" label="Takes non-calcium binder (NCPB)" checked={t.takesNcpb} onChange={(e) => setT({ ...t, takesNcpb: e.target.checked })} />
        <Checkbox id="ct-ctl" label="Takes calcitriol" checked={t.takesCalcitriol} onChange={(e) => setT({ ...t, takesCalcitriol: e.target.checked })} />
        <Checkbox
          id="ct-vda"
          label="Takes vitamin D analog"
          checked={t.takesVitaminDAnalog}
          onChange={(e) => setT({ ...t, takesVitaminDAnalog: e.target.checked })}
        />
      </div>
      <div>
        <Button type="submit" variant="secondary" disabled={pending}>
          {pending ? 'Recalculating…' : 'Recalculate suggestion'}
        </Button>
      </div>
    </form>
  )
}

function CompareTable({ visit, previous }: { visit: Visit; previous: Visit | null }) {
  const rows: [string, string, number | null, number | null | undefined, number][] = [
    ['iPTH', UNITS.pth, visit.pth, previous?.pth, 0],
    ['Corrected calcium', UNITS.calcium, visit.correctedCalcium, previous?.correctedCalcium, 2],
    ['Measured calcium', UNITS.calcium, visit.calcium, previous?.calcium, 1],
    ['Albumin', UNITS.albumin, visit.albumin, previous?.albumin, 1],
    ['Phosphate', UNITS.phosphate, visit.phosphate, previous?.phosphate, 1],
    ['25-OH vitamin D', UNITS.vitaminD25, visit.vitaminD25, previous?.vitaminD25, 0],
    ['LAR score', '0–24', visit.larScore, previous?.larScore, 0],
  ]
  return (
    <Table>
      <caption className="sr-only">Results compared with the previous visit</caption>
      <thead>
        <tr>
          <Th>Test</Th>
          <Th className="text-right">This visit</Th>
          <Th className="text-right">Previous{previous ? ` (${formatDate(previous.visitDate)})` : ''}</Th>
        </tr>
      </thead>
      <tbody>
        {rows.map(([label, unit, cur, prev, d]) => (
          <tr key={label}>
            <Td>
              {label} <span className="text-xs text-muted">{unit}</span>
            </Td>
            <Td className="text-right font-bold">{formatNumber(cur, d)}</Td>
            <Td className="text-right text-muted">{formatNumber(prev, d)}</Td>
          </tr>
        ))}
        <tr>
          <Td>Echocardiogram</Td>
          <Td className="text-right font-bold">{visit.echoResult === 'POSITIVE' ? 'Positive' : 'Negative'}</Td>
          <Td className="text-right text-muted">{previous ? (previous.echoResult === 'POSITIVE' ? 'Positive' : 'Negative') : '—'}</Td>
        </tr>
      </tbody>
    </Table>
  )
}

export function ReviewPage() {
  const { visitId } = useParams()
  const { user } = useAuth()
  const q = useQuery({ queryKey: ['review', visitId], queryFn: () => get<Review>(`/api/visits/${visitId}/review`) })
  const [override, setOverride] = useState<Review | null>(null)
  const [editingTreatment, setEditingTreatment] = useState(false)

  const recalc = useMutation({
    mutationFn: (t: CurrentTreatment) => post<Review>(`/api/visits/${visitId}/review`, t),
    onSuccess: (r) => {
      setOverride(r)
      setEditingTreatment(false)
    },
  })

  if (q.isPending) return <Spinner />
  if (q.isError) return <Alert tone="error" title="Review not available">{errorMessage(q.error)}</Alert>
  const r = override ?? q.data
  const rec = r.recommendation
  const v = r.visit
  const approved = r.prescriptionStatus === 'APPROVED'
  const sc = r.similarCase

  const prescriptionAction =
    approved || (r.prescriptionStatus === 'SUBMITTED' && user?.role === 'ATTENDING') ? (
      <ButtonLink to={`/prescriptions/${r.prescriptionId}`}>View prescription</ButtonLink>
    ) : (
      <ButtonLink to={`/visits/${v.id}/prescription`}>
        <FilePenLine className="size-4" aria-hidden />
        {r.prescriptionId ? 'Open prescription draft' : 'Record prescription'}
      </ButtonLink>
    )

  return (
    <>
      <PageHeader
        title="Visit review"
        back={<Link to={`/patients/${r.patient.id}`}>← {r.patient.fullName}</Link>}
        description={
          <span className="flex flex-wrap items-center gap-2">
            {r.patient.mrn} · visit {formatDate(v.visitDate)} <StatusBadge status={r.prescriptionStatus} />
          </span>
        }
        actions={
          <>
            {!approved && (
              <ButtonLink to={`/visits/${v.id}/edit`} variant="outline">
                Correct results
              </ButtonLink>
            )}
            <ButtonLink to={`/patients/${r.patient.id}/trends`} variant="outline">
              Trends
            </ButtonLink>
            {prescriptionAction}
          </>
        }
      />

      <Alert tone="info" className="mb-6">
        {r.disclaimer}
      </Alert>

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        <div className="flex flex-col gap-6">
          <Card>
            <CardHeader>
              <CardTitle>Assessment</CardTitle>
            </CardHeader>
            <CardContent className="grid gap-5 sm:grid-cols-2">
              <div>
                <p className="m-0 mb-1 text-xs font-bold tracking-wide text-muted uppercase">Group</p>
                <GroupBadge group={rec.group} />
                <p className="m-0 mt-1 text-sm">{r.groupReason}</p>
              </div>
              <div>
                <p className="m-0 mb-1 text-xs font-bold tracking-wide text-muted uppercase">PTH section</p>
                <SectionBadge section={rec.pthSection} />
                <p className="m-0 mt-1 text-sm">{rec.pthReason}</p>
              </div>
              <div>
                <p className="m-0 mb-1 text-xs font-bold tracking-wide text-muted uppercase">Corrected calcium</p>
                <p className="m-0 text-lg font-bold">
                  {formatNumber(v.correctedCalcium, 2)} <span className="text-sm font-normal text-muted">{UNITS.calcium}</span>
                </p>
                <p className="m-0 text-sm">{rec.calciumBandLabel}</p>
              </div>
              <div>
                <p className="m-0 mb-1 text-xs font-bold tracking-wide text-muted uppercase">Phosphate</p>
                <p className="m-0 text-lg font-bold">
                  {formatNumber(v.phosphate)} <span className="text-sm font-normal text-muted">{UNITS.phosphate}</span>
                </p>
                <p className="m-0 text-sm">{rec.phosphateBandLabel}</p>
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Protocol suggestion</CardTitle>
              <CardDescription>
                Group {rec.group} · {rec.pthSectionLabel} · {rec.calciumBandLabel} · {rec.phosphateBandLabel} — protocol slide {rec.sourceSlide}
              </CardDescription>
            </CardHeader>
            <ul className="m-0 list-none divide-y divide-line p-0">
              {rec.items.map((item) => (
                <ItemRow key={item.target} item={item} />
              ))}
            </ul>
            {(rec.advice.length > 0 || rec.notes.length > 0) && (
              <CardContent className="flex flex-col gap-3 border-t border-line">
                {rec.advice.map((a) => (
                  <div key={a.code} className="flex gap-2 text-sm">
                    <Lightbulb className="mt-0.5 size-4 shrink-0 text-warn" aria-hidden />
                    <p className="m-0">
                      <span className="font-bold">{a.text}</span> <span className="text-muted">— {a.reason}</span>
                    </p>
                  </div>
                ))}
                {rec.notes.map((n) => (
                  <div key={n} className="flex gap-2 text-sm">
                    <Info className="mt-0.5 size-4 shrink-0 text-link" aria-hidden />
                    <p className="m-0">{n}</p>
                  </div>
                ))}
              </CardContent>
            )}
          </Card>

          <Card>
            <CardHeader className="flex-row flex-wrap items-center justify-between">
              <div>
                <CardTitle>Current treatment used</CardTitle>
                <CardDescription>{rec.currentTreatment.source}</CardDescription>
              </div>
              {!approved && !editingTreatment && (
                <Button size="sm" variant="outline" onClick={() => setEditingTreatment(true)}>
                  Adjust
                </Button>
              )}
            </CardHeader>
            <CardContent>
              {recalc.isError && (
                <Alert tone="error" className="mb-4">
                  {errorMessage(recalc.error)}
                </Alert>
              )}
              {editingTreatment ? (
                <TreatmentForm value={rec.currentTreatment} onApply={(t) => recalc.mutate(t)} pending={recalc.isPending} />
              ) : (
                <dl className="m-0 grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-3">
                  {[
                    ['Cinacalcet', rec.currentTreatment.cinacalcetMgPerDay ? `${formatNumber(rec.currentTreatment.cinacalcetMgPerDay)} mg/day` : 'None'],
                    ['Calcium binder', rec.currentTreatment.takesCpb ? `${formatNumber(rec.currentTreatment.elementalCalciumMgPerDay, 0)} mg elemental Ca/day` : 'None'],
                    ['Non-calcium binder', rec.currentTreatment.takesNcpb ? 'Yes' : 'None'],
                    ['Calcitriol', rec.currentTreatment.takesCalcitriol ? 'Yes' : 'None'],
                    ['Vitamin D analog', rec.currentTreatment.takesVitaminDAnalog ? 'Yes' : 'None'],
                    ['Dialysate Ca', rec.currentTreatment.dialysateCalcium != null ? `${rec.currentTreatment.dialysateCalcium} ${UNITS.dialysate}` : 'Not recorded'],
                  ].map(([k, val]) => (
                    <div key={k}>
                      <dt className="text-xs text-muted">{k}</dt>
                      <dd className="m-0 font-bold">{val}</dd>
                    </div>
                  ))}
                </dl>
              )}
            </CardContent>
          </Card>
        </div>

        <div className="flex flex-col gap-6">
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Users className="size-5 text-brand" aria-hidden /> Comparable case
              </CardTitle>
              <CardDescription>
                Most similar other patient by band match ({r.candidatesCompared} visits compared). For context only.
              </CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-3 text-sm">
              {!sc ? (
                <p className="m-0 text-muted">No comparable visit from another patient yet.</p>
              ) : (
                <>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="m-0 font-bold">
                      {sc.patient.fullName} <span className="font-normal text-muted">· {formatDate(sc.visit.visitDate)}</span>
                    </p>
                    <Badge tone={sc.score >= 5 ? 'success' : sc.score >= 3 ? 'warning' : 'neutral'}>
                      {sc.score}/{sc.maxScore} match
                    </Badge>
                  </div>
                  <div className="flex flex-wrap gap-1">
                    <GroupBadge group={sc.visit.group} />
                    <SectionBadge section={sc.visit.pthSection} />
                  </div>
                  <p className="m-0">
                    <span className="text-muted">Matched:</span> {sc.matched.join(', ') || '—'}
                  </p>
                  {sc.unmatched.length > 0 && (
                    <p className="m-0">
                      <span className="text-muted">Differs:</span> {sc.unmatched.join(', ')}
                    </p>
                  )}
                  <div className="rounded-md bg-paper p-3">
                    <p className="m-0 mb-1 text-xs font-bold tracking-wide text-muted uppercase">
                      Their prescription {sc.prescriptionStatus ? `(${sc.prescriptionStatus.toLowerCase()})` : ''}
                    </p>
                    {sc.medications.length === 0 ? (
                      <p className="m-0 text-muted">No medications recorded.</p>
                    ) : (
                      <ul className="m-0 list-none space-y-0.5 p-0">
                        {sc.medications.map((m) => (
                          <li key={m.id}>
                            {m.drugName} {formatNumber(m.dose)} {m.unit} · {m.frequencyLabel.toLowerCase()}
                          </li>
                        ))}
                      </ul>
                    )}
                    {sc.dialysateCalcium != null && <p className="m-0 mt-1">Dialysate Ca {sc.dialysateCalcium} {UNITS.dialysate}</p>}
                  </div>
                </>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Results</CardTitle>
              <CardDescription>
                iPTH measured {formatDate(v.pthMeasuredOn)} · chemistry {formatDate(v.chemistryMeasuredOn)} · LAR {formatDate(v.larMeasuredOn)} · echo{' '}
                {formatDate(v.echoMeasuredOn)}
              </CardDescription>
            </CardHeader>
            <CompareTable visit={v} previous={r.previousVisit} />
          </Card>
        </div>
      </div>
    </>
  )
}
