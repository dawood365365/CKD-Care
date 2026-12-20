/**
 * Thin fetch wrapper for the CKD Care API.
 * - Session cookie auth (credentials: same-origin) + Spring Security SPA CSRF (XSRF-TOKEN cookie → X-XSRF-TOKEN header).
 * - Errors become ApiError with the server's problem-document fields (code, detail, field errors).
 * - A 401 on a protected call raises the "session expired" event so the app can return to sign-in.
 */

export interface Problem {
  status: number
  code?: string
  detail?: string
  title?: string
  errors?: Record<string, string>
  [key: string]: unknown
}

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: Record<string, string>
  readonly problem: Problem

  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? `Request failed (${problem.status})`)
    this.name = 'ApiError'
    this.status = problem.status
    this.code = problem.code ?? 'ERROR'
    this.fieldErrors = problem.errors ?? {}
    this.problem = problem
  }
}

const SESSION_EXPIRED_EVENT = 'ckd:session-expired'
let lastActivity = Date.now()

export function onSessionExpired(handler: () => void): () => void {
  window.addEventListener(SESSION_EXPIRED_EVENT, handler)
  return () => window.removeEventListener(SESSION_EXPIRED_EVENT, handler)
}

export function millisSinceLastActivity() {
  return Date.now() - lastActivity
}

function readCookie(name: string): string | null {
  const match = document.cookie.split('; ').find((c) => c.startsWith(`${name}=`))
  return match ? decodeURIComponent(match.split('=')[1]) : null
}

export async function ensureCsrfToken(force = false) {
  if (force || !readCookie('XSRF-TOKEN')) {
    await fetch('/api/auth/csrf', { credentials: 'same-origin' })
  }
}

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE'

interface RequestOptions {
  method?: Method
  body?: unknown
  /** Do not treat 401 as session expiry (sign-in page, initial "who am I"). */
  anonymous?: boolean
}

async function send(path: string, method: Method, body: unknown): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') {
    await ensureCsrfToken()
    const token = readCookie('XSRF-TOKEN')
    if (token) headers['X-XSRF-TOKEN'] = token
  }
  return fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

async function toProblem(res: Response): Promise<Problem> {
  try {
    const data = (await res.json()) as Problem
    return { ...data, status: res.status }
  } catch {
    return { status: res.status, detail: res.status >= 500 ? 'The server is unavailable. Please try again.' : undefined }
  }
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const method = options.method ?? 'GET'
  let res: Response
  try {
    res = await send(path, method, options.body)
    if (res.status === 403 && method !== 'GET') {
      const problem = await toProblem(res.clone())
      if (problem.code === 'CSRF_INVALID') {
        await ensureCsrfToken(true)
        res = await send(path, method, options.body)
      }
    }
  } catch {
    throw new ApiError({ status: 0, code: 'NETWORK', detail: 'Cannot reach the server. Check your connection and try again.' })
  }

  if (res.status === 401 && !options.anonymous) {
    window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
  }
  if (!res.ok) {
    throw new ApiError(await toProblem(res))
  }
  lastActivity = Date.now()
  if (res.status === 204) return undefined as T
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}

export const get = <T>(path: string, anonymous = false) => api<T>(path, { anonymous })
export const post = <T>(path: string, body?: unknown, anonymous = false) => api<T>(path, { method: 'POST', body, anonymous })
export const put = <T>(path: string, body?: unknown) => api<T>(path, { method: 'PUT', body })

/** Turn any thrown value into a user-facing message. */
export function errorMessage(err: unknown): string {
  if (err instanceof ApiError) return err.message
  if (err instanceof Error) return err.message
  return 'Something went wrong'
}
