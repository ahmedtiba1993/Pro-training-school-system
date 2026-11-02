import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { AuthService } from './auth.service';
import { AuthControllerService } from '../api/api/auth-controller.service';
import { UserControllerService } from '../api/api/user-controller.service';
import { ApiResponseAuthData, ApiResponseTokenRefreshResponse } from '../api/model/models';

function buildJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const base64UrlPayload = btoa(JSON.stringify(payload))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
  return `${header}.${base64UrlPayload}.signature`;
}

describe('AuthService (In-Memory Access Token + HttpOnly Cookie Refresh)', () => {
  let service: AuthService;
  let mockAuthApi: {
    login: ReturnType<typeof vi.fn>;
    refreshToken: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
  };
  let mockUserApi: {
    changePasswordFirstLogin: ReturnType<typeof vi.fn>;
  };
  let mockRouter: { navigate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    localStorage.clear();

    mockAuthApi = {
      login: vi.fn(),
      refreshToken: vi.fn(),
      logout: vi
        .fn()
        .mockReturnValue(of({ success: true, message: 'AUTH_LOGOUT_SUCCESS', data: null }))
    };

    mockUserApi = {
      changePasswordFirstLogin: vi
        .fn()
        .mockReturnValue(
          of({ success: true, message: 'PASSWORD_CHANGED_SUCCESSFULLY', data: null })
        )
    };

    mockRouter = {
      navigate: vi.fn()
    };

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        { provide: AuthControllerService, useValue: mockAuthApi },
        { provide: UserControllerService, useValue: mockUserApi },
        { provide: Router, useValue: mockRouter }
      ]
    });

    service = TestBed.inject(AuthService);
  });

  afterEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('should store accessToken and currentUser exclusively in memory signals and write nothing to localStorage upon login', () => {
    const validJwt = buildJwt({
      jti: 'f8c3de3d-1fea-4d7c-a8b0-29f63c4c3454',
      sub: 'admin',
      role: 'ROLE_ADMIN',
      exp: Math.floor(Date.now() / 1000) + 900
    });

    const fakeAuthResponse: ApiResponseAuthData = {
      success: true,
      message: 'AUTH_LOGIN_SUCCESS',
      data: {
        token: validJwt,
        type: 'Bearer',
        expiresIn: 900,
        user: {
          id: 1,
          username: 'admin',
          role: 'ROLE_ADMIN',
          forcePasswordChange: false
        }
      }
    };

    mockAuthApi.login.mockReturnValue(of(fakeAuthResponse));

    service.login({ username: 'admin', password: 'password' }).subscribe();

    expect(service.getToken()).toBe(validJwt);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.sessionInitialized()).toBe(true);
    expect(service.getUserRole()).toBe('ROLE_ADMIN');
    expect(service.currentUser()?.username).toBe('admin');

    expect(localStorage.getItem('token')).toBeNull();
    expect(localStorage.getItem('refreshToken')).toBeNull();
    expect(localStorage.getItem('role')).toBeNull();
    expect(localStorage.getItem('user')).toBeNull();
  });

  it('should share a single in-flight /api/auth/refresh HTTP request among concurrent callers (shareReplay)', () => {
    const refreshSubject = new Subject<ApiResponseTokenRefreshResponse>();
    mockAuthApi.refreshToken.mockReturnValue(refreshSubject.asObservable());

    const rotatedJwt = buildJwt({
      sub: 'teacher1',
      role: 'ROLE_TEACHER',
      exp: Math.floor(Date.now() / 1000) + 900
    });

    const results: string[] = [];
    service.refreshSession().subscribe((token) => results.push(token));
    service.refreshSession().subscribe((token) => results.push(token));
    service.refreshSession().subscribe((token) => results.push(token));

    expect(mockAuthApi.refreshToken).toHaveBeenCalledTimes(1);

    refreshSubject.next({
      success: true,
      message: 'AUTH_TOKEN_REFRESH_SUCCESS',
      data: {
        accessToken: rotatedJwt,
        tokenType: 'Bearer',
        expiresIn: 900,
        user: {
          id: 2,
          username: 'teacher1',
          role: 'ROLE_TEACHER',
          forcePasswordChange: false
        }
      }
    });
    refreshSubject.complete();

    expect(results).toEqual([rotatedJwt, rotatedJwt, rotatedJwt]);
    expect(service.getToken()).toBe(rotatedJwt);
    expect(service.getUserRole()).toBe('ROLE_TEACHER');
    expect(service.currentUser()?.username).toBe('teacher1');
  });

  it('should propagate errors to all concurrent subscribers if refreshToken fails (no memory leak)', () => {
    const refreshSubject = new Subject<ApiResponseTokenRefreshResponse>();
    mockAuthApi.refreshToken.mockReturnValue(refreshSubject.asObservable());

    let errorsCount = 0;
    service.refreshToken().subscribe({ error: () => errorsCount++ });
    service.refreshToken().subscribe({ error: () => errorsCount++ });

    refreshSubject.error(new Error('AUTH_REFRESH_TOKEN_REVOKED'));

    expect(mockAuthApi.refreshToken).toHaveBeenCalledTimes(1);
    expect(errorsCount).toBe(2);
  });

  it('should return true on restoreSession after a successful silent startup refresh and mark sessionInitialized as true', () => {
    const rotatedJwt = buildJwt({
      sub: 'student1',
      role: 'ROLE_STUDENT',
      exp: Math.floor(Date.now() / 1000) + 900
    });

    mockAuthApi.refreshToken.mockReturnValue(
      of({
        success: true,
        data: {
          accessToken: rotatedJwt,
          tokenType: 'Bearer',
          expiresIn: 900,
          user: {
            id: 10,
            username: 'student1',
            role: 'ROLE_STUDENT',
            forcePasswordChange: false
          }
        }
      })
    );

    let restored: boolean | undefined;
    service.restoreSession().subscribe((res) => (restored = res));

    expect(restored).toBe(true);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.sessionInitialized()).toBe(true);
    expect(service.isSilentRestoreInProgress()).toBe(false);
    expect(service.getUserRole()).toBe('ROLE_STUDENT');
  });

  it('should return false on restoreSession without throwing if no valid session cookie exists and mark sessionInitialized as true', () => {
    mockAuthApi.refreshToken.mockReturnValue(
      throwError(() => new Error('AUTH_REFRESH_TOKEN_MISSING'))
    );

    let restored: boolean | undefined;
    service.restoreSession().subscribe((res) => (restored = res));

    expect(restored).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
    expect(service.sessionInitialized()).toBe(true);
    expect(service.isSilentRestoreInProgress()).toBe(false);
    expect(service.getToken()).toBeNull();
  });

  it('should call the logout API without body, clear in-memory state, and redirect to /auth/login', () => {
    service.setToken(
      buildJwt({
        sub: 'admin',
        role: 'ROLE_ADMIN',
        exp: Math.floor(Date.now() / 1000) + 900
      })
    );

    service.logout();

    expect(mockAuthApi.logout).toHaveBeenCalledWith();
    expect(service.getToken()).toBeNull();
    expect(service.currentUser()).toBeNull();
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/auth/login']);
  });

  it('should decode a Base64URL JWT and always prioritize the signed role claim', () => {
    const validJwt = buildJwt({
      jti: 'f8c3de3d-1fea-4d7c-a8b0-29f63c4c3454',
      sub: 'student.user',
      role: 'ROLE_STUDENT',
      exp: Math.floor(Date.now() / 1000) + 900
    });

    service.setToken(validJwt);
    localStorage.setItem('role', 'ROLE_ADMIN');

    expect(service.isAccessTokenExpired()).toBe(false);
    expect(service.getUserRole()).toBe('ROLE_STUDENT');
    expect(service.getUsernameFromToken()).toBe('student.user');
  });
});
