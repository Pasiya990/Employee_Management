export type ReviewPeriodStatus = 'DRAFT' | 'OPEN' | 'CLOSED';

export type PerformanceReviewStatus =
  | 'DRAFT'
  | 'SELF_SUBMITTED'
  | 'EVALUATED'
  | 'APPROVED';

export const PERFORMANCE_REVIEW_STATUSES: PerformanceReviewStatus[] = [
  'DRAFT',
  'SELF_SUBMITTED',
  'EVALUATED',
  'APPROVED',
];

export type EvaluationType = 'SELF' | 'MANAGER';
export type ObjectiveStatus = 'OPEN' | 'ACHIEVED' | 'CANCELLED';
export type PerformanceEvidenceType = 'TASK' | 'PROJECT' | 'DOCUMENT' | 'OTHER';

export const EVIDENCE_TYPES: PerformanceEvidenceType[] = [
  'TASK',
  'PROJECT',
  'DOCUMENT',
  'OTHER',
];

/** Matches PerformanceService.CriterionView */
export interface CriterionView {
  id: number;
  code: string;
  name: string;
  description: string | null;
  weightPercent: number;
  sortOrder: number;
}

/** Matches PerformanceService.PeriodView */
export interface PeriodView {
  id: number;
  name: string;
  startsOn: string;
  endsOn: string;
  status: ReviewPeriodStatus;
  criteria: CriterionView[];
}

export interface PeriodRequest {
  name: string;
  startsOn: string;
  endsOn: string;
}

export interface CriterionRequest {
  code: string;
  name: string;
  description?: string;
  weightPercent: number;
  sortOrder: number;
}

export interface CreateReviewRequest {
  periodId: number;
  employeeId: number;
  departmentId: number;
}

export interface CriterionScoreRequest {
  criterionId: number;
  score: number;
  comment?: string;
}

export interface EvaluationRequest {
  summary: string;
  strengths?: string;
  improvementAreas?: string;
  developmentRecommendations?: string;
  scores: CriterionScoreRequest[];
}

export interface ScoreView {
  criterionId: number;
  criterionCode: string;
  criterionName: string;
  score: number;
  weightPercent: number;
  weightedContribution: number;
  comment: string | null;
}

export interface EvaluationView {
  id: number;
  type: EvaluationType;
  evaluatorAccountId: number;
  overallScore: number;
  summary: string;
  strengths: string | null;
  improvementAreas: string | null;
  developmentRecommendations: string | null;
  submittedAt: string;
  scores: ScoreView[];
}

export interface ObjectiveView {
  id: number;
  name: string;
  description: string | null;
  measure: string;
  targetValue: number;
  currentValue: number;
  unit: string;
  progressPercent: number;
  status: ObjectiveStatus;
}

export interface ObjectiveRequest {
  name: string;
  description?: string;
  measure: string;
  targetValue: number;
  currentValue: number;
  unit: string;
}

export interface EvidenceView {
  id: number;
  type: PerformanceEvidenceType;
  taskId: number | null;
  projectId: number | null;
  documentId: number | null;
  contribution: string;
  complexityContext: string | null;
  responsibilityContext: string | null;
  outcomeContext: string | null;
  deliveryContext: string | null;
  recordedByAccountId: number;
  createdAt: string;
}

export interface EvidenceRequest {
  type: PerformanceEvidenceType;
  taskId?: number | null;
  projectId?: number | null;
  documentId?: number | null;
  contribution: string;
  complexityContext?: string;
  responsibilityContext?: string;
  outcomeContext?: string;
  deliveryContext?: string;
}

export interface ReviewHistoryView {
  id: number;
  fromStatus: PerformanceReviewStatus | null;
  toStatus: PerformanceReviewStatus;
  actorAccountId: number;
  details: string | null;
  occurredAt: string;
}

/** Matches PerformanceService.ReviewView */
export interface ReviewView {
  id: number;
  periodId: number;
  periodName: string;
  employeeId: number;
  employeeNumber: string;
  employeeName: string;
  departmentId: number;
  status: PerformanceReviewStatus;
  evaluations: EvaluationView[];
  objectives: ObjectiveView[];
  evidence: EvidenceView[];
  history: ReviewHistoryView[];
}
