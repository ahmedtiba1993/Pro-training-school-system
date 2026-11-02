import {
  HttpContextToken,
  HttpErrorResponse,
  HttpInterceptorFn,
  HttpRequest,
  HttpHandlerFn
} from '@angular/common/http';
import { inject } from '@angular/core';
import { throwError } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import { AuthService } from '../auth/auth.service';

/** Context token to flag retried requests and avoid infinite refresh loops */
export const IS_RETRIED_REQUEST = new HttpContextToken<boolean>(() => false);

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);

  const isPublicAuthEndpoint =
    req.url.includes('/api/auth/login') || req.url.includes('/api/auth/refresh');
  const isAuthEndpoint = isPublicAuthEndpoint || req.url.includes('/api/auth/logout');

  const token = authService.getToken();
  const shouldAttachBearer = !isPublicAuthEndpoint && !!token;

  let authReq = req;
  if (isAuthEndpoint || shouldAttachBearer) {
    authReq = req.clone({
      ...(isAuthEndpoint ? { withCredentials: true } : {}),
      ...(shouldAttachBearer
        ? {
            setHeaders: {
              Authorization: `Bearer ${token}`
            }
          }
        : {})
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      // If backend reports password change required, redirect user to change-password page
      const errorCode = error.error?.errorCode;
      const isForcePasswordChange =
        errorCode === 'AUTH_FORCE_PASSWORD_CHANGE' ||
        (typeof error.error === 'string' && error.error.includes('AUTH_FORCE_PASSWORD_CHANGE'));

      if (isForcePasswordChange) {
        authService.redirectToChangePassword();
        return throwError(() => error);
      }

      // If /api/auth/refresh itself failed with 401, 403 or 409 (revoked/expired/invalid cookie)
      if (
        req.url.includes('/api/auth/refresh') &&
        (error.status === 401 || error.status === 403 || error.status === 409)
      ) {
        // Avoid forcing a router navigation & cross-tab logout broadcast during silent startup check
        if (authService.isSilentRestoreInProgress?.()) {
          authService.clearAuthData?.();
        } else {
          authService.forceLogout();
        }
        return throwError(() => error);
      }

      // If error is not 401, propagate directly
      if (error.status !== 401) {
        return throwError(() => error);
      }

      // If error occurs on auth endpoints, do NOT attempt to refresh
      if (isAuthEndpoint) {
        return throwError(() => error);
      }

      // If request has already been retried once and failed again, terminate session
      if (req.context.get(IS_RETRIED_REQUEST)) {
        authService.forceLogout();
        return throwError(() => error);
      }

      return handle401Error(req, next, authService);
    })
  );
};

function handle401Error(
  req: HttpRequest<unknown>,
  next: HttpHandlerFn,
  authService: AuthService
) {
  return authService.refreshToken().pipe(
    switchMap((response) => {
      const newAccessToken = response.data?.accessToken;
      if (!newAccessToken) {
        const emptyError = new Error('EMPTY_REFRESH_TOKEN_RESPONSE');
        authService.forceLogout();
        return throwError(() => emptyError);
      }

      return next(
        req.clone({
          setHeaders: {
            Authorization: `Bearer ${newAccessToken}`
          },
          context: req.context.set(IS_RETRIED_REQUEST, true)
        })
      );
    }),
    catchError((refreshError) => {
      authService.forceLogout();
      return throwError(() => refreshError);
    })
  );
}
