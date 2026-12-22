import { useMutation, useQuery } from '@tanstack/react-query'
import { BookOpen, Send, ShieldAlert } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { PageHeader } from '@/components/layout/AppShell'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Alert, Spinner } from '@/components/ui/feedback'
import { Field, Textarea } from '@/components/ui/form'
import { ApiError, errorMessage, get, post } from '@/lib/api'
import type { AssistantAnswer, AssistantStatus } from '@/lib/types'

const EXAMPLES = [
  'When is a hemodialysis patient placed in Group 1, and what are the PTH targets for each group?',
  'How is corrected calcium calculated, and when is the dialysate calcium changed?',
  'What does KDIGO 2024 recommend about SGLT2 inhibitors in CKD?',
  'How should hyperkalemia be managed in people with CKD?',
]

const STATE_LABEL: Record<AssistantStatus['state'], string> = {
  NOT_CONFIGURED: 'Not configured',
  NOT_STARTED: 'Not indexed',
  INGESTING: 'Indexing guideline…',
  READY: 'Ready',
  FAILED: 'Indexing failed',
}

export function AssistantPage() {
  const [question, setQuestion] = useState('')
  const [error, setError] = useState<string | null>(null)
  const status = useQuery({
    queryKey: ['assistant-status'],
    queryFn: () => get<AssistantStatus>('/api/assistant/status'),
    refetchInterval: (q) => (q.state.data?.state === 'INGESTING' ? 5000 : false),
  })

  const ask = useMutation({
    mutationFn: (q: string) => post<AssistantAnswer>('/api/assistant/ask', { question: q }),
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const q = question.trim()
    if (!q) return setError('Type a question')
    if (q.length > 1000) return setError('Keep questions under 1000 characters')
    setError(null)
    ask.mutate(q)
  }

  const identifierBlocked = ask.error instanceof ApiError && ask.error.code === 'PATIENT_IDENTIFIER'
  const st = status.data

  return (
    <>
      <PageHeader
        title="Guideline assistant"
        description="Answers come only from the KDIGO 2024 CKD guideline and the hospital CKD-MBD protocol notes, with sources."
        actions={st && <Badge tone={st.state === 'READY' ? 'success' : st.state === 'FAILED' ? 'error' : 'warning'}>{STATE_LABEL[st.state]}</Badge>}
      />

      <Alert tone="warning" title="Do not enter patient details" className="mb-6">
        The assistant uses an external AI service and never receives patient records. Questions containing a registered patient name or MRN are blocked.
        Answers are educational support, not a prescription.
      </Alert>

      {st && st.state !== 'READY' && (
        <Alert tone={st.state === 'FAILED' ? 'error' : 'info'} className="mb-6">
          {st.state === 'NOT_CONFIGURED'
            ? 'The assistant is not configured on this server (no Groq API key). The rest of CKD Care works normally.'
            : st.state === 'INGESTING'
              ? 'The guideline is being indexed. This takes a few minutes the first time.'
              : st.state === 'FAILED'
                ? 'Indexing the guideline failed. An administrator can retry it.'
                : 'The guideline has not been indexed yet.'}
        </Alert>
      )}

      <div className="grid gap-6 lg:grid-cols-[3fr_2fr]">
        <div className="flex flex-col gap-6">
          <Card>
            <CardContent>
              <form onSubmit={submit} className="flex flex-col gap-3" noValidate>
                <Field id="question" label="Your question" error={error ?? undefined}>
                  <Textarea
                    id="question"
                    rows={3}
                    maxLength={1000}
                    value={question}
                    aria-invalid={error ? true : undefined}
                    onChange={(e) => setQuestion(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) submit(e)
                    }}
                  />
                </Field>
                <div className="flex items-center justify-between gap-3">
                  <span className="text-xs text-muted">{question.length}/1000 · Ctrl+Enter to send</span>
                  <Button type="submit" disabled={ask.isPending}>
                    <Send className="size-4" aria-hidden /> {ask.isPending ? 'Searching guideline…' : 'Ask'}
                  </Button>
                </div>
              </form>
            </CardContent>
          </Card>

          {ask.isPending && <Spinner label="Searching the guideline and drafting an answer…" />}

          {ask.isError &&
            (identifierBlocked ? (
              <Alert tone="error" title="Question blocked">
                <span className="flex items-start gap-2">
                  <ShieldAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
                  {errorMessage(ask.error)}
                </span>
              </Alert>
            ) : (
              <Alert tone="error" title="The assistant could not answer">
                <p className="m-0">{errorMessage(ask.error)}</p>
                <Button size="sm" variant="outline" className="mt-2" onClick={() => ask.mutate(question.trim())}>
                  Try again
                </Button>
              </Alert>
            ))}

          {ask.isSuccess && (
            <Card>
              <CardHeader>
                <CardTitle>Answer</CardTitle>
                <p className="m-0 text-sm text-muted">{ask.data.question}</p>
              </CardHeader>
              <CardContent className="flex flex-col gap-4">
                {!ask.data.grounded && <Alert tone="warning">No relevant guideline passage was found, so no answer is given.</Alert>}
                <div className="text-[15px] leading-relaxed whitespace-pre-line">{ask.data.answer}</div>
                {ask.data.sources.length > 0 && (
                  <div>
                    <p className="m-0 mb-2 text-xs font-bold tracking-wide text-muted uppercase">Sources</p>
                    <ol className="m-0 flex list-none flex-col gap-2 p-0">
                      {ask.data.sources.map((s) => (
                        <li key={s.index} className="rounded-md border border-line bg-paper p-3 text-sm">
                          <p className="m-0 font-bold">
                            [{s.index}] {s.title}
                            {s.page && `, page ${s.page}`}
                          </p>
                          {s.section && <p className="m-0 text-xs text-muted">{s.section}</p>}
                          <p className="m-0 mt-1 text-muted">{s.excerpt}</p>
                          {s.url && (
                            <a href={s.url} target="_blank" rel="noreferrer" className="text-xs">
                              Open guideline
                            </a>
                          )}
                        </li>
                      ))}
                    </ol>
                  </div>
                )}
              </CardContent>
            </Card>
          )}
        </div>

        <Card className="self-start">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <BookOpen className="size-5 text-brand" aria-hidden /> Example questions
            </CardTitle>
          </CardHeader>
          <CardContent className="flex flex-col gap-2">
            {EXAMPLES.map((ex) => (
              <button
                key={ex}
                type="button"
                className="cursor-pointer rounded-md border border-line bg-white p-3 text-left text-sm hover:border-brand hover:bg-pale"
                onClick={() => setQuestion(ex)}
              >
                {ex}
              </button>
            ))}
          </CardContent>
        </Card>
      </div>
    </>
  )
}
