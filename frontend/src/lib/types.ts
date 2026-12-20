// Types mirroring the Spring Boot API DTOs.

export type Role = 'JUNIOR' | 'ATTENDING' | 'ADMIN'
export type AccountStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISABLED'
export type Sex = 'MALE' | 'FEMALE' | 'OTHER'
export type EchoResult = 'POSITIVE' | 'NEGATIVE'
export type PthSection = 'HIGH' | 'TARGET' | 'LOW'
export type PrescriptionStatus = 'DRAFT' | 'SUBMITTED' | 'RETURNED' | 'APPROVED'
export type TreatmentTarget = 'CINACALCET' | 'CALCITRIOL' | 'VITAMIN_D_ANALOG' | 'CPB' | 'NCPB' | 'DIALYSATE_CALCIUM'
export type TreatmentAction =
  | 'START_OR_INCREASE'
  | 'MAINTAIN'
  | 'DECREASE'
  | 'STOP'
  | 'SWITCH_TO_CALCITRIOL'
  | 'INCREASE_BY_0_25'
  | 'REDUCE_BY_0_25'
export type DrugClass = 'CINACALCET' | 'CALCITRIOL' | 'VITAMIN_D_ANALOG' | 'CPB' | 'NCPB' | 'NUTRITIONAL_VITAMIN_D'
export type Frequency =
  | 'ONCE_DAILY'
  | 'TWICE_DAILY'
  | 'THREE_TIMES_DAILY'
  | 'THREE_TIMES_WEEKLY'
  | 'ONCE_WEEKLY'
  | 'ONCE_MONTHLY'

export interface Me {
  id: number
  username: string
  fullName: string
  role: Role
}

export interface UserSummary {
  id: number
  username: string
  fullName: string
  email: string | null
  role: Role
  status: AccountStatus
  createdAt: string
  decidedBy: string | null
  decidedAt: string | null
}

export interface LatestVisit {
  visitId: number
  visitDate: string
  group: number
  pthSection: PthSection
  prescriptionStatus: PrescriptionStatus | null
}

export interface PatientSummary {
  id: number
  mrn: string
  fullName: string
  age: number
  sex: Sex
  carePathway: string
  archived: boolean
  latestVisit: LatestVisit | null
}

export interface PatientDetail extends PatientSummary {
  createdAt: string
  createdBy: string | null
  visitCount: number
}

export interface Visit {
  id: number
  patientId: number
  visitDate: string
  pth: number
  pthMeasuredOn: string
  calcium: number
  albumin: number | null
  phosphate: number
  chemistryMeasuredOn: string
  correctedCalcium: number
  vitaminD25: number | null
  larScore: number
  larMeasuredOn: string
  echoResult: EchoResult
  echoMeasuredOn: string
  group: number
  pthSection: PthSection
  createdBy: string | null
  createdAt: string
  prescriptionId: number | null
  prescriptionStatus: PrescriptionStatus | null
}

export interface VisitRequest {
  visitDate: string
  pth: number
  pthMeasuredOn?: string | null
  calcium: number
  albumin?: number | null
  phosphate: number
  chemistryMeasuredOn?: string | null
  vitaminD25?: number | null
  larScore: number
  larMeasuredOn?: string | null
  echoResult: EchoResult
  echoMeasuredOn?: string | null
}

export interface ReusableResult {
  test: 'PTH' | 'CHEMISTRY' | 'LAR' | 'ECHO'
  label: string
  validDays: number
  measuredOn: string
  ageDays: number
  value: number | null
  calcium: number | null
  albumin: number | null
  phosphate: number | null
  vitaminD25: number | null
  echoResult: EchoResult | null
}

export interface ReusableResponse {
  visitDate: string
  previousVisitDate: string | null
  daysSincePreviousVisit: number | null
  firstVisit: boolean
  reusable: ReusableResult[]
  expired: string[]
}

export interface CurrentTreatment {
  cinacalcetMgPerDay: number
  takesCalcitriol: boolean
  takesVitaminDAnalog: boolean
  takesCpb: boolean
  elementalCalciumMgPerDay: number
  takesNcpb: boolean
  dialysateCalcium: number | null
  source: string
}

export interface RecommendationItem {
  target: TreatmentTarget
  targetLabel: string
  action: TreatmentAction
  actionLabel: string
  applicable: boolean
  note: string | null
}

export interface Advice {
  code: string
  text: string
  reason: string
}

export interface Recommendation {
  group: number
  pthSection: PthSection
  pthSectionLabel: string
  pthReason: string
  calciumBand: string
  calciumBandLabel: string
  phosphateBand: string
  phosphateBandLabel: string
  ruleId: string
  sourceSlide: number
  items: RecommendationItem[]
  advice: Advice[]
  notes: string[]
  currentTreatment: CurrentTreatment
}

export interface PrescriptionItemDto {
  id: number
  drugId: number
  drugCode: string
  drugName: string
  drugClass: DrugClass
  dose: number
  unit: string
  frequency: Frequency
  frequencyLabel: string
  dailyEquivalent: number
}

export interface PatientBrief {
  id: number
  mrn: string
  fullName: string
  age: number
  sex: string
}

export interface SimilarCase {
  patient: PatientBrief
  visit: Visit
  score: number
  maxScore: number
  matched: string[]
  unmatched: string[]
  sameGroup: boolean
  prescriptionStatus: PrescriptionStatus | null
  dialysateCalcium: number | null
  medications: PrescriptionItemDto[]
}

export interface Review {
  patient: PatientBrief
  visit: Visit
  previousVisit: Visit | null
  groupReason: string
  recommendation: Recommendation
  similarCase: SimilarCase | null
  candidatesCompared: number
  prescriptionId: number | null
  prescriptionStatus: PrescriptionStatus | null
  disclaimer: string
}

export interface RecommendationLine {
  target: TreatmentTarget
  targetLabel: string
  action: TreatmentAction
  applicable: boolean
  note: string | null
}

export interface Prescription {
  id: number
  visitId: number
  patientId: number
  patientMrn: string
  patientName: string
  visitDate: string
  status: PrescriptionStatus
  dialysateCalcium: number | null
  clinicianNote: string | null
  returnNote: string | null
  authorId: number
  authorName: string
  approverName: string | null
  createdAt: string
  updatedAt: string
  submittedAt: string | null
  approvedAt: string | null
  version: number
  items: PrescriptionItemDto[]
  recommendations: RecommendationLine[]
  elementalCalciumMgPerDay: number
}

export interface QueueEntry {
  id: number
  status: PrescriptionStatus
  visitId: number
  patientId: number
  patientMrn: string
  patientName: string
  visitDate: string
  authorName: string
  updatedAt: string
  submittedAt: string | null
  returnNote: string | null
}

export interface Drug {
  id: number
  code: string
  name: string
  drugClass: DrugClass
  defaultUnit: string
  elementalCalciumFraction: number | null
}

export interface DrugCatalog {
  drugs: Drug[]
  frequencies: { code: Frequency; label: string }[]
}

export interface Overview {
  patients: number
  visitsLast30Days: number
  awaitingApproval: number
  myOpenDrafts: number
  pendingAccounts: number
  recentPatients: { id: number; mrn: string; fullName: string; lastVisitDate: string; group: number }[]
}

export interface AssistantSource {
  index: number
  title: string
  page: string
  section: string
  excerpt: string
  url: string
}

export interface AssistantAnswer {
  question: string
  answer: string
  sources: AssistantSource[]
  grounded: boolean
}

export interface AssistantStatus {
  configured: boolean
  state: 'NOT_CONFIGURED' | 'NOT_STARTED' | 'INGESTING' | 'READY' | 'FAILED'
  chunks: number
}
