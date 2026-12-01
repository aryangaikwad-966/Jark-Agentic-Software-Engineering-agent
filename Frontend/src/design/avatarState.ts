import avatarDefinition from '../../../jark.avatar.json'
import type { AvatarState } from '../lib/types'

export type AvatarExpression = { head: { x: number; y: number; z: number }; eyes: { left: AvatarEye; right: AvatarEye; spacing: number } }
export type AvatarEye = { width: number; height: number; x: number; y: number; angle: number }
export type AvatarAnimation = { steps: Array<{ expression: string; holdMs: number; transitionMs: number }>; blink?: { enabled: boolean; initialDelayMs: number; minIntervalMs: number; maxIntervalMs: number; durationMs: number } }
type AvatarData = { body: { primary: { width: number; height: number } }; colors: { body: string; eyes: string }; expressions: Record<string, AvatarExpression>; animations: Record<string, AvatarAnimation> }

export const avatarData = avatarDefinition as AvatarData
export function animationForState(state: AvatarState) { return avatarData.animations[state] ?? avatarData.animations.idle }
