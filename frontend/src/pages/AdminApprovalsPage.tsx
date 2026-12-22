import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '@/auth/AuthProvider'
import { PageHeader } from '@/components/layout/AppShell'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Alert, EmptyState, Spinner } from '@/components/ui/feedback'
import { Select } from '@/components/ui/form'
import { Table, Td, Th } from '@/components/ui/table'
import { errorMessage, get, post, put } from '@/lib/api'
import { formatDateTime, ROLE_LABEL } from '@/lib/format'
import type { AccountStatus, Role, UserSummary } from '@/lib/types'
import { cn } from '@/lib/utils'

const STATUS_TONE: Record<AccountStatus, 'warning' | 'success' | 'error' | 'neutral'> = {
  PENDING: 'warning',
  APPROVED: 'success',
  REJECTED: 'error',
  DISABLED: 'neutral',
}

export function AdminApprovalsPage() {
  const { user: me } = useAuth()
  const queryClient = useQueryClient()
  const [tab, setTab] = useState<'PENDING' | 'ALL'>('PENDING')
  const [roles, setRoles] = useState<Record<number, Role>>({})
  const q = useQuery({
    queryKey: ['admin-users', tab],
    queryFn: () => get<UserSummary[]>(`/api/admin/users${tab === 'PENDING' ? '?status=PENDING' : ''}`),
  })

  const act = useMutation({
    mutationFn: ({ user, kind, role }: { user: UserSummary; kind: 'approve' | 'reject' | 'disable' | 'role'; role?: Role }) =>
      kind === 'role'
        ? put<UserSummary>(`/api/admin/users/${user.id}/role`, { role })
        : post<UserSummary>(`/api/admin/users/${user.id}/${kind}`, kind === 'approve' ? { role: role ?? user.role } : undefined),
    onSuccess: (u, { kind }) => {
      queryClient.invalidateQueries({ queryKey: ['admin-users'] })
      queryClient.invalidateQueries({ queryKey: ['overview'] })
      const verb = { approve: 'approved', reject: 'rejected', disable: 'disabled', role: 'updated' }[kind]
      toast.success(`${u.fullName} ${verb}`)
    },
    onError: (e) => toast.error(errorMessage(e)),
  })

  return (
    <>
      <PageHeader title="Access requests" description="Approve staff accounts and set their clinical role. Administrators have no clinical access." />
      <div role="tablist" aria-label="Accounts" className="mb-4 flex gap-1 border-b border-line">
        {(['PENDING', 'ALL'] as const).map((t) => (
          <button
            key={t}
            role="tab"
            aria-selected={tab === t}
            onClick={() => setTab(t)}
            className={cn(
              '-mb-px cursor-pointer border-b-2 bg-transparent px-4 py-2 text-[15px] font-bold',
              tab === t ? 'border-brand text-nav' : 'border-transparent text-muted hover:text-ink',
            )}
          >
            {t === 'PENDING' ? 'Pending requests' : 'All accounts'}
          </button>
        ))}
      </div>

      {q.isPending && <Spinner />}
      {q.isError && <Alert tone="error">{errorMessage(q.error)}</Alert>}
      {q.isSuccess && q.data.length === 0 && <EmptyState title={tab === 'PENDING' ? 'No pending requests' : 'No accounts'} />}
      {q.isSuccess && q.data.length > 0 && (
        <Card>
          <Table>
            <caption className="sr-only">{tab === 'PENDING' ? 'Pending access requests' : 'All accounts'}</caption>
            <thead>
              <tr>
                <Th>Name</Th>
                <Th>Requested</Th>
                <Th>Role</Th>
                <Th>Status</Th>
                <Th className="text-right">Actions</Th>
              </tr>
            </thead>
            <tbody>
              {q.data.map((u) => {
                const self = u.id === me?.id
                const chosen = roles[u.id] ?? u.role
                return (
                  <tr key={u.id}>
                    <Td>
                      <p className="m-0 font-bold">{u.fullName}</p>
                      <p className="m-0 text-xs text-muted">
                        {u.username}
                        {u.email ? ` · ${u.email}` : ''}
                      </p>
                    </Td>
                    <Td className="whitespace-nowrap">{formatDateTime(u.createdAt)}</Td>
                    <Td>
                      {u.role === 'ADMIN' || self ? (
                        ROLE_LABEL[u.role]
                      ) : (
                        <Select
                          aria-label={`Role for ${u.fullName}`}
                          value={chosen}
                          className="h-8 w-44 text-sm"
                          onChange={(e) => {
                            const role = e.target.value as Role
                            setRoles({ ...roles, [u.id]: role })
                            if (u.status === 'APPROVED') act.mutate({ user: u, kind: 'role', role })
                          }}
                        >
                          <option value="JUNIOR">{ROLE_LABEL.JUNIOR}</option>
                          <option value="ATTENDING">{ROLE_LABEL.ATTENDING}</option>
                        </Select>
                      )}
                    </Td>
                    <Td>
                      <Badge tone={STATUS_TONE[u.status]}>{u.status.charAt(0) + u.status.slice(1).toLowerCase()}</Badge>
                      {u.decidedBy && <p className="m-0 mt-1 text-xs text-muted">by {u.decidedBy}</p>}
                    </Td>
                    <Td className="text-right whitespace-nowrap">
                      {!self && (
                        <div className="flex justify-end gap-2">
                          {u.status !== 'APPROVED' && (
                            <Button size="sm" disabled={act.isPending} onClick={() => act.mutate({ user: u, kind: 'approve', role: chosen })}>
                              Approve
                            </Button>
                          )}
                          {u.status === 'PENDING' && (
                            <Button size="sm" variant="outline" disabled={act.isPending} onClick={() => act.mutate({ user: u, kind: 'reject' })}>
                              Reject
                            </Button>
                          )}
                          {u.status === 'APPROVED' && u.role !== 'ADMIN' && (
                            <Button size="sm" variant="outline" disabled={act.isPending} onClick={() => act.mutate({ user: u, kind: 'disable' })}>
                              Disable
                            </Button>
                          )}
                        </div>
                      )}
                    </Td>
                  </tr>
                )
              })}
            </tbody>
          </Table>
        </Card>
      )}
    </>
  )
}
