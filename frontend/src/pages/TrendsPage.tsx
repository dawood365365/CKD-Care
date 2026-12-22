import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { CartesianGrid, Line, LineChart, ReferenceArea, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { PageHeader } from '@/components/layout/AppShell'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Field, Select } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get } from '@/lib/api'
import { formatDate, formatNumber, UNITS } from '@/lib/format'
import type { PatientDetail, PatientSummary, Visit } from '@/lib/types'

type MarkerKey = 'pth' | 'correctedCalcium' | 'phosphate' | 'albumin' | 'larScore'

interface Marker {
  key: MarkerKey
  label: string
  unit: string
  digits: number
  /** Target band [low, high] for the latest group, if the protocol defines one. */
  band?: (group: number) => [number, number] | null
}

const MARKERS: Marker[] = [
  { key: 'pth', label: 'iPTH', unit: UNITS.pth, digits: 0, band: (g) => (g === 1 ? [100, 300] : [130, 585]) },
  { key: 'correctedCalcium', label: 'Corrected calcium', unit: UNITS.calcium, digits: 2, band: (g) => (g === 1 ? [8.4, 10.2] : [9.0, 10.2]) },
  { key: 'phosphate', label: 'Phosphate', unit: UNITS.phosphate, digits: 1, band: () => [3.5, 5.5] },
  { key: 'albumin', label: 'Albumin', unit: UNITS.albumin, digits: 1 },
  { key: 'larScore', label: 'LAR score', unit: '0–24', digits: 0, band: () => [0, 5] },
]

const TEAL = '#0f766e'

function PatientPicker() {
  const navigate = useNavigate()
  const q = useQuery({ queryKey: ['patients', ''], queryFn: () => get<PatientSummary[]>('/api/patients?q=') })
  return (
    <>
      <PageHeader title="Lab trends" description="Choose a patient to see their results over time." />
      <Card className="max-w-xl">
        <CardContent>
          {q.isPending && <Spinner />}
          {q.isError && <Alert tone="error">{errorMessage(q.error)}</Alert>}
          {q.isSuccess && (
            <Field id="trend-patient" label="Patient">
              <Select id="trend-patient" defaultValue="" onChange={(e) => e.target.value && navigate(`/patients/${e.target.value}/trends`)}>
                <option value="">Choose a patient…</option>
                {q.data.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.fullName} · {p.mrn}
                  </option>
                ))}
              </Select>
            </Field>
          )}
        </CardContent>
      </Card>
    </>
  )
}

export function TrendsPage() {
  const { patientId } = useParams()
  if (!patientId) return <PatientPicker />
  return <PatientTrends patientId={patientId} />
}

function PatientTrends({ patientId }: { patientId: string }) {
  const [markerKey, setMarkerKey] = useState<MarkerKey>('pth')
  const [showTable, setShowTable] = useState(false)
  const patient = useQuery({ queryKey: ['patient', patientId], queryFn: () => get<PatientDetail>(`/api/patients/${patientId}`) })
  const visits = useQuery({ queryKey: ['visits', patientId], queryFn: () => get<Visit[]>(`/api/patients/${patientId}/visits`) })

  if (patient.isPending || visits.isPending) return <Spinner />
  if (patient.isError || visits.isError) return <Alert tone="error">{errorMessage(patient.error ?? visits.error)}</Alert>

  const p = patient.data
  const marker = MARKERS.find((m) => m.key === markerKey)!
  const latestGroup = visits.data.at(-1)?.group ?? 2
  const band = marker.band?.(latestGroup) ?? null
  const data = visits.data
    .filter((v) => v[marker.key] !== null && v[marker.key] !== undefined)
    .map((v) => ({ date: v.visitDate, label: formatDate(v.visitDate), value: v[marker.key] as number, group: v.group }))

  return (
    <>
      <PageHeader
        title="Lab trends"
        back={<Link to={`/patients/${p.id}`}>← {p.fullName}</Link>}
        description={`${p.fullName} · ${p.mrn} · ${visits.data.length} visit${visits.data.length === 1 ? '' : 's'}`}
      />

      {visits.data.length < 2 ? (
        <EmptyState title="Not enough visits for a trend">At least two visits are needed. This patient has {visits.data.length}.</EmptyState>
      ) : (
        <Card>
          <CardHeader className="flex-row flex-wrap items-end justify-between gap-4">
            <div>
              <CardTitle>
                {marker.label} <span className="text-sm font-normal text-muted">({marker.unit})</span>
              </CardTitle>
              <CardDescription>
                {band
                  ? `Shaded band: protocol target range ${band[0]}–${band[1]} ${marker.unit}${marker.key === 'pth' || marker.key === 'correctedCalcium' ? ` for Group ${latestGroup}` : ''}.`
                  : 'No protocol target range for this marker.'}
              </CardDescription>
            </div>
            <div className="flex items-end gap-3">
              <Field id="marker" label="Marker">
                <Select id="marker" value={markerKey} onChange={(e) => setMarkerKey(e.target.value as MarkerKey)}>
                  {MARKERS.map((m) => (
                    <option key={m.key} value={m.key}>
                      {m.label}
                    </option>
                  ))}
                </Select>
              </Field>
              <Button variant="outline" onClick={() => setShowTable((s) => !s)} aria-pressed={showTable}>
                {showTable ? 'Show chart' : 'Show table'}
              </Button>
            </div>
          </CardHeader>
          <CardContent>
            {data.length < 2 ? (
              <EmptyState title={`Fewer than two ${marker.label} results`}>This marker was not recorded at enough visits to draw a trend.</EmptyState>
            ) : showTable ? (
              <Table>
                <caption className="sr-only">
                  {marker.label} by visit date
                </caption>
                <thead>
                  <tr>
                    <Th>Visit date</Th>
                    <Th className="text-right">
                      {marker.label} ({marker.unit})
                    </Th>
                    <Th>Group</Th>
                  </tr>
                </thead>
                <tbody>
                  {data.map((d) => (
                    <tr key={d.date}>
                      <Td>{d.label}</Td>
                      <Td className="text-right font-bold">{formatNumber(d.value, marker.digits)}</Td>
                      <Td>Group {d.group}</Td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            ) : (
              <div className="h-80 w-full" role="img" aria-label={`${marker.label} over ${data.length} visits; use "Show table" for exact values`}>
                <ResponsiveContainer width="100%" height="100%">
                  <LineChart data={data} margin={{ top: 12, right: 16, bottom: 4, left: 0 }}>
                    <CartesianGrid stroke="#dce5e2" strokeDasharray="0" vertical={false} />
                    {band && <ReferenceArea y1={band[0]} y2={band[1]} fill="#bfe6d7" fillOpacity={0.45} stroke="none" ifOverflow="extendDomain" />}
                    <XAxis dataKey="label" tick={{ fill: '#52636b', fontSize: 12 }} tickLine={false} axisLine={{ stroke: '#dce5e2' }} />
                    <YAxis
                      tick={{ fill: '#52636b', fontSize: 12 }}
                      tickLine={false}
                      axisLine={false}
                      width={48}
                      domain={['auto', 'auto']}
                      tickFormatter={(v: number) => formatNumber(v, marker.digits)}
                    />
                    <Tooltip
                      cursor={{ stroke: '#52636b', strokeWidth: 1 }}
                      contentStyle={{ borderRadius: 8, borderColor: '#dce5e2', fontSize: 13, color: '#1e293b' }}
                      formatter={(v) => [`${formatNumber(Number(v), marker.digits)} ${marker.unit}`, marker.label]}
                    />
                    <Line
                      type="linear"
                      dataKey="value"
                      stroke={TEAL}
                      strokeWidth={2}
                      dot={{ r: 4, fill: TEAL, stroke: '#ffffff', strokeWidth: 2 }}
                      activeDot={{ r: 6, fill: TEAL, stroke: '#ffffff', strokeWidth: 2 }}
                      isAnimationActive={false}
                    />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            )}
          </CardContent>
        </Card>
      )}
    </>
  )
}
