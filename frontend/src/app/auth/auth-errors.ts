import { HttpErrorResponse } from '@angular/common/http';
import { problemDetail } from '../services/problem-detail';

/** First field message of a 400 "Validation failed" problem, e.g. "password: must be ...". */
function firstFieldError(err: HttpErrorResponse): string | null {
  const errors = (err.error as { errors?: Record<string, string> } | null)?.errors;
  if (!errors) return null;
  const [field, message] = Object.entries(errors)[0] ?? [];
  return field ? `${field}: ${message}` : null;
}

/** A readable message for a failed sign-in, sign-up or profile request. */
export function authErrorMessage(err: unknown, fallback: string): string {
  if (!(err instanceof HttpErrorResponse)) return fallback;
  if (err.status === 0) return 'The server cannot be reached. Try again in a moment.';
  return firstFieldError(err) ?? problemDetail(err) ?? fallback;
}
