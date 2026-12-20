import { AlertTriangle, CheckCircle2, Info, Loader2, XCircle } from 'lucide-react'
import { useEffect, useRef, type ReactNode } from 'react'
import { cn } from '@/lib/utils'

type Tone = 'info' | 'success' | 'warning' | 'error'

const toneStyles: Record<Tone, string> = {
  info: 'border-link/30 bg-blue-50 text-ink',
  success: 'border-ok/30 bg-ok-bg text-ok',
  warning: 'border-warn/30 bg-warn-bg text-warn',
  error: 'border-err/30 bg-err-bg text-err',
}
const toneIcon: Record<Tone, ReactNode> = {
  info: <Info className="size-5 shrink-0 text-link" aria-hidden />,
  success: <CheckCircle2 className="size-5 shrink-0" aria-hidden />,
  warning: <AlertTriangle className="size-5 shrink-0" aria-hidden />,
  error: <XCircle className="size-5 shrink-0" aria-hidden />,
}

export function Alert({ tone = 'info', title, children, className }: { tone?: Tone; title?: ReactNode; children?: ReactNode; className?: string }) {
  return (
    <div role={tone === 'error' ? 'alert' : 'status'} className={cn('flex gap-3 rounded-md border px-4 py-3 text-sm', toneStyles[tone], className)}>
      {toneIcon[tone]}
      <div className="flex flex-col gap-1">
        {title && <p className="m-0 font-bold">{title}</p>}
        {children && <div className="text-ink">{children}</div>}
      </div>
    </div>
  )
}

/**
 * GOV.UK-style error summary: focused when it appears, each message links to its field.
 * `labels` maps field names to human labels; unknown fields fall back to the raw name.
 */
export function ErrorSummary({ errors, labels = {}, message }: { errors: Record<string, string>; labels?: Record<string, string>; message?: string }) {
  const ref = useRef<HTMLDivElement>(null)
  const entries = Object.entries(errors)
  useEffect(() => {
    if (entries.length || message) ref.current?.focus()
  }, [entries.length, message])
  if (!entries.length && !message) return null
  return (
    <div ref={ref} tabIndex={-1} role="alert" aria-labelledby="error-summary-title" className="rounded-md border-2 border-err bg-white p-4 focus:outline-none">
      <h2 id="error-summary-title" className="m-0 mb-2 text-base font-bold text-err">
        There is a problem
      </h2>
      {message && <p className="m-0 mb-1 text-sm">{message}</p>}
      {entries.length > 0 && (
        <ul className="m-0 list-none space-y-1 p-0">
          {entries.map(([field, msg]) => (
            <li key={field}>
              <a href={`#${field}`} className="text-sm font-bold text-err underline">
                {labels[field] ? `${labels[field]}: ` : ''}
                {msg}
              </a>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

export function Spinner({ label = 'Loading…', className }: { label?: string; className?: string }) {
  return (
    <div role="status" className={cn('flex items-center gap-2 text-sm text-muted', className)}>
      <Loader2 className="size-4 animate-spin" aria-hidden />
      {label}
    </div>
  )
}

export function EmptyState({ title, children, action }: { title: string; children?: ReactNode; action?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-2 rounded-lg border border-dashed border-line bg-white px-6 py-10 text-center">
      <p className="m-0 font-bold">{title}</p>
      {children && <div className="max-w-md text-sm text-muted">{children}</div>}
      {action}
    </div>
  )
}
