import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { z } from 'zod'
import { useAuth } from '@/auth/AuthProvider'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Alert, ErrorSummary } from '@/components/ui/feedback'
import { Field, fieldAria, Input } from '@/components/ui/form'
import { ApiError, errorMessage } from '@/lib/api'
import { AuthLayout } from './AuthLayout'

const schema = z.object({
  username: z.string().trim().min(1, 'Enter your username'),
  password: z.string().min(1, 'Enter your password'),
})
type FormValues = z.infer<typeof schema>

export function SignInPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [serverError, setServerError] = useState<{ message: string; pending: boolean } | null>(null)
  const form = useForm<FormValues>({ resolver: zodResolver(schema), defaultValues: { username: '', password: '' } })
  const errors = form.formState.errors

  if (user) return <Navigate to="/" replace />
  const from = (location.state as { from?: string } | null)?.from ?? '/'

  const onSubmit = form.handleSubmit(async (values) => {
    setServerError(null)
    try {
      await login(values.username, values.password)
      navigate(from, { replace: true })
    } catch (e) {
      setServerError({ message: errorMessage(e), pending: e instanceof ApiError && e.code === 'ACCOUNT_PENDING' })
    }
  })

  const fieldErrors = Object.fromEntries(Object.entries(errors).map(([k, v]) => [k, v?.message ?? '']))

  return (
    <AuthLayout title="Sign in" subtitle="Use your hospital CKD Care account.">
      <Card>
        <CardContent>
          <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
            <ErrorSummary errors={fieldErrors} labels={{ username: 'Username', password: 'Password' }} />
            {serverError &&
              (serverError.pending ? (
                <Alert tone="warning" title="Access request pending">
                  {serverError.message}
                </Alert>
              ) : (
                <Alert tone="error" title="Sign-in failed">
                  {serverError.message}
                </Alert>
              ))}
            <Field id="username" label="Username" error={errors.username?.message}>
              <Input {...fieldAria('username', errors.username?.message)} autoComplete="username" {...form.register('username')} />
            </Field>
            <Field id="password" label="Password" error={errors.password?.message}>
              <Input
                {...fieldAria('password', errors.password?.message)}
                type="password"
                autoComplete="current-password"
                {...form.register('password')}
              />
            </Field>
            <Button type="submit" size="lg" disabled={form.formState.isSubmitting}>
              {form.formState.isSubmitting ? 'Signing in…' : 'Sign in'}
            </Button>
          </form>
        </CardContent>
      </Card>
      <p className="mt-5 text-sm text-muted">
        New to CKD Care? <Link to="/request-access">Request access</Link> – an administrator approves new accounts.
      </p>
    </AuthLayout>
  )
}
