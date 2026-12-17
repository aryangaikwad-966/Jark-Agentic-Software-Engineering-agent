import avatarDefinition from './jark.avatar.json'
import type { AvatarState } from '../lib/types'

export type AvatarExpression = {
  head: { x: number; y: number; z: number }
  eyes: { left: AvatarEye; right: AvatarEye; spacing: number }
  perspective: number
  motion: { eyes: string; body: string }
  colors?: { body?: string; eyes?: string }
}
export type AvatarEye = { width: number; height: number; x: number; y: number; angle: number }
export type AvatarAnimation = {
  playbackMode: 'loop' | 'once'
  steps: Array<{ expression: string; holdMs: number; transitionMs: number; transition: string }>
  blink?: { enabled: boolean; initialDelayMs: number; minIntervalMs: number; maxIntervalMs: number; durationMs: number }
  metadata: { label: string; description: string; group: string }
}
type AvatarData = { body: { primary: { type: 'capsule'; width: number; height: number; depth: number; roundness: number }; nodes: unknown[] }; colors: { body: string; eyes: string }; expressions: Record<string, AvatarExpression>; animations: Record<string, AvatarAnimation> }

export const avatarData = avatarDefinition as AvatarData
export function animationForState(state: AvatarState) { return avatarData.animations[state] ?? avatarData.animations.idle }
