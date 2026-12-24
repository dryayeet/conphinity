import { HttpErrorResponse } from '@angular/common/http';
import { IDEMPOTENCY_KEY, idempotencyContext, isUnknownOutcome } from './idempotency.interceptor';

describe('idempotency', () => {
  it('carries the caller-supplied key in the request context', () => {
    const context = idempotencyContext('8f1d2c3b-0000-4000-8000-000000000001');
    expect(context.get(IDEMPOTENCY_KEY)).toBe('8f1d2c3b-0000-4000-8000-000000000001');
  });

  it('treats a network failure and a 5xx as an unknown outcome', () => {
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 0 }))).toBeTrue();
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 503 }))).toBeTrue();
  });

  it('treats a 401 and a 429 as an unknown outcome, because an earlier attempt may have succeeded', () => {
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 401 }))).toBeTrue();
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 429 }))).toBeTrue();
  });

  it('treats a 4xx as a definitive rejection', () => {
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 409 }))).toBeFalse();
    expect(isUnknownOutcome(new HttpErrorResponse({ status: 422 }))).toBeFalse();
  });
});
