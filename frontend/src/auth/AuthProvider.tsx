import { useQuery, useQueryClient } from '@tanstack/react-query'
import { createContext, useCallback, useContext, useEffect, useMemo, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { ApiError, get, millisSinceLastActivity, onSessionExpired, post } from '@/lib/api'
import type { Me, Role } from '@/lib/types'

/** Must match server.servlet.session.timeout (15 minutes). */
export const SESSION_TIMEOUT_MS = 15 * 60 * 1000

interface AuthContextValue {
  user: Me | null
  loading: boolean
  login: (username: string, password: string) => Promise<Me>
  logout: () => Promise<void>
  hasRole: (...roles: Role[]) => boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

async function fetchMe(): Promise<Me | null> {
  try {
    return await get<Me>('/api/auth/me', true)
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) return null
    throw e
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const me = useQuery({ queryKey: ['me'], queryFn: fetchMe, retry: false, staleTime: Infinity })
  const user = me.data ?? null

  const expire = useCallback(() => {
    if (!queryClient.getQueryData(['me'])) return
    queryClient.clear()
    queryClient.setQueryData(['me'], null)
    navigate('/session-expired', { replace: true })
  }, [queryClient, navigate])

  // Server said 401 on a protected call → the session has ended.
  useEffect(() => onSessionExpired(expire), [expire])

  // Idle timeout: the server drops the session after 15 minutes without requests.
  useEffect(() => {
    if (!user) return
    const timer = window.setInterval(() => {
      if (millisSinceLastActivity() > SESSION_TIMEOUT_MS) expire()
    }, 30_000)
    return () => window.clearInterval(timer)
  }, [user, expire])

  const login = useCallback(
    async (username: string, password: string) => {
      const result = await post<Me>('/api/auth/login', { username, password }, true)
      queryClient.clear()
      queryClient.setQueryData(['me'], result)
      return result
    },
    [queryClient],
  )

  const logout = useCallback(async () => {
    try {
      await post('/api/auth/logout', undefined, true)
    } finally {
      queryClient.clear()
      queryClient.setQueryData(['me'], null)
      navigate('/sign-in', { replace: true })
    }
  }, [queryClient, navigate])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      loading: me.isPending,
      login,
      logout,
      hasRole: (...roles: Role[]) => !!user && roles.includes(user.role),
    }),
    [user, me.isPending, login, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
