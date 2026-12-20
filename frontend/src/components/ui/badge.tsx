import type { ReactNode } from 'react'
import { SECTION_LABEL, STATUS_LABEL } from '@/lib/format'
import type { PrescriptionStatus, PthSection } from '@/lib/types'
import { cn } from '@/lib/utils'

type Tone = 'neutral' | 'brand' | 'info' | 'success' | 'warning' | 'error'

const tones: Record<Tone, string> = {
  neutral: 'bg-slate-100 text-slate-700 border-slate-200',
  brand: 'bg-pale text-nav border-mint',
  info: 'bg-blue-50 text-link border-blue-200',
  success: 'bg-ok-bg text-ok border-green-200',
  warning: 'bg-warn-bg text-warn border-amber-200',
  error: 'bg-err-bg text-err border-red-200',
}

export function Badge({ tone = 'neutral', children, className }: { tone?: Tone; children: ReactNode; className?: string }) {
  return (
    <span className={cn('inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-bold whitespace-nowrap', tones[tone], className)}>
      {children}
    </span>
  )
}

const statusTone: Record<PrescriptionStatus, Tone> = {
  DRAFT: 'neutral',
  SUBMITTED: 'warning',
  RETURNED: 'error',
  APPROVED: 'success',
}

export function StatusBadge({ status }: { status: PrescriptionStatus | null | undefined }) {
  if (!status) return <Badge tone="neutral">No decision yet</Badge>
  return <Badge tone={statusTone[status]}>{STATUS_LABEL[status]}</Badge>
}

const sectionTone: Record<PthSection, Tone> = { HIGH: 'error', TARGET: 'success', LOW: 'info' }

export function SectionBadge({ section }: { section: PthSection | null | undefined }) {
  if (!section) return null
  return <Badge tone={sectionTone[section]}>{SECTION_LABEL[section]}</Badge>
}

export function GroupBadge({ group }: { group: number | null | undefined }) {
  if (!group) return null
  return (
    <Badge tone="brand" className="font-bold">
      Group {group} · {group === 1 ? 'calcification +' : 'calcification −'}
    </Badge>
  )
}
