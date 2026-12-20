import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router'
import { z } from 'zod'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Alert, ErrorSummary } from '@/components/ui/feedback'
import { Field, fieldAria, Input, Select } from '@/components/ui/form'
import { ApiError, errorMessage, post } from '@/lib/api'
import { AuthLayout } from './AuthLayout'

const schema = z.object({
  fullName: z.string().trim().min(1, 'Enter your full name').max(120),
  email: z.union([z.literal(''), z.string().trim().email('Enter a valid email address')]),
  username: z
    .string()
    .trim()
    .min(3, 'Username must be 3–60 characters')
    .max(60, 'Username must be 3–60 characters')
    .regex(/^[A-Za-z0-9._-]+$/, 'Use letters, numbers, dots, dashes or underscores'),
  password: z.string().min(8, 'Password must be at least 8 characters').max(100),
  requestedRole: z.enum(['JUNIOR', 'ATTENDING'], { message: 'Choose the role you are requesting' }),
})
type FormValues = z.infer<typeof schema>

const LABELS: Record<string, string> = {
  fullName: 'Full name',
  email: 'Hospital email',
  username: 'Username',
  password: 'Password',
  requestedRole: 'Requested role',
}

export function RequestAccessPage() {
  const [done, setDone] = useState<string | null>(null)
  const [serverError, setServerError] = useState<string | null>(null)
  const form = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { fullName: '', email: '', username: '', password: '', requestedRole: 'JUNIOR' },
  })
  const errors = form.formState.errors

  const onSubmit = form.handleSubmit(async (values) => {
    setServerError(null)
    try {
      const res = await post<{ message: string }>('/api/auth/signup', values, true)
      setDone(res.message)
    } catch (e) {
      if (e instanceof ApiError) {
        Object.entries(e.fieldErrors).forEach(([field, message]) => form.setError(field as keyof FormValues, { message }))
        if (e.code === 'USERNAME_TAKEN') form.setError('username', { message: e.message })
        if (!Object.keys(e.fieldErrors).length && e.code !== 'USERNAME_TAKEN') setServerError(e.message)
      } else setServerError(errorMessage(e))
    }
  })

  if (done) {
    return (
      <AuthLayout title="Request sent">
        <Alert tone="success" title="Your request was received">
          {done}
        </Alert>
        <ButtonLink to="/sign-in" className="mt-6">
          Back to sign in
        </ButtonLink>
      </AuthLayout>
    )
  }

  const fieldErrors = Object.fromEntries(Object.entries(errors).map(([k, v]) => [k, v?.message ?? '']))
  return (
    <AuthLayout title="Request access" subtitle="Hospital staff only. An administrator reviews every request.">
      <Card>
        <CardContent>
          <form onSubmit={onSubmit} noValidate className="flex flex-col gap-5">
            <ErrorSummary errors={fieldErrors} labels={LABELS} message={serverError ?? undefined} />
            <Field id="fullName" label="Full name" error={errors.fullName?.message}>
              <Input {...fieldAria('fullName', errors.fullName?.message)} autoComplete="name" {...form.register('fullName')} />
            </Field>
            <Field id="email" label="Hospital email" optional error={errors.email?.message}>
              <Input {...fieldAria('email', errors.email?.message)} type="email" autoComplete="email" {...form.register('email')} />
            </Field>
            <Field id="requestedRole" label="Requested role" error={errors.requestedRole?.message}>
              <Select {...fieldAria('requestedRole', errors.requestedRole?.message)} {...form.register('requestedRole')}>
                <option value="JUNIOR">Junior doctor – prepares visits and prescription drafts</option>
                <option value="ATTENDING">Attending doctor – approves prescriptions</option>
              </Select>
            </Field>
            <Field id="username" label="Username" hint="Letters, numbers, dots, dashes or underscores." error={errors.username?.message}>
              <Input {...fieldAria('username', errors.username?.message, true)} autoComplete="username" {...form.register('username')} />
            </Field>
            <Field id="password" label="Password" hint="At least 8 characters." error={errors.password?.message}>
              <Input
                {...fieldAria('password', errors.password?.message, true)}
                type="password"
                autoComplete="new-password"
                {...form.register('password')}
              />
            </Field>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <Link to="/sign-in">Back to sign in</Link>
              <Button type="submit" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting ? 'Sending…' : 'Send request'}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </AuthLayout>
  )
}
