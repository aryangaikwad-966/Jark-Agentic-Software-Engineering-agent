import { JarkAvatar } from './JarkAvatar'
import { agentTeam } from './agentProfiles'

export function AgentTeam() {
  return <div className="agent-team" role="list" aria-label="Jark agent team">
    {agentTeam.map((agent) => <div className="agent-card" role="listitem" key={agent.id} title={agent.description}>
      <JarkAvatar state={agent.state} label={`${agent.name} agent`} tint={agent.tint} scale={0.42} />
      <strong>{agent.name}</strong>
      <span>{agent.role}</span>
    </div>)}
  </div>
}
