import { useQuery } from '@tanstack/react-query'
import { ArrowRight, Search, UserPlus } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { GroupBadge } from '@/components/ui/badge'
import { ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { errorMessage, get } from '@/lib/api'
import { formatDate } from '@/lib/format'
import type { Overview } from '@/lib/types'

function Stat({ label, value, to, hint }: { label: string; value: number; to?: string; hint?: string }) {
  const body = (
    <Card className="h-full transition-colors hover:border-brand">
      <CardContent className="flex flex-col gap-1">
        <p className="m-0 text-xs font-bold tracking-wide text-muted uppercase">{label}</p>
        <p className="m-0 text-[32px] leading-none font-bold text-nav">{String(value).padStart(2, '0')}</p>
        {hint && <p className="m-0 text-xs text-muted">{hint}</p>}
      </CardContent>
    </Card>
  )
  return to ? (
    <Link to={to} className="no-underline text-inherit">
      {body}
    </Link>
  ) : (
    body
  )
}

export function OverviewPage() {
  const { user } = useAuth()
  const q = useQuery({ queryKey: ['overview'], queryFn: () => get<Overview>('/api/overview') })
  if (!user) return null
  const admin = user.role === 'ADMIN'

  let content: ReactNode
  if (q.isPending) content = <Spinner />
  else if (q.isError) content = <Alert tone="error" title="Could not load the overview">{errorMessage(q.error)}</Alert>
  else if (admin) {
    const o = q.data
    content = (
      <div className="grid gap-4 sm:grid-cols-3">
        <Stat label="Access requests" value={o.pendingAccounts} to="/admin/approvals" hint="Waiting for your decision" />
        <Stat label="Active patients" value={o.patients} to="/admin/records" />
        <Stat label="Visits (30 days)" value={o.visitsLast30Days} />
      </div>
    )
  } else {
    const o = q.data
    content = (
      <div className="flex flex-col gap-6">
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Stat label="Patients" value={o.patients} to="/patients" />
          <Stat label="Visits (30 days)" value={o.visitsLast30Days} />
          <Stat
            label="Awaiting approval"
            value={o.awaitingApproval}
            to="/prescriptions"
            hint={user.role === 'ATTENDING' ? 'Drafts to review' : 'Submitted drafts'}
          />
          <Stat label="My open drafts" value={o.myOpenDrafts} to="/prescriptions?scope=mine" hint="Drafts and returned" />
        </div>

        <div className="grid gap-6 lg:grid-cols-[2fr_1fr]">
          <Card>
            <CardHeader>
              <CardTitle>Recent patients</CardTitle>
            </CardHeader>
            <CardContent className="p-0">
              {o.recentPatients.length === 0 ? (
                <div className="p-6">
                  <EmptyState title="No visits yet">Register a patient and enter their first results.</EmptyState>
                </div>
              ) : (
                <ul className="m-0 list-none divide-y divide-line p-0">
                  {o.recentPatients.map((p) => (
                    <li key={p.id} className="flex flex-wrap items-center justify-between gap-3 px-6 py-3">
                      <div>
                        <p className="m-0 font-bold">{p.fullName}</p>
                        <p className="m-0 text-sm text-muted">
                          {p.mrn} · last visit {formatDate(p.lastVisitDate)}
                        </p>
                      </div>
                      <div className="flex items-center gap-3">
                        <GroupBadge group={p.group} />
                        <Link to={`/patients/${p.id}`} className="flex items-center gap-1 font-bold">
                          Open <ArrowRight className="size-4" aria-hidden />
                        </Link>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Visit sequence</CardTitle>
            </CardHeader>
            <CardContent>
              <ol className="m-0 flex list-none flex-col gap-4 p-0">
                {[
                  ['Confirm patient', 'Search by name or MRN, or register a new patient.'],
                  ['Enter dated results', 'PTH, calcium, phosphate, LAR and echo – reuse results that are still valid.'],
                  ['Review & record', 'Check group, protocol suggestion and a comparable case, then draft the prescription.'],
                ].map(([title, text], i) => (
                  <li key={title} className="flex gap-3">
                    <span className="flex size-7 shrink-0 items-center justify-center rounded-full bg-brand text-sm font-bold text-white">{i + 1}</span>
                    <div>
                      <p className="m-0 font-bold">{title}</p>
                      <p className="m-0 text-sm text-muted">{text}</p>
                    </div>
                  </li>
                ))}
              </ol>
            </CardContent>
          </Card>
        </div>
      </div>
    )
  }

  return (
    <>
      <PageHeader
        title="Your clinical workspace"
        description={admin ? 'Manage staff access and records.' : 'Primary task: find a patient and start a visit.'}
        actions={
          !admin && (
            <>
              <ButtonLink to="/patients/new" variant="outline">
                <UserPlus className="size-4" aria-hidden /> Register patient
              </ButtonLink>
              <ButtonLink to="/patients">
                <Search className="size-4" aria-hidden /> Find patient
              </ButtonLink>
            </>
          )
        }
      />
      {content}
    </>
  )
}
