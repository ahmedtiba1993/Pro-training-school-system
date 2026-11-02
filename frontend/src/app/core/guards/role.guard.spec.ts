import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter
} from '@angular/router';
import { Observable, of } from 'rxjs';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { roleGuard } from './role.guard';
import { AuthService } from '../auth/auth.service';

describe('roleGuard', () => {
  let mockAuthService: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    sessionInitialized: ReturnType<typeof vi.fn>;
    restoreSession: ReturnType<typeof vi.fn>;
    isForcePasswordChange: ReturnType<typeof vi.fn>;
    getUserRole: ReturnType<typeof vi.fn>;
    clearAuthData: ReturnType<typeof vi.fn>;
  };
  let router: Router;

  const dummyState = {} as RouterStateSnapshot;

  function buildRoute(roles?: string[]): ActivatedRouteSnapshot {
    return {
      data: roles ? { roles } : {},
      parent: null
    } as unknown as ActivatedRouteSnapshot;
  }

  beforeEach(() => {
    mockAuthService = {
      isAuthenticated: vi.fn(),
      sessionInitialized: vi.fn().mockReturnValue(false),
      restoreSession: vi.fn(),
      isForcePasswordChange: vi.fn().mockReturnValue(false),
      getUserRole: vi.fn(),
      clearAuthData: vi.fn()
    };

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: mockAuthService }]
    });

    router = TestBed.inject(Router);
  });

  it('should grant access immediately if in-memory session is valid and role matches', () => {
    mockAuthService.isAuthenticated.mockReturnValue(true);
    mockAuthService.getUserRole.mockReturnValue('ROLE_ADMIN');

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(buildRoute(['ROLE_ADMIN']), dummyState)
    );

    expect(result).toBe(true);
    expect(mockAuthService.restoreSession).not.toHaveBeenCalled();
  });

  it('should attempt restoreSession if in-memory token is absent/expired and sessionInitialized is false', () => {
    mockAuthService.isAuthenticated.mockReturnValue(false);
    mockAuthService.sessionInitialized.mockReturnValue(false);
    mockAuthService.restoreSession.mockReturnValue(of(true));
    mockAuthService.getUserRole.mockReturnValue('ROLE_TEACHER');

    let guardResult: boolean | UrlTree | undefined;
    TestBed.runInInjectionContext(() => {
      const res$ = roleGuard(buildRoute(['ROLE_TEACHER']), dummyState) as Observable<
        boolean | UrlTree
      >;
      res$.subscribe((val) => (guardResult = val));
    });

    expect(mockAuthService.restoreSession).toHaveBeenCalledTimes(1);
    expect(guardResult).toBe(true);
  });

  it('should redirect immediately to /auth/login without calling restoreSession again when sessionInitialized is already true', () => {
    mockAuthService.isAuthenticated.mockReturnValue(false);
    mockAuthService.sessionInitialized.mockReturnValue(true);

    const guardResult = TestBed.runInInjectionContext(() =>
      roleGuard(buildRoute(['ROLE_ADMIN']), dummyState)
    );

    expect(mockAuthService.restoreSession).not.toHaveBeenCalled();
    expect(mockAuthService.clearAuthData).toHaveBeenCalledTimes(1);
    expect(router.serializeUrl(guardResult as UrlTree)).toBe('/auth/login');
  });

  it('should redirect to /auth/login if restoreSession fails', () => {
    mockAuthService.isAuthenticated.mockReturnValue(false);
    mockAuthService.sessionInitialized.mockReturnValue(false);
    mockAuthService.restoreSession.mockReturnValue(of(false));

    let guardResult: boolean | UrlTree | undefined;
    TestBed.runInInjectionContext(() => {
      const res$ = roleGuard(buildRoute(['ROLE_ADMIN']), dummyState) as Observable<
        boolean | UrlTree
      >;
      res$.subscribe((val) => (guardResult = val));
    });

    expect(router.serializeUrl(guardResult as UrlTree)).toBe('/auth/login');
  });

  it('should redirect to /auth/change-password if forcePasswordChange is active', () => {
    mockAuthService.isAuthenticated.mockReturnValue(true);
    mockAuthService.isForcePasswordChange.mockReturnValue(true);

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(buildRoute(['ROLE_STUDENT']), dummyState)
    );

    expect(router.serializeUrl(result as UrlTree)).toBe('/auth/change-password');
  });

  it('should redirect to /error?code=403 if role does not match expected roles', () => {
    mockAuthService.isAuthenticated.mockReturnValue(true);
    mockAuthService.getUserRole.mockReturnValue('ROLE_STUDENT');

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(buildRoute(['ROLE_ADMIN']), dummyState)
    );

    expect(router.serializeUrl(result as UrlTree)).toBe('/error?code=403');
  });
});
