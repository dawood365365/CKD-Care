import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { z } from 'zod'
import { PageHeader } from '@/components/layout/AppShell'
import { Button, ButtonLink } from '@/components/ui/button'
import { Card, CardContent, CardFooter } from '@/components/ui/card'
import { ErrorSummary, Spinner } from '@/components/ui/feedback'
import { Field, fieldAria, Input, Select } from '@/components/ui/form'
import { ApiError, errorMessage, get, post, put } from '@/lib/api'
import type { PatientDetail } from '@/lib/types'

const schema = z.object({
  mrn: z
    .string()
    .trim()
    .min(1, 'Enter the medical record number')
    .max(40, 'MRN must be at most 40 characters')
    .regex(/^[A-Za-z0-9-]+$/, 'MRN may contain letters, numbers and dashes only'),
  fullName: z.string().trim().min(1, "Enter the patient's full name").max(120),
  age: z.coerce.number<string | number>({ message: 'Enter the age' }).int('Enter whole years').min(0, 'Age cannot be negative').max(120, 'Age must be 120 or less'),
  sex: z.enum(['MALE', 'FEMALE', 'OTHER'], { message: 'Choose the recorded sex' }),
})
type FormInput = z.input<typeof schema>
type FormValues = z.output<typeof schema>

const LABELS = { mrn: 'Patient ID (MRN)', fullName: 'Full name', age: 'Age', sex: 'Recorded sex' }

export function PatientFormPage() {
  const { patientId } = useParams()
  const editing = !!patientId
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [serverError, setServerError] = useState<string | null>(null)
  const [existingId, setExistingId] = useState<number | null>(null)

  const existing = useQuery({
    queryKey: ['patient', patientId],
    queryFn: () => get<PatientDetail>(`/api/patients/${patientId}`),
    enabled: editing,
  })

  const form = useForm<FormInput, unknown, FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { mrn: '', fullName: '', age: '', sex: 'FEMALE' },
  })
  useEffect(() => {
    if (existing.data) {
      const p = existing.data
      form.reset({ mrn: p.mrn, fullName: p.fullName, age: p.age, sex: p.sex })
    }
  }, [existing.data, form])

  const save = useMutation({
    mutationFn: (values: FormValues) =>
      editing ? put<PatientDetail>(`/api/patients/${patientId}`, values) : post<PatientDetail>('/api/patients', values),
    onSuccess: (p) => {
      queryClient.invalidateQueries({ queryKey: ['patients'] })
      queryClient.setQueryData(['patient', String(p.id)], p)
      toast.success(editing ? 'Patient details updated' : `Patient ${p.fullName} registered`)
      navigate(`/patients/${p.id}`)
    },
    onError: (e) => {
      if (e instanceof ApiError) {
        Object.entries(e.fieldErrors).forEach(([f, m]) => form.setError(f as keyof FormInput, { message: m }))
        if (e.code === 'DUPLICATE_MRN') {
          form.setError('mrn', { message: e.message })
          setExistingId((e.problem.existingPatientId as number | undefined) ?? null)
          return
        }
        if (!Object.keys(e.fieldErrors).length) setServerError(e.message)
      } else setServerError(errorMessage(e))
    },
  })

  if (editing && existing.isPending) return <Spinner />
  const errors = form.formState.errors
  const fieldErrors = Object.fromEntries(Object.entries(errors).map(([k, v]) => [k, v?.message ?? '']))

  return (
    <>
      <PageHeader
        title={editing ? 'Edit patient details' : 'Register patient'}
        description={editing ? existing.data?.fullName : 'Each patient needs a unique hospital MRN.'}
        back={<Link to={editing ? `/patients/${patientId}` : '/patients'}>← Back</Link>}
      />
      <form
        noValidate
        onSubmit={form.handleSubmit((v) => {
          setServerError(null)
          setExistingId(null)
          save.mutate(v)
        })}
      >
        <Card className="max-w-2xl">
          <CardContent className="flex flex-col gap-5">
            <ErrorSummary errors={fieldErrors} labels={LABELS} message={serverError ?? undefined} />
            {existingId && (
              <p className="m-0 rounded-md bg-pale px-4 py-3 text-sm">
                This MRN is already registered. <Link to={`/patients/${existingId}`}>Open the existing patient</Link> instead.
              </p>
            )}
            <Field id="mrn" label="Patient ID (MRN)" hint="Hospital medical record number – checked for duplicates." error={errors.mrn?.message}>
              <Input {...fieldAria('mrn', errors.mrn?.message, true)} {...form.register('mrn')} />
            </Field>
            <Field id="fullName" label="Full name" error={errors.fullName?.message}>
              <Input {...fieldAria('fullName', errors.fullName?.message)} {...form.register('fullName')} />
            </Field>
            <div className="grid gap-5 sm:grid-cols-2">
              <Field id="age" label="Age (years)" error={errors.age?.message}>
                <Input {...fieldAria('age', errors.age?.message)} inputMode="numeric" {...form.register('age')} />
              </Field>
              <Field id="sex" label="Recorded sex" error={errors.sex?.message}>
                <Select {...fieldAria('sex', errors.sex?.message)} {...form.register('sex')}>
                  <option value="FEMALE">Female</option>
                  <option value="MALE">Male</option>
                  <option value="OTHER">Other</option>
                </Select>
              </Field>
            </div>
            <p className="m-0 text-sm text-muted">Care pathway: Hemodialysis (CKD-MBD)</p>
          </CardContent>
          <CardFooter>
            <ButtonLink to={editing ? `/patients/${patientId}` : '/patients'} variant="outline">
              Cancel
            </ButtonLink>
            <Button type="submit" disabled={save.isPending}>
              {save.isPending ? 'Saving…' : editing ? 'Save changes' : 'Create patient'}
            </Button>
          </CardFooter>
        </Card>
      </form>
    </>
  )
}
