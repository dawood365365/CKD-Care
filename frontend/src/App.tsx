import { lazy, Suspense } from 'react'
import { Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { AppShell } from './components/layout/AppShell'
import { Spinner } from './components/ui/feedback'
import { AdminApprovalsPage } from './pages/AdminApprovalsPage'
import { AdminRecordsPage } from './pages/AdminRecordsPage'
import { AssistantPage } from './pages/AssistantPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { OverviewPage } from './pages/OverviewPage'
import { PatientDetailPage } from './pages/PatientDetailPage'
import { PatientFormPage } from './pages/PatientFormPage'
import { PatientsPage } from './pages/PatientsPage'
import { PrescriptionDetailPage } from './pages/PrescriptionDetailPage'
import { PrescriptionEditorPage } from './pages/PrescriptionEditorPage'
import { PrescriptionsPage } from './pages/PrescriptionsPage'
import { RequestAccessPage } from './pages/RequestAccessPage'
import { ReviewPage } from './pages/ReviewPage'
import { SessionExpiredPage } from './pages/SessionExpiredPage'
import { SignInPage } from './pages/SignInPage'
import { VisitFormPage } from './pages/VisitFormPage'

// Recharts is large: load the trends page on demand.
const TrendsPage = lazy(() => import('./pages/TrendsPage').then((m) => ({ default: m.TrendsPage })))
const trends = (
  <Suspense fallback={<Spinner />}>
    <TrendsPage />
  </Suspense>
)

const CLINICAL = ['JUNIOR', 'ATTENDING'] as const

export function App() {
  return (
    <Routes>
      <Route path="/sign-in" element={<SignInPage />} />
      <Route path="/request-access" element={<RequestAccessPage />} />
      <Route path="/session-expired" element={<SessionExpiredPage />} />

      <Route
        element={
          <RequireAuth>
            <AppShell />
          </RequireAuth>
        }
      >
        <Route index element={<OverviewPage />} />
        <Route path="assistant" element={<AssistantPage />} />

        <Route path="patients" element={<RequireAuth roles={[...CLINICAL]}><PatientsPage /></RequireAuth>} />
        <Route path="patients/new" element={<RequireAuth roles={[...CLINICAL]}><PatientFormPage /></RequireAuth>} />
        <Route path="patients/:patientId" element={<RequireAuth roles={[...CLINICAL]}><PatientDetailPage /></RequireAuth>} />
        <Route path="patients/:patientId/edit" element={<RequireAuth roles={[...CLINICAL]}><PatientFormPage /></RequireAuth>} />
        <Route path="patients/:patientId/visits/new" element={<RequireAuth roles={[...CLINICAL]}><VisitFormPage /></RequireAuth>} />
        <Route path="patients/:patientId/trends" element={<RequireAuth roles={[...CLINICAL]}>{trends}</RequireAuth>} />
        <Route path="visits/:visitId/edit" element={<RequireAuth roles={[...CLINICAL]}><VisitFormPage /></RequireAuth>} />
        <Route path="visits/:visitId/review" element={<RequireAuth roles={[...CLINICAL]}><ReviewPage /></RequireAuth>} />
        <Route path="visits/:visitId/prescription" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionEditorPage /></RequireAuth>} />
        <Route path="prescriptions" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionsPage /></RequireAuth>} />
        <Route path="prescriptions/:prescriptionId" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionDetailPage /></RequireAuth>} />
        <Route path="trends" element={<RequireAuth roles={[...CLINICAL]}>{trends}</RequireAuth>} />

        <Route path="admin/approvals" element={<RequireAuth roles={['ADMIN']}><AdminApprovalsPage /></RequireAuth>} />
        <Route path="admin/records" element={<RequireAuth roles={['ADMIN']}><AdminRecordsPage /></RequireAuth>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
