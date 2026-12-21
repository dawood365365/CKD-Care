import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus, Trash2 } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { StatusBadge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, ErrorSummary, Spinner } from '@/components/ui/feedback'
import { Checkbox, Field, Input, Select, Textarea } from '@/components/ui/form'
import { ApiError, errorMessage, get, post, put } from '@/lib/api'
import { formatDate, formatNumber, UNITS } from '@/lib/format'
import type { Drug, DrugCatalog, Frequency, Prescription, Review } from '@/lib/types'

const PER_DAY: Record<Frequency, number> = {
  ONCE_DAILY: 1,
  TWICE_DAILY: 2,
  THREE_TIMES_DAILY: 3,
  THREE_TIMES_WEEKLY: 3 / 7,
  ONCE_WEEKLY: 1 / 7,
  ONCE_MONTHLY: 1 / 30,
}

const CLASS_LABEL: Record<string, string> = {
  CINACALCET: 'Calcimimetic',
  CALCITRIOL: 'Calcitriol',
  VITAMIN_D_ANALOG: 'Vitamin D analogs',
  CPB: 'Calcium-based binders',
  NCPB: 'Non-calcium binders',
  NUTRITIONAL_VITAMIN_D: 'Nutritional vitamin D',
}

interface Row {
  key: number
  drugId: string
  dose: string
  frequency: Frequency
}

let rowKey = 0
const newRow = (): Row => ({ key: ++rowKey, drugId: '', dose: '', frequency: 'ONCE_DAILY' })

export function PrescriptionEditorPage() {
  const { visitId } = useParams()
  const { user } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const existing = useQuery({
    queryKey: ['prescription-for-visit', visitId],
    queryFn: async () => (await get<Prescription | undefined>(`/api/visits/${visitId}/prescription`)) ?? null,
  })
  const catalog = useQuery({ queryKey: ['drugs'], queryFn: () => get<DrugCatalog>('/api/drugs'), staleTime: Infinity })
  const review = useQuery({ queryKey: ['review', visitId], queryFn: () => get<Review>(`/api/visits/${visitId}/review`) })

  const [rows, setRows] = useState<Row[]>([])
  const [dialysate, setDialysate] = useState('')
  const [note, setNote] = useState('')
  const [confirmed, setConfirmed] = useState(false)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [serverError, setServerError] = useState<string | null>(null)
  const [loaded, setLoaded] = useState(false)

  useEffect(() => {
    if (loaded || existing.isPending || review.isPending) return
    const p = existing.data
    if (p) {
      setRows(p.items.map((i) => ({ key: ++rowKey, drugId: String(i.drugId), dose: String(i.dose), frequency: i.frequency })))
      setDialysate(p.dialysateCalcium != null ? String(p.dialysateCalcium) : '')
      setNote(p.clinicianNote ?? '')
    } else {
      const d = review.data?.recommendation.currentTreatment.dialysateCalcium
      setDialysate(d != null ? String(d) : '')
      setRows([newRow()])
    }
    setLoaded(true)
  }, [loaded, existing.isPending, existing.data, review.isPending, review.data])

  const drugsById = useMemo(() => new Map((catalog.data?.drugs ?? []).map((d) => [String(d.id), d])), [catalog.data])
  const elementalCa = rows.reduce((sum, r) => {
    const d = drugsById.get(r.drugId)
    const dose = Number(r.dose)
    if (!d?.elementalCalciumFraction || !dose) return sum
    return sum + dose * PER_DAY[r.frequency] * d.elementalCalciumFraction
  }, 0)

  const p = existing.data ?? null
  const editable = !p || p.status === 'DRAFT' || p.status === 'RETURNED'
  const isAuthor = !p || p.authorId === user?.id
  const attending = user?.role === 'ATTENDING'

  const validate = (forSubmit: boolean) => {
    const e: Record<string, string> = {}
    rows.forEach((r, i) => {
      if (!r.drugId) e[`items[${i}].drugId`] = `Medication ${i + 1}: choose a medication`
      if (r.dose.trim() === '' || Number.isNaN(Number(r.dose)) || Number(r.dose) <= 0) e[`items[${i}].dose`] = `Medication ${i + 1}: enter a dose above 0`
    })
    if (dialysate !== '' && (Number(dialysate) < 1 || Number(dialysate) > 2)) e.dialysateCalcium = 'Dialysate calcium must be 1.0–2.0 mmol/L'
    if (forSubmit && !confirmed) e.confirmed = 'Confirm you have reviewed the prescription against the clinical picture'
    setErrors(e)
    return Object.keys(e).length === 0
  }

  const body = () => ({
    items: rows.map((r) => ({ drugId: Number(r.drugId), dose: Number(r.dose), frequency: r.frequency, unit: drugsById.get(r.drugId)?.defaultUnit })),
    dialysateCalcium: dialysate === '' ? null : Number(dialysate),
    clinicianNote: note,
    version: p?.version ?? null,
  })

  const run = useMutation({
    mutationFn: async (mode: 'save' | 'submit' | 'approve') => {
      const saved = await put<Prescription>(`/api/visits/${visitId}/prescription`, body())
      if (mode === 'submit') return post<Prescription>(`/api/prescriptions/${saved.id}/submit`)
      if (mode === 'approve') return post<Prescription>(`/api/prescriptions/${saved.id}/approve`)
      return saved
    },
    onSuccess: (saved, mode) => {
      queryClient.setQueryData(['prescription-for-visit', visitId], saved)
      queryClient.invalidateQueries({ queryKey: ['review', visitId] })
      queryClient.invalidateQueries({ queryKey: ['prescriptions'] })
      queryClient.invalidateQueries({ queryKey: ['visits'] })
      queryClient.invalidateQueries({ queryKey: ['overview'] })
      if (mode === 'save') {
        toast.success('Draft saved')
      } else {
        toast.success(mode === 'submit' ? 'Submitted for attending approval' : 'Prescription approved')
        navigate(`/prescriptions/${saved.id}`)
      }
    },
    onError: (e) => {
      if (e instanceof ApiError && Object.keys(e.fieldErrors).length) setErrors(e.fieldErrors)
      else setServerError(errorMessage(e))
      if (e instanceof ApiError && e.code === 'STALE_DATA') queryClient.invalidateQueries({ queryKey: ['prescription-for-visit', visitId] })
    },
  })

  const go = (mode: 'save' | 'submit' | 'approve') => {
    setServerError(null)
    if (validate(mode !== 'save')) run.mutate(mode)
  }

  if (existing.isPending || catalog.isPending || review.isPending || !loaded) return <Spinner />
  if (existing.isError || catalog.isError || review.isError)
    return <Alert tone="error" title="Prescription not available">{errorMessage(existing.error ?? catalog.error ?? review.error)}</Alert>

  const r = review.data
  if (!editable || !isAuthor) {
    return (
      <>
        <PageHeader title="Prescription" back={<Link to={`/visits/${visitId}/review`}>← Visit review</Link>} />
        <Alert tone="info" title={!editable ? 'This prescription cannot be edited now' : 'Only the author can edit this draft'}>
          {p && <StatusBadge status={p.status} />}{' '}
          {p && <Link to={`/prescriptions/${p.id}`}>Open the prescription</Link>}
        </Alert>
      </>
    )
  }

  const groups = Object.entries(
    (catalog.data?.drugs ?? []).reduce<Record<string, Drug[]>>((acc, d) => {
      ;(acc[d.drugClass] ??= []).push(d)
      return acc
    }, {}),
  )

  return (
    <>
      <PageHeader
        title={p ? 'Edit prescription draft' : 'Record prescription'}
        back={<Link to={`/visits/${visitId}/review`}>← Visit review</Link>}
        description={
          <span className="flex flex-wrap items-center gap-2">
            {r.patient.fullName} · {r.patient.mrn} · visit {formatDate(r.visit.visitDate)} {p && <StatusBadge status={p.status} />}
          </span>
        }
      />

      {p?.status === 'RETURNED' && p.returnNote && (
        <Alert tone="warning" title="Returned by the attending" className="mb-6">
          {p.returnNote}
        </Alert>
      )}

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        <div className="flex flex-col gap-6">
          <ErrorSummary errors={errors} message={serverError ?? undefined} />
          <Card>
            <CardHeader>
              <CardTitle>Medications</CardTitle>
              <CardDescription>Dose per administration; the daily equivalent is calculated from the frequency.</CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-4">
              {rows.length === 0 && <p className="m-0 text-sm text-muted">No medications – add one, or save with dialysate only.</p>}
              {rows.map((row, i) => {
                const drug = drugsById.get(row.drugId)
                const daily = Number(row.dose) * PER_DAY[row.frequency]
                const update = (patch: Partial<Row>) => setRows(rows.map((x) => (x.key === row.key ? { ...x, ...patch } : x)))
                return (
                  <fieldset key={row.key} className="m-0 grid gap-3 rounded-md border border-line p-4 sm:grid-cols-[2fr_1fr_1.5fr_auto] sm:items-end">
                    <legend className="sr-only">Medication {i + 1}</legend>
                    <Field id={`items[${i}].drugId`} label="Medication" error={errors[`items[${i}].drugId`] ? 'Choose a medication' : undefined}>
                      <Select id={`items[${i}].drugId`} value={row.drugId} onChange={(e) => update({ drugId: e.target.value })}>
                        <option value="">Choose…</option>
                        {groups.map(([cls, drugs]) => (
                          <optgroup key={cls} label={CLASS_LABEL[cls] ?? cls}>
                            {drugs.map((d) => (
                              <option key={d.id} value={d.id}>
                                {d.name}
                              </option>
                            ))}
                          </optgroup>
                        ))}
                      </Select>
                    </Field>
                    <Field id={`items[${i}].dose`} label={`Dose${drug ? ` (${drug.defaultUnit})` : ''}`} error={errors[`items[${i}].dose`] ? 'Enter a dose' : undefined}>
                      <Input id={`items[${i}].dose`} inputMode="decimal" value={row.dose} onChange={(e) => update({ dose: e.target.value })} />
                    </Field>
                    <Field id={`items[${i}].frequency`} label="Frequency">
                      <Select id={`items[${i}].frequency`} value={row.frequency} onChange={(e) => update({ frequency: e.target.value as Frequency })}>
                        {catalog.data?.frequencies.map((f) => (
                          <option key={f.code} value={f.code}>
                            {f.label}
                          </option>
                        ))}
                      </Select>
                    </Field>
                    <Button variant="ghost" size="sm" aria-label={`Remove medication ${i + 1}`} onClick={() => setRows(rows.filter((x) => x.key !== row.key))}>
                      <Trash2 className="size-4" aria-hidden />
                    </Button>
                    {drug && daily > 0 && (
                      <p className="m-0 text-xs text-muted sm:col-span-4">
                        ≈ {formatNumber(daily, 2)} {drug.defaultUnit}/day
                        {drug.elementalCalciumFraction ? ` · ${formatNumber(daily * drug.elementalCalciumFraction, 0)} mg elemental calcium/day` : ''}
                      </p>
                    )}
                  </fieldset>
                )
              })}
              <div>
                <Button variant="outline" size="sm" onClick={() => setRows([...rows, newRow()])} disabled={rows.length >= 20}>
                  <Plus className="size-4" aria-hidden /> Add medication
                </Button>
              </div>
              <p className="m-0 text-sm">
                Total elemental calcium from binders: <span className="font-bold">{formatNumber(elementalCa, 0)} mg/day</span>
                {elementalCa > 1500 && <span className="ml-2 font-bold text-err">above the 1500 mg/day ceiling</span>}
              </p>
            </CardContent>
          </Card>

          <Card>
            <CardContent className="flex flex-col gap-5">
              <Field id="dialysateCalcium" label={`Dialysate calcium (${UNITS.dialysate})`} optional error={errors.dialysateCalcium} className="sm:w-60">
                <Input id="dialysateCalcium" type="number" min={1} max={2} step={0.25} value={dialysate} onChange={(e) => setDialysate(e.target.value)} />
              </Field>
              <Field id="clinicianNote" label="Note for the attending" optional>
                <Textarea id="clinicianNote" rows={3} maxLength={2000} value={note} onChange={(e) => setNote(e.target.value)} />
              </Field>
              <div className="flex flex-col gap-1">
                <Checkbox
                  id="confirmed"
                  checked={confirmed}
                  onChange={(e) => setConfirmed(e.target.checked)}
                  label="I have checked this prescription against the protocol suggestion and the full clinical picture."
                />
                {errors.confirmed && <p className="m-0 text-sm font-bold text-err">{errors.confirmed}</p>}
              </div>
            </CardContent>
            <CardFooter>
              <Button variant="outline" onClick={() => go('save')} disabled={run.isPending}>
                Save draft
              </Button>
              {attending ? (
                <Button onClick={() => go('approve')} disabled={run.isPending}>
                  Approve prescription
                </Button>
              ) : (
                <Button onClick={() => go('submit')} disabled={run.isPending}>
                  Submit for approval
                </Button>
              )}
            </CardFooter>
          </Card>
        </div>

        <Card className="self-start">
          <CardHeader>
            <CardTitle>Protocol suggestion</CardTitle>
            <CardDescription>Slide {r.recommendation.sourceSlide} · for reference while prescribing</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-sm">
            {r.recommendation.items.map((i) => (
              <p key={i.target} className={i.applicable ? 'm-0' : 'm-0 text-muted line-through'}>
                <span className="font-bold">{i.targetLabel}:</span> {i.actionLabel}
              </p>
            ))}
            {r.recommendation.advice.map((a) => (
              <p key={a.code} className="m-0 text-warn">
                {a.text}
              </p>
            ))}
          </CardContent>
        </Card>
      </div>
    </>
  )
}
