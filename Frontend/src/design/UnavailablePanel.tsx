export function UnavailablePanel({ title, detail }: { title: string; detail: string }) {
  return <section className="unavailable"><p className="eyebrow">IN PROGRESS</p><h1>{title}</h1><p>{detail}</p><p className="muted">This screen is ready for its backend contract. No status is being simulated as live.</p></section>
}
