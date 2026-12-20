import { Activity, ClipboardCheck, FileText, LayoutDashboard, LogOut, Menu, MessageSquareText, ShieldCheck, Users, X } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { NavLink, Outlet } from 'react-router'
import { useAuth } from '@/auth/AuthProvider'
import { ROLE_LABEL } from '@/lib/format'
import type { Role } from '@/lib/types'
import { cn } from '@/lib/utils'

interface NavItem {
  to: string
  label: string
  icon: ReactNode
  roles: Role[]
}

const NAV: NavItem[] = [
  { to: '/', label: 'Overview', icon: <LayoutDashboard className="size-4" />, roles: ['JUNIOR', 'ATTENDING', 'ADMIN'] },
  { to: '/patients', label: 'Patients', icon: <Users className="size-4" />, roles: ['JUNIOR', 'ATTENDING'] },
  { to: '/prescriptions', label: 'Prescriptions', icon: <ClipboardCheck className="size-4" />, roles: ['JUNIOR', 'ATTENDING'] },
  { to: '/trends', label: 'Lab trends', icon: <Activity className="size-4" />, roles: ['JUNIOR', 'ATTENDING'] },
  { to: '/assistant', label: 'Guideline assistant', icon: <MessageSquareText className="size-4" />, roles: ['JUNIOR', 'ATTENDING', 'ADMIN'] },
  { to: '/admin/approvals', label: 'Account approvals', icon: <ShieldCheck className="size-4" />, roles: ['ADMIN'] },
  { to: '/admin/records', label: 'Records', icon: <FileText className="size-4" />, roles: ['ADMIN'] },
]

export function AppShell() {
  const { user, logout } = useAuth()
  const [open, setOpen] = useState(false)
  if (!user) return null
  const items = NAV.filter((n) => n.roles.includes(user.role))

  const nav = (
    <nav aria-label="Main" className="flex flex-col gap-1">
      {items.map((item) => (
        <NavLink
          key={item.to}
          to={item.to}
          end={item.to === '/'}
          onClick={() => setOpen(false)}
          className={({ isActive }) =>
            cn(
              'flex items-center gap-3 rounded-md border-l-4 px-3 py-2.5 text-[15px] no-underline',
              isActive ? 'border-white bg-mint font-bold text-nav' : 'border-transparent text-white hover:bg-white/10',
            )
          }
        >
          {item.icon}
          {item.label}
        </NavLink>
      ))}
    </nav>
  )

  return (
    <div className="min-h-screen lg:grid lg:grid-cols-[240px_1fr]">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:z-50 focus:bg-white focus:p-2">
        Skip to content
      </a>

      {/* Sidebar (desktop) */}
      <aside className="hidden flex-col gap-6 bg-nav px-4 py-6 lg:flex">
        <Brand />
        {nav}
      </aside>

      <div className="flex min-w-0 flex-col">
        <header className="flex items-center justify-between gap-3 border-b border-line bg-white px-4 py-3 lg:px-8">
          <div className="flex items-center gap-3">
            <button
              type="button"
              className="rounded-md p-2 text-nav hover:bg-pale lg:hidden"
              aria-label={open ? 'Close menu' : 'Open menu'}
              aria-expanded={open}
              onClick={() => setOpen((o) => !o)}
            >
              {open ? <X className="size-5" /> : <Menu className="size-5" />}
            </button>
            <p className="m-0 text-sm text-muted">
              <span className="font-bold text-ink lg:hidden">CKD Care · </span>Hospital workspace / CKD-MBD
            </p>
          </div>
          <div className="flex items-center gap-3">
            <div className="hidden text-right text-sm sm:block">
              <p className="m-0 font-bold">{user.fullName}</p>
              <p className="m-0 text-xs text-muted">{ROLE_LABEL[user.role]}</p>
            </div>
            <button
              type="button"
              onClick={() => void logout()}
              className="flex items-center gap-2 rounded-md border border-line px-3 py-1.5 text-sm font-bold hover:bg-paper"
            >
              <LogOut className="size-4" aria-hidden /> Sign out
            </button>
          </div>
        </header>

        {/* Compact navigation (≤ 1024 px) */}
        {open && <div className="bg-nav px-4 py-4 lg:hidden">{nav}</div>}

        <main id="main" className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 lg:px-8 lg:py-8">
          <Outlet />
        </main>
        <footer className="border-t border-line px-4 py-3 text-center text-xs text-muted lg:px-8">
          CKD Care – training and decision support. Recommendations must be checked by the treating doctor.
        </footer>
      </div>
    </div>
  )
}

export function Brand({ light = true }: { light?: boolean }) {
  return (
    <div className="flex items-center gap-3 px-2">
      <img src="/favicon.svg" alt="" className="size-9" />
      <div>
        <p className={cn('m-0 text-lg font-bold', light ? 'text-white' : 'text-nav')}>CKD Care</p>
        <p className={cn('m-0 text-xs', light ? 'text-mint' : 'text-muted')}>CKD-MBD workspace</p>
      </div>
    </div>
  )
}

export function PageHeader({ title, description, actions, back }: { title: string; description?: ReactNode; actions?: ReactNode; back?: ReactNode }) {
  return (
    <div className="mb-6 flex flex-col gap-3">
      {back}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="m-0 text-[28px] leading-tight font-bold text-ink lg:text-[32px]">{title}</h1>
          {description && <div className="mt-1 text-[15px] text-muted">{description}</div>}
        </div>
        {actions && <div className="flex flex-wrap gap-3">{actions}</div>}
      </div>
    </div>
  )
}
