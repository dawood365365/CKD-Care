import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { History, RotateCcw } from 'lucide-react'
import { useEffect, useState, type ReactNode } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { z } from 'zod'
import { PageHeader } from '@/components/layout/AppShell'
import { Badge } from '@/components/ui/badge'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, ErrorSummary, Spinner } from '@/components/ui/feedback'
import { Field, fieldAria, Input, Select } from '@/components/ui/form'
import { ApiError, errorMessage, get, post, put } from '@/lib/api'
import { formatDate, todayIso, UNITS } from '@/lib/format'
import type { PatientDetail, ReusableResponse, ReusableResult, Visit, VisitRequest } from '@/lib/types'

const isNum = (v: string) => v.trim() !== '' && !Number.isNaN(Number(v))
const required = (empty: string, min: number, max: number, range: string) =>
  z
    .string()
    .trim()
    .min(1, empty)
    .refine(isNum, 'Enter a number')
    .refine((v) => Number(v) >= min && Number(v) <= max, range)
const optional = (min: number, max: number, range: string) =>
  z
    .string()
    .trim()
    .refine((v) => v === '' || (isNum(v) && Number(v) >= min && Number(v) <= max), range)
const date = (msg: string) => z.string().min(1, msg)

const schema = z
  .object({
    visitDate: date('Enter the visit date').refine((v) => v <= todayIso(), 'Visit date cannot be in the future'),
    pth: required('Enter iPTH', 1, 5000, 'iPTH must be between 1 and 5000 pg/mL'),
    pthMeasuredOn: date('Enter when iPTH was measured'),
    calcium: required('Enter calcium', 4, 16, 'Calcium must be between 4 and 16 mg/dL'),
    albumin: optional(1, 6, 'Albumin must be between 1 and 6 g/dL'),
    phosphate: required('Enter phosphate', 0.5, 15, 'Phosphate must be between 0.5 and 15 mg/dL'),
    vitaminD25: optional(0, 200, '25-OH vitamin D must be between 0 and 200 ng/mL'),
    chemistryMeasuredOn: date('Enter when the chemistry was measured'),
    larScore: required('Enter the LAR score', 0, 24, 'LAR score must be between 0 and 24'),
    larMeasuredOn: date('Enter when the X-ray was scored'),
    echoResult: z.enum(['POSITIVE', 'NEGATIVE'], { message: 'Choose the echocardiogram result' }),
    echoMeasuredOn: date('Enter when the echo was done'),
  })
  .superRefine((v, ctx) => {
    for (const key of ['pthMeasuredOn', 'chemistryMeasuredOn', 'larMeasuredOn', 'echoMeasuredOn'] as const) {
      if (v[key] && v.visitDate && v[key] > v.visitDate) {
        ctx.addIssue({ code: 'custom', path: [key], message: 'Measurement date cannot be after the visit date' })
      }
    }
  })
type FormValues = z.infer<typeof schema>
type Key = keyof FormValues

const LABELS: Record<Key, string> = {
  visitDate: 'Visit date',
  pth: 'iPTH',
  pthMeasuredOn: 'iPTH measured on',
  calcium: 'Calcium',
  albumin: 'Albumin',
  phosphate: 'Phosphate',
  vitaminD25: '25-OH vitamin D',
  chemistryMeasuredOn: 'Chemistry measured on',
  larScore: 'LAR score',
  larMeasuredOn: 'LAR scored on',
  echoResult: 'Echocardiogram',
  echoMeasuredOn: 'Echo done on',
}

const blank = (visitDate: string): FormValues => ({
  visitDate,
  pth: '',
  pthMeasuredOn: visitDate,
  calcium: '',
  albumin: '',
  phosphate: '',
  vitaminD25: '',
  chemistryMeasuredOn: visitDate,
  larScore: '',
  larMeasuredOn: visitDate,
  echoResult: 'NEGATIVE',
  echoMeasuredOn: visitDate,
})

const s = (n: number | null | undefined) => (n === null || n === undefined ? '' : String(n))

function fromVisit(v: Visit): FormValues {
  return {
    visitDate: v.visitDate,
    pth: s(v.pth),
    pthMeasuredOn: v.pthMeasuredOn,
    calcium: s(v.calcium),
    albumin: s(v.albumin),
    phosphate: s(v.phosphate),
    vitaminD25: s(v.vitaminD25),
    chemistryMeasuredOn: v.chemistryMeasuredOn,
    larScore: s(v.larScore),
    larMeasuredOn: v.larMeasuredOn,
    echoResult: v.echoResult,
    echoMeasuredOn: v.echoMeasuredOn,
  }
}

function toRequest(v: FormValues): VisitRequest {
  const opt = (x: string) => (x.trim() === '' ? null : Number(x))
  return {
    visitDate: v.visitDate,
    pth: Number(v.pth),
    pthMeasuredOn: v.pthMeasuredOn,
    calcium: Number(v.calcium),
    albumin: opt(v.albumin),
    phosphate: Number(v.phosphate),
    vitaminD25: opt(v.vitaminD25),
    chemistryMeasuredOn: v.chemistryMeasuredOn,
    larScore: Number(v.larScore),
    larMeasuredOn: v.larMeasuredOn,
    echoResult: v.echoResult,
    echoMeasuredOn: v.echoMeasuredOn,
  }
}

function describe(r: ReusableResult): string {
  switch (r.test) {
    case 'PTH':
      return `iPTH ${r.value} ${UNITS.pth}`
    case 'CHEMISTRY':
      return `Ca ${r.calcium} · Alb ${r.albumin ?? '—'} · P ${r.phosphate}${r.vitaminD25 != null ? ` · 25OHD ${r.vitaminD25}` : ''}`
    case 'LAR':
      return `LAR score ${r.value}`
    case 'ECHO':
      return `Echo ${r.echoResult === 'POSITIVE' ? 'positive' : 'negative'}`
  }
}

function Section({ title, description, reuse, children }: { title: string; description: string; reuse?: ReactNode; children: ReactNode }) {
  return (
    <Card>
      <CardHeader className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <CardTitle>{title}</CardTitle>
          <CardDescription>{description}</CardDescription>
        </div>
      </CardHeader>
      <CardContent className="flex flex-col gap-4">
        {reuse}
        {children}
      </CardContent>
    </Card>
  )
}

export function VisitFormPage() {
  const { patientId: routePatientId, visitId } = useParams()
  const editing = !!visitId
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [serverError, setServerError] = useState<string | null>(null)
  const [reused, setReused] = useState<Record<string, boolean>>({})

  const existingVisit = useQuery({
    queryKey: ['visit', visitId],
    queryFn: () => get<Visit>(`/api/visits/${visitId}`),
    enabled: editing,
  })
  const patientId = editing ? existingVisit.data?.patientId : Number(routePatientId)
  const patient = useQuery({
    queryKey: ['patient', String(patientId)],
    queryFn: () => get<PatientDetail>(`/api/patients/${patientId}`),
    enabled: !!patientId,
  })

  const form = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: blank(todayIso()) })
  const visitDate = useWatch({ control: form.control, name: 'visitDate' })

  useEffect(() => {
    if (existingVisit.data) form.reset(fromVisit(existingVisit.data))
  }, [existingVisit.data, form])

  const reusable = useQuery({
    queryKey: ['reusable', patientId, visitDate],
    queryFn: () => get<ReusableResponse>(`/api/patients/${patientId}/visits/reusable?visitDate=${visitDate}`),
    enabled: !editing && !!patientId && /^\d{4}-\d{2}-\d{2}$/.test(visitDate ?? '') && visitDate <= todayIso(),
  })

  // When the visit date changes, new (not reused) measurement dates follow it.
  useEffect(() => {
    if (editing || !visitDate) return
    const follow: [string, Key][] = [
      ['PTH', 'pthMeasuredOn'],
      ['CHEMISTRY', 'chemistryMeasuredOn'],
      ['LAR', 'larMeasuredOn'],
      ['ECHO', 'echoMeasuredOn'],
    ]
    for (const [test, key] of follow) if (!reused[test]) form.setValue(key, visitDate)
  }, [visitDate, editing, reused, form])

  const reuse = (r: ReusableResult) => {
    const set = (k: Key, v: string) => form.setValue(k, v, { shouldValidate: form.formState.isSubmitted })
    if (r.test === 'PTH') {
      set('pth', s(r.value))
      set('pthMeasuredOn', r.measuredOn)
    } else if (r.test === 'CHEMISTRY') {
      set('calcium', s(r.calcium))
      set('albumin', s(r.albumin))
      set('phosphate', s(r.phosphate))
      set('vitaminD25', s(r.vitaminD25))
      set('chemistryMeasuredOn', r.measuredOn)
    } else if (r.test === 'LAR') {
      set('larScore', s(r.value))
      set('larMeasuredOn', r.measuredOn)
    } else {
      set('echoResult', r.echoResult ?? 'NEGATIVE')
      set('echoMeasuredOn', r.measuredOn)
    }
    setReused((m) => ({ ...m, [r.test]: true }))
  }

  const enterNew = (test: string, keys: Key[], dateKey: Key) => {
    keys.forEach((k) => form.setValue(k, k === 'echoResult' ? 'NEGATIVE' : ''))
    form.setValue(dateKey, form.getValues('visitDate'))
    setReused((m) => ({ ...m, [test]: false }))
  }

  const reuseBox = (test: string, keys: Key[], dateKey: Key) => {
    if (editing) return null
    const r = reusable.data?.reusable.find((x) => x.test === test)
    if (!r) {
      if (reusable.data?.expired.includes(test))
        return (
          <Alert tone="warning">
            The previous result is older than its validity window – a new measurement is needed.
          </Alert>
        )
      return null
    }
    const active = reused[test]
    return (
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-mint bg-pale px-4 py-3 text-sm">
        <div className="flex items-start gap-2">
          <History className="mt-0.5 size-4 shrink-0 text-brand" aria-hidden />
          <div>
            <p className="m-0 font-bold">
              {describe(r)} <span className="font-normal text-muted">· measured {formatDate(r.measuredOn)}</span>
            </p>
            <p className="m-0 text-xs text-muted">
              {r.ageDays} days old · still valid (window {r.validDays} days)
            </p>
          </div>
        </div>
        {active ? (
          <div className="flex items-center gap-2">
            <Badge tone="success">Reused</Badge>
            <Button size="sm" variant="ghost" onClick={() => enterNew(test, keys, dateKey)}>
              <RotateCcw className="size-3.5" aria-hidden /> Enter new instead
            </Button>
          </div>
        ) : (
          <Button size="sm" variant="secondary" onClick={() => reuse(r)}>
            Reuse this result
          </Button>
        )}
      </div>
    )
  }

  const save = useMutation({
    mutationFn: (v: FormValues) =>
      editing ? put<Visit>(`/api/visits/${visitId}`, toRequest(v)) : post<Visit>(`/api/patients/${patientId}/visits`, toRequest(v)),
    onSuccess: (v) => {
      queryClient.invalidateQueries({ queryKey: ['visits', String(v.patientId)] })
      queryClient.invalidateQueries({ queryKey: ['patient'] })
      queryClient.invalidateQueries({ queryKey: ['patients'] })
      queryClient.invalidateQueries({ queryKey: ['review', String(v.id)] })
      queryClient.invalidateQueries({ queryKey: ['overview'] })
      toast.success(editing ? 'Visit corrected' : 'Visit saved – review the assessment')
      navigate(`/visits/${v.id}/review`)
    },
    onError: (e) => {
      if (e instanceof ApiError) {
        Object.entries(e.fieldErrors).forEach(([f, m]) => form.setError(f as Key, { message: m }))
        if (e.code === 'DUPLICATE_VISIT') form.setError('visitDate', { message: e.message })
        else if (!Object.keys(e.fieldErrors).length) setServerError(e.message)
      } else setServerError(errorMessage(e))
    },
  })

  if ((editing && existingVisit.isPending) || (patientId && patient.isPending)) return <Spinner />
  if (existingVisit.isError) return <Alert tone="error" title="Visit not available">{errorMessage(existingVisit.error)}</Alert>
  if (patient.isError) return <Alert tone="error" title="Patient not available">{errorMessage(patient.error)}</Alert>
  if (editing && existingVisit.data?.prescriptionStatus === 'APPROVED') {
    return (
      <Alert tone="warning" title="This visit is locked">
        Its prescription has been approved, so the results can no longer be corrected.{' '}
        <Link to={`/visits/${visitId}/review`}>Back to the review</Link>
      </Alert>
    )
  }

  const errors = form.formState.errors
  const err = (k: Key) => errors[k]?.message
  const fieldErrors = Object.fromEntries(Object.entries(errors).map(([k, v]) => [k, v?.message ?? '']))
  const p = patient.data
  const back = editing ? `/visits/${visitId}/review` : `/patients/${patientId}`
  const num = (k: Key, label: string, unit: string, opts: { optional?: boolean; hint?: string } = {}) => (
    <Field id={k} label={`${label} (${unit})`} error={err(k)} optional={opts.optional} hint={opts.hint}>
      <Input {...fieldAria(k, err(k), !!opts.hint)} inputMode="decimal" {...form.register(k)} />
    </Field>
  )
  const dateField = (k: Key, label: string) => (
    <Field id={k} label={label} error={err(k)}>
      <Input {...fieldAria(k, err(k))} type="date" max={visitDate} {...form.register(k)} />
    </Field>
  )

  return (
    <>
      <PageHeader
        title={editing ? 'Correct visit results' : 'New visit & labs'}
        back={<Link to={back}>← Back</Link>}
        description={p && `${p.fullName} · ${p.mrn} · ${p.age} years`}
      />
      <form
        noValidate
        onSubmit={form.handleSubmit((v) => {
          setServerError(null)
          save.mutate(v)
        })}
        className="flex flex-col gap-6"
      >
        <ErrorSummary errors={fieldErrors} labels={LABELS} message={serverError ?? undefined} />

        <Card>
          <CardContent className="flex flex-wrap items-end gap-6">
            <Field id="visitDate" label="Visit date" error={err('visitDate')} className="w-full sm:w-60">
              <Input {...fieldAria('visitDate', err('visitDate'))} type="date" max={todayIso()} {...form.register('visitDate')} />
            </Field>
            {!editing && reusable.data && (
              <p className="m-0 text-sm text-muted">
                {reusable.data.firstVisit
                  ? 'First visit – all tests must be entered.'
                  : `Previous visit ${formatDate(reusable.data.previousVisitDate)} (${reusable.data.daysSincePreviousVisit} days earlier). Results still within their validity window can be reused.`}
              </p>
            )}
            {!editing && reusable.isFetching && <Spinner label="Checking earlier results…" />}
          </CardContent>
        </Card>

        <div className="grid gap-6 lg:grid-cols-2">
          <Section title="Parathyroid hormone" description="Valid for 90 days. Drives the PTH section of the flowchart." reuse={reuseBox('PTH', ['pth'], 'pthMeasuredOn')}>
            <div className="grid gap-4 sm:grid-cols-2">
              {num('pth', 'iPTH', UNITS.pth)}
              {dateField('pthMeasuredOn', 'Measured on')}
            </div>
          </Section>

          <Section
            title="Calcium, albumin, phosphate"
            description="Valid for 30 days. Calcium is corrected for albumin automatically."
            reuse={reuseBox('CHEMISTRY', ['calcium', 'albumin', 'phosphate', 'vitaminD25'], 'chemistryMeasuredOn')}
          >
            <div className="grid gap-4 sm:grid-cols-2">
              {num('calcium', 'Total calcium', UNITS.calcium)}
              {num('albumin', 'Albumin', UNITS.albumin, { optional: true, hint: 'Without albumin, measured calcium is used.' })}
              {num('phosphate', 'Phosphate', UNITS.phosphate)}
              {num('vitaminD25', '25-OH vitamin D', UNITS.vitaminD25, { optional: true })}
              {dateField('chemistryMeasuredOn', 'Measured on')}
            </div>
          </Section>

          <Section title="Lateral abdominal X-ray" description="Valid for 12 months. Kauppila score 0–24; above 5 means Group 1." reuse={reuseBox('LAR', ['larScore'], 'larMeasuredOn')}>
            <div className="grid gap-4 sm:grid-cols-2">
              {num('larScore', 'LAR score', '0–24')}
              {dateField('larMeasuredOn', 'Scored on')}
            </div>
          </Section>

          <Section title="Echocardiogram" description="Valid for 12 months. Valvular calcification means Group 1." reuse={reuseBox('ECHO', ['echoResult'], 'echoMeasuredOn')}>
            <div className="grid gap-4 sm:grid-cols-2">
              <Field id="echoResult" label="Valvular calcification" error={err('echoResult')}>
                <Select {...fieldAria('echoResult', err('echoResult'))} {...form.register('echoResult')}>
                  <option value="NEGATIVE">Negative – no calcification</option>
                  <option value="POSITIVE">Positive – calcification seen</option>
                </Select>
              </Field>
              {dateField('echoMeasuredOn', 'Done on')}
            </div>
          </Section>
        </div>

        <Card>
          <CardFooter className="border-t-0">
            <ButtonLink to={back} variant="outline">
              Cancel
            </ButtonLink>
            <Button type="submit" disabled={save.isPending}>
              {save.isPending ? 'Saving…' : editing ? 'Save corrections' : 'Save & review'}
            </Button>
          </CardFooter>
        </Card>
      </form>
    </>
  )
}
