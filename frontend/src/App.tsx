import { Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth'
import { AppShell } from './components/layout/AppShell'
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

        <Route path="patients" element={<RequireAuth roles={[...CLINICAL]}><PatientsPage /></RequireAuth>} />
        <Route path="patients/new" element={<RequireAuth roles={[...CLINICAL]}><PatientFormPage /></RequireAuth>} />
        <Route path="patients/:patientId" element={<RequireAuth roles={[...CLINICAL]}><PatientDetailPage /></RequireAuth>} />
        <Route path="patients/:patientId/edit" element={<RequireAuth roles={[...CLINICAL]}><PatientFormPage /></RequireAuth>} />
        <Route path="patients/:patientId/visits/new" element={<RequireAuth roles={[...CLINICAL]}><VisitFormPage /></RequireAuth>} />
        <Route path="visits/:visitId/edit" element={<RequireAuth roles={[...CLINICAL]}><VisitFormPage /></RequireAuth>} />
        <Route path="visits/:visitId/review" element={<RequireAuth roles={[...CLINICAL]}><ReviewPage /></RequireAuth>} />
        <Route path="visits/:visitId/prescription" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionEditorPage /></RequireAuth>} />
        <Route path="prescriptions" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionsPage /></RequireAuth>} />
        <Route path="prescriptions/:prescriptionId" element={<RequireAuth roles={[...CLINICAL]}><PrescriptionDetailPage /></RequireAuth>} />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
