import { HttpContext, HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { throwError } from 'rxjs';

/**
 * The key belongs to one form submission, not one HTTP request. The caller creates it once per
 * submit and passes the same context to every retry, so a retried request is deduplicated.
 */
export const IDEMPOTENCY_KEY = new HttpContextToken<string | null>(() => null);

export function idempotencyContext(key: string = crypto.randomUUID()): HttpContext {
  return new HttpContext().set(IDEMPOTENCY_KEY, key);
}

/** Account opening, deposits, withdrawals, and transfers all require a key. */
const IDEMPOTENT_URL = /\/api\/v1\/(accounts$|accounts\/\d+\/(deposits|withdrawals)$|transfers$)/;

/** Forwards the Idempotency-Key on the operations above. It refuses to send one without a key. */
export const idempotencyInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.method !== 'POST' || !IDEMPOTENT_URL.test(req.url)) {
    return next(req);
  }
  const key = req.context.get(IDEMPOTENCY_KEY);
  if (!key) {
    return throwError(() => new Error('Idempotent request sent without a key'));
  }
  return next(req.clone({ setHeaders: { 'Idempotency-Key': key } }));
};

/**
 * True when the outcome of a request is unknown (no response, or a 5xx after the server may
 * have acted). Keep the key and retry with it. A 4xx means the server rejected the request.
 */
export function isUnknownOutcome(err: unknown): boolean {
  return err instanceof HttpErrorResponse && (err.status === 0 || err.status >= 500);
}
