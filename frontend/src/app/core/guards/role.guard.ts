import { inject } from '@angular/core';
import { ActivatedRouteSnapshot, CanActivateFn, Router } from '@angular/router';
import { Role } from '../models/auth.model';
import { TokenStore } from '../services/token-store.service';

/** Client-side UX guard only. The server enforces the same rules with @PreAuthorize and the URL matchers. */
export const roleGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const tokens = inject(TokenStore);
  const router = inject(Router);
  const allowed = (route.data['roles'] as Role[] | undefined) ?? [];
  const role = tokens.role();

  if (role && allowed.includes(role)) {
    return true;
  }
  if (role === 'ADMIN') {
    return router.createUrlTree(['/admin/accounts']);
  }
  if (role === 'CUSTOMER') {
    return router.createUrlTree(['/dashboard']);
  }
  return router.createUrlTree(['/login']);
};
