import { inject } from '@angular/core';
import {
  ActivatedRouteSnapshot,
  CanActivateChildFn,
  CanActivateFn,
  Router,
  UrlTree
} from '@angular/router';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { AuthService } from '../auth/auth.service';

function resolveExpectedRoles(route: ActivatedRouteSnapshot): string[] | undefined {
  let current: ActivatedRouteSnapshot | null = route;
  while (current) {
    const roles = current.data?.['roles'] as string[] | undefined;
    if (roles && roles.length > 0) {
      return roles;
    }
    current = current.parent;
  }
  return undefined;
}

function evaluateRoleAccess(
  route: ActivatedRouteSnapshot,
  authService: AuthService,
  router: Router
): boolean | UrlTree {
  if (authService.isForcePasswordChange()) {
    return router.createUrlTree(['/auth/change-password']);
  }

  const userRole = authService.getUserRole();
  const expectedRoles = resolveExpectedRoles(route);

  if (userRole && expectedRoles && expectedRoles.includes(userRole)) {
    return true;
  }

  if (!userRole) {
    authService.clearAuthData();
    return router.createUrlTree(['/auth/login']);
  }

  return router.createUrlTree(['/error'], { queryParams: { code: '403' } });
}

export const roleGuard: CanActivateFn & CanActivateChildFn = (
  route
): Observable<boolean | UrlTree> | boolean | UrlTree => {
  const router = inject(Router);
  const authService = inject(AuthService);

  if (authService.isAuthenticated()) {
    return evaluateRoleAccess(route, authService, router);
  }

  // If startup initialization already completed and no session is active, avoid a duplicate /api/auth/refresh call
  if (authService.sessionInitialized?.()) {
    authService.clearAuthData();
    return router.createUrlTree(['/auth/login']);
  }

  return authService.restoreSession().pipe(
    map((restored) => {
      if (!restored) {
        return router.createUrlTree(['/auth/login']);
      }
      return evaluateRoleAccess(route, authService, router);
    })
  );
};
