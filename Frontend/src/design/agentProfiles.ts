import type { AvatarState } from '../lib/types'
import type { AvatarTint } from './JarkAvatar'

export interface AgentProfile {
  id: string
  name: string
  role: string
  description: string
  state: AvatarState
  tint: AvatarTint
}

export const agentTeam: AgentProfile[] = [
  {
    id: 'investigator',
    name: 'Investigator',
    role: 'Gathers repository context',
    description: 'Understands the problem and inspects code, graphs and indexes.',
    state: 'searching',
    tint: { body: '#0a1420', eyes: '#4fc3f7' },
  },
  {
    id: 'diagnosis',
    name: 'Diagnosis',
    role: 'Independent LLM analysts',
    description: 'Each configured model proposes root-cause hypotheses with provenance.',
    state: 'thinking',
    tint: { body: '#14101f', eyes: '#b388ff' },
  },
  {
    id: 'critic',
    name: 'Critic',
    role: 'Cross-model reviewer',
    description: 'Challenges hypotheses and requests missing evidence.',
    state: 'curious',
    tint: { body: '#1f1208', eyes: '#ffb74d' },
  },
  {
    id: 'evidence',
    name: 'Evidence',
    role: 'Repository verifier',
    description: 'Checks claims against real files, symbols and dependencies.',
    state: 'working',
    tint: { body: '#0d1f14', eyes: '#81c784' },
  },
  {
    id: 'finding',
    name: 'Finding',
    role: 'Validated conclusions',
    description: 'Turns verified hypotheses into evidence-backed findings.',
    state: 'proud',
    tint: { body: '#101418', eyes: '#eceff1' },
  },
  {
    id: 'remediation',
    name: 'Remediation',
    role: 'Approved fixer',
    description: 'Prepares bounded fixes only after developer approval.',
    state: 'excited',
    tint: { body: '#1a0f1f', eyes: '#f48fb1' },
  },
]
