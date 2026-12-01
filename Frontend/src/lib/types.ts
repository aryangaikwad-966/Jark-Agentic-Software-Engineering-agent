export type Page =
  | 'landing'
  | 'connect'
  | 'analysis'
  | 'overview'
  | 'investigate'
  | 'findings'
  | 'plans'
  | 'execution'
  | 'verification'
  | 'reports'
  | 'history'
  | 'settings'

export type AvatarState =
  | 'sleeping'
  | 'waking'
  | 'idle'
  | 'listening'
  | 'thinking'
  | 'searching'
  | 'working'
  | 'curious'
  | 'happy'
  | 'excited'
  | 'bored'
  | 'suspicious'
  | 'angry'
  | 'drowsy'
  | 'confused'
  | 'surprised'
  | 'proud'
  | 'shy'
  | 'sad'
  | 'laughing'
  | 'scared'
  | 'playful'
  | 'celebrate'

export type FindingSeverity = 'HIGH' | 'MEDIUM' | 'LOW'

export interface Finding {
  id: string
  severity: FindingSeverity
  title: string
  location: string
  module: string
  evidence: string[]
  status: 'Evidence-backed' | 'Generated' | 'Investigated'
}

export interface RepositoryStatus {
  id: number
  name: string
  status: 'PENDING' | 'CLONING' | 'VALIDATING' | 'READY' | 'FAILED'
  isJavaSpring: boolean
  detectedTechnologies: string[]
  errorMessage?: string
  lastUpdatedAt: string
}

export interface ApiEnvelope<T> {
  success: boolean
  message?: string
  data?: T
  errors?: Array<{ field?: string; message: string }>
}

export interface AgentTrace {
  id: number
  stepType: string
  description: string
  observation?: string
  timestamp: string
}

export interface ApiFinding {
  id: number
  issueType: string
  severity: FindingSeverity | 'CRITICAL'
  title: string
  description: string
  filePath: string
  lineRange?: string
  validationStatus: string
  suggestedRemediation?: string
}

export interface EngineeringPlan {
  id: number
  findingId: number
  investigationId: number
  title: string
  description: string
  rootCause?: string
  affectedFiles?: string
  proposedChanges?: string
  risk?: string
  verificationStrategy?: string
  rollbackStrategy?: string
  scopeBoundaries?: string
  status: string
}

export interface Remediation {
  id: number
  planId: number
  strategy: string
  status: string
  diff?: string
  modifiedFiles?: string
  withinScope: boolean
  errorMessage?: string
  rollbackInfo?: string
  approvalId?: number
  approvalDecision?: string
  approvedAt?: string
  startedAt?: string
  completedAt?: string
}

export interface VerificationResult {
  id: number
  status: string
  intendedFilesModified: boolean
  unauthorizedFilesDetected: boolean
  diffMatchesPlan: boolean
  buildStatus?: string
  testStatus?: string
  staticAnalysisStatus?: string
  unexpectedModifications: boolean
  repairAttemptCount: number
  verificationLog?: string
}

export interface ExecutionEventPayload {
  remediation?: Remediation
  verification?: VerificationResult
  status?: string
  message?: string
}

export interface InvestigationSummary {
  id: number
  repositoryId: number
  title: string
  status: string
  startedAt: string
  completedAt?: string
}

export interface EngineeringReport {
  reportId: string
  investigationId: number
  repositoryName: string
  generatedAt: string
  overallStatus: string
  executiveSummary: string
  markdownReport: string
}
