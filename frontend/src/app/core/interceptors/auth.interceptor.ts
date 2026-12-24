import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { TokenStore } from '../services/token-store.service';

/**
 * Attaches the Bearer token to /api/v1/** calls. On a 401 while a session exists,
 * even one whose token has just expired and was not sent, it clears the session and sends the user to /login. The login call is
 * excluded, because a wrong password there must not wipe an existing session.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const tokens = inject(TokenStore);
  const router = inject(Router);
  const token = tokens.token();
  const hadSession = tokens.role() !== null;

  const outgoing =
    token && req.url.startsWith('/api/v1/')
      ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : req;

  return next(outgoing).pipe(
    catchError((err: unknown) => {
      const isLoginCall = req.url.includes('/api/v1/auth/login');
      if (err instanceof HttpErrorResponse && err.status === 401 && hadSession && !isLoginCall) {
        tokens.clear();
        router.navigateByUrl('/login');
      }
      return throwError(() => err);
    }),
  );
};
