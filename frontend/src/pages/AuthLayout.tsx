import type { ReactNode } from 'react'
import { Brand } from '@/components/layout/AppShell'

/** Split layout for sign-in / request-access / session-expired screens. */
export function AuthLayout({ title, subtitle, children }: { title: string; subtitle?: ReactNode; children: ReactNode }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-[minmax(320px,440px)_1fr]">
      <aside className="flex flex-col justify-between gap-8 bg-nav px-8 py-10 text-white">
        <Brand />
        <div className="hidden lg:block">
          <p className="m-0 text-2xl leading-snug font-bold">Lab results, protocol guidance and comparable cases in one place.</p>
          <p className="mt-3 mb-0 text-mint">For hemodialysis CKD-MBD care at the hospital. Suggestions support – never replace – the clinician's decision.</p>
        </div>
        <p className="m-0 hidden text-xs text-mint lg:block">All demo records are synthetic.</p>
      </aside>
      <main className="flex items-center justify-center bg-paper px-4 py-10">
        <div className="w-full max-w-md">
          <h1 className="m-0 text-[32px] font-bold">{title}</h1>
          {subtitle && <p className="mt-1 mb-6 text-muted">{subtitle}</p>}
          {children}
        </div>
      </main>
    </div>
  )
}
