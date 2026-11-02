import { TestBed } from '@angular/core/testing';
import {
  HttpErrorResponse,
  HttpHandlerFn,
  HttpRequest,
  HttpResponse
} from '@angular/common/http';
import { Subject, of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { authInterceptor, IS_RETRIED_REQUEST } from './jwt.interceptor';
import { AuthService } from '../auth/auth.service';

describe('authInterceptor', () => {
  let mockAuthService: {
    getToken: ReturnType<typeof vi.fn>;
    refreshToken: ReturnType<typeof vi.fn>;
    forceLogout: ReturnType<typeof vi.fn>;
    clearAuthData: ReturnType<typeof vi.fn>;
    isSilentRestoreInProgress: ReturnType<typeof vi.fn>;
    redirectToChangePassword: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    mockAuthService = {
      getToken: vi.fn(),
      refreshToken: vi.fn(),
      forceLogout: vi.fn(),
      clearAuthData: vi.fn(),
      isSilentRestoreInProgress: vi.fn().mockReturnValue(false),
      redirectToChangePassword: vi.fn()
    };

    TestBed.configureTestingModule({
      providers: [{ provide: AuthService, useValue: mockAuthService }]
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('should attach Authorization header on protected requests when a token exists in memory', () => {
    mockAuthService.getToken.mockReturnValue('my-access-token');

    const req = new HttpRequest<unknown>('GET', '/api/courses');
    let capturedReq: HttpRequest<unknown> | null = null;
    const next: HttpHandlerFn = (r) => {
      capturedReq = r;
      return of(new HttpResponse({ status: 200 }));
    };

    TestBed.runInInjectionContext(() => {
      authInterceptor(req, next).subscribe();
    });

    expect(capturedReq).not.toBeNull();
    expect(capturedReq!.headers.get('Authorization')).toBe('Bearer my-access-token');
    expect(capturedReq!.withCredentials).toBe(false);
  });

  it('should enable withCredentials on /api/auth/* and NOT attach Authorization on login or refresh', () => {
    mockAuthService.getToken.mockReturnValue('my-access-token');

    const loginReq = new HttpRequest<unknown>('POST', '/api/auth/login', {});
    const refreshReq = new HttpRequest<unknown>('POST', '/api/auth/refresh', null);

    let capturedLoginReq: HttpRequest<unknown> | null = null;
    let capturedRefreshReq: HttpRequest<unknown> | null = null;

    TestBed.runInInjectionContext(() => {
      authInterceptor(loginReq, (r) => {
        capturedLoginReq = r;
        return of(new HttpResponse({ status: 200 }));
      }).subscribe();

      authInterceptor(refreshReq, (r) => {
        capturedRefreshReq = r;
        return of(new HttpResponse({ status: 200 }));
      }).subscribe();
    });

    expect(capturedLoginReq!.headers.has('Authorization')).toBe(false);
    expect(capturedLoginReq!.withCredentials).toBe(true);
    expect(capturedRefreshReq!.headers.has('Authorization')).toBe(false);
    expect(capturedRefreshReq!.withCredentials).toBe(true);
  });

  it('should refresh token via HttpOnly cookie and replay original request on 401 error', () => {
    mockAuthService.getToken.mockReturnValue('expired-access-token');
    mockAuthService.refreshToken.mockReturnValue(
      of({
        success: true,
        data: {
          accessToken: 'refreshed-new-access-token'
        }
      })
    );

    const req = new HttpRequest<unknown>('GET', '/api/students');
    let callCount = 0;
    const handledRequests: HttpRequest<unknown>[] = [];

    const next: HttpHandlerFn = (r) => {
      callCount++;
      handledRequests.push(r);
      if (callCount === 1) {
        return throwError(
          () => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' })
        );
      }
      return of(new HttpResponse({ status: 200 }));
    };

    let completed = false;
    TestBed.runInInjectionContext(() => {
      authInterceptor(req, next).subscribe({
        next: () => {
          completed = true;
        }
      });
    });

    expect(mockAuthService.refreshToken).toHaveBeenCalledTimes(1);
    expect(callCount).toBe(2);
    expect(handledRequests[1].headers.get('Authorization')).toBe(
      'Bearer refreshed-new-access-token'
    );
    expect(handledRequests[1].context.get(IS_RETRIED_REQUEST)).toBe(true);
    expect(completed).toBe(true);
  });

  it('should force logout if /api/auth/refresh itself returns 401, 403 or 409 outside silent startup restore', () => {
    const refreshReq = new HttpRequest<unknown>('POST', '/api/auth/refresh', null);
    const next: HttpHandlerFn = () =>
      throwError(() => new HttpErrorResponse({ status: 409, statusText: 'Conflict' }));

    let errorThrown = false;
    TestBed.runInInjectionContext(() => {
      authInterceptor(refreshReq, next).subscribe({
        error: () => {
          errorThrown = true;
        }
      });
    });

    expect(mockAuthService.forceLogout).toHaveBeenCalled();
    expect(mockAuthService.refreshToken).not.toHaveBeenCalled();
    expect(errorThrown).toBe(true);
  });

  it('should clearAuthData without calling forceLogout if /api/auth/refresh returns 401 during silent startup restore', () => {
    mockAuthService.isSilentRestoreInProgress.mockReturnValue(true);

    const refreshReq = new HttpRequest<unknown>('POST', '/api/auth/refresh', null);
    const next: HttpHandlerFn = () =>
      throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' }));

    let errorThrown = false;
    TestBed.runInInjectionContext(() => {
      authInterceptor(refreshReq, next).subscribe({
        error: () => {
          errorThrown = true;
        }
      });
    });

    expect(mockAuthService.forceLogout).not.toHaveBeenCalled();
    expect(mockAuthService.clearAuthData).toHaveBeenCalled();
    expect(errorThrown).toBe(true);
  });

  it('should release all concurrent in-flight requests with error if refresh fails', () => {
    mockAuthService.getToken.mockReturnValue('expired-access-token');

    const refreshSubject = new Subject<any>();
    mockAuthService.refreshToken.mockReturnValue(refreshSubject.asObservable());

    const req1 = new HttpRequest<unknown>('GET', '/api/students');
    const req2 = new HttpRequest<unknown>('GET', '/api/teachers');
    const req3 = new HttpRequest<unknown>('GET', '/api/courses');
    const next: HttpHandlerFn = () =>
      throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' }));

    let errorsCount = 0;

    TestBed.runInInjectionContext(() => {
      authInterceptor(req1, next).subscribe({ error: () => errorsCount++ });
      authInterceptor(req2, next).subscribe({ error: () => errorsCount++ });
      authInterceptor(req3, next).subscribe({ error: () => errorsCount++ });
    });

    refreshSubject.error(new HttpErrorResponse({ status: 409, statusText: 'Conflict' }));

    expect(errorsCount).toBe(3);
    expect(mockAuthService.forceLogout).toHaveBeenCalled();
  });

  it('should redirect user to /auth/change-password on AUTH_FORCE_PASSWORD_CHANGE error', () => {
    mockAuthService.getToken.mockReturnValue('my-token');

    const req = new HttpRequest<unknown>('GET', '/api/v1/users');
    const errorResponse = new HttpErrorResponse({
      status: 403,
      error: {
        errorCode: 'AUTH_FORCE_PASSWORD_CHANGE',
        message: 'Password change is required before accessing any resource',
        success: false
      }
    });

    const next: HttpHandlerFn = () => throwError(() => errorResponse);

    let errorThrown = false;
    TestBed.runInInjectionContext(() => {
      authInterceptor(req, next).subscribe({
        error: (err) => {
          errorThrown = true;
          expect(err).toBe(errorResponse);
        }
      });
    });

    expect(mockAuthService.redirectToChangePassword).toHaveBeenCalled();
    expect(errorThrown).toBe(true);
  });
});
