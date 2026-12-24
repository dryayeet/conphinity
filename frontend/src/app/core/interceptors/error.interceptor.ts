import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ApiError } from '../models/api.model';
import { ToastService } from '../services/toast.service';

/** Shows the server's safe message as a toast and rethrows so callers can still react. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toast = inject(ToastService);

  return next(req).pipe(
    catchError((err: unknown) => {
      toast.error(messageFor(req.url, err));
      return throwError(() => err);
    }),
  );
};

function messageFor(url: string, err: unknown): string {
  if (!(err instanceof HttpErrorResponse)) {
    return 'Something went wrong. Please try again.';
  }
  if (err.status === 0) {
    return 'Cannot reach the server. Check your connection.';
  }
  if (err.status === 401) {
    return url.includes('/api/v1/auth/login')
      ? 'Invalid credentials. Repeated failures pause sign-in for 15 minutes.'
      : 'Your session has ended. Please sign in again.';
  }
  const body = err.error as Partial<ApiError> | null;
  if (body?.fieldErrors && Object.keys(body.fieldErrors).length > 0) {
    return Object.values(body.fieldErrors).join(' ');
  }
  return body?.message ?? 'Request failed. Please try again.';
}
