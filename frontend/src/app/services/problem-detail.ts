/** Reads the human-readable "detail" of an RFC 9457 error body, if the backend sent one. */
export function problemDetail(err: unknown): string | null {
  const body = (err as { error?: { detail?: unknown } } | null)?.error;
  return typeof body?.detail === 'string' ? body.detail : null;
}
