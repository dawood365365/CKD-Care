import type { PrescriptionStatus, PthSection, Role, TreatmentAction } from './types'

const dateFmt = new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' })
const dateTimeFmt = new Intl.DateTimeFormat('en-GB', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

/** "2026-11-15" → "15 Nov 2026" (dates are parsed as local calendar dates, not UTC instants). */
export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—'
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number)
  return dateFmt.format(new Date(y, m - 1, d))
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—'
  return dateTimeFmt.format(new Date(iso))
}

export function todayIso(): string {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

export function formatNumber(value: number | null | undefined, digits = 1): string {
  if (value === null || value === undefined || Number.isNaN(value)) return '—'
  return Number.isInteger(value) && digits <= 1 ? String(value) : value.toFixed(digits).replace(/\.0+$/, '')
}

export const ROLE_LABEL: Record<Role, string> = {
  JUNIOR: 'Junior doctor',
  ATTENDING: 'Attending doctor',
  ADMIN: 'Administrator',
}

export const SECTION_LABEL: Record<PthSection, string> = {
  HIGH: 'PTH above target',
  TARGET: 'PTH within target',
  LOW: 'PTH below target',
}

export const STATUS_LABEL: Record<PrescriptionStatus, string> = {
  DRAFT: 'Draft',
  SUBMITTED: 'Awaiting approval',
  RETURNED: 'Returned',
  APPROVED: 'Approved',
}

export function actionTone(action: TreatmentAction): 'up' | 'down' | 'stop' | 'same' {
  switch (action) {
    case 'START_OR_INCREASE':
    case 'INCREASE_BY_0_25':
      return 'up'
    case 'DECREASE':
    case 'REDUCE_BY_0_25':
      return 'down'
    case 'STOP':
    case 'SWITCH_TO_CALCITRIOL':
      return 'stop'
    default:
      return 'same'
  }
}

export const UNITS = {
  pth: 'pg/mL',
  calcium: 'mg/dL',
  albumin: 'g/dL',
  phosphate: 'mg/dL',
  vitaminD25: 'ng/mL',
  dialysate: 'mmol/L',
} as const
