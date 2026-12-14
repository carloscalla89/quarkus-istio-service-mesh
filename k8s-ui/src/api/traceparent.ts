/** Genera un header W3C `traceparent` válido por cada request del navegador. */
export interface Traceparent {
  header: string
  traceId: string
}

function hex(bytes: number): string {
  let out = ''
  for (let i = 0; i < bytes; i++) {
    out += Math.floor(Math.random() * 16).toString(16)
  }
  return out
}

export function newTraceparent(): Traceparent {
  const traceId = hex(32)
  const spanId = hex(16)
  return { header: `00-${traceId}-${spanId}-01`, traceId }
}
