/** Formatea un número de tokens de forma compacta (1234 -> 1.2k). */
export function formatTokens(value: number | undefined | null): string {
  const tokens = value ?? 0;
  if (tokens < 1000) return String(tokens);
  return (tokens / 1000).toFixed(1).replace(/\.0$/, '') + 'k';
}
