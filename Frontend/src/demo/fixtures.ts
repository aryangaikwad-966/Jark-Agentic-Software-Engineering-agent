import type { Finding } from '../lib/types'

export const demoFindings: Finding[] = [
  {
    id: 'missing-authorization',
    severity: 'HIGH',
    title: 'Missing authorization',
    location: 'PaymentController.java:42',
    module: 'payments',
    evidence: ['PaymentController.java', 'PaymentService.java', 'SecurityConfig.java'],
    status: 'Evidence-backed',
  },
  {
    id: 'transaction-boundary',
    severity: 'MEDIUM',
    title: 'Transaction boundary is unclear',
    location: 'RefundService.java:88',
    module: 'refunds',
    evidence: ['RefundService.java', 'PaymentRepository.java'],
    status: 'Investigated',
  },
]
