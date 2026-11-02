import { Injectable, OnDestroy, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, defer, from, of, throwError } from 'rxjs';
import { catchError, finalize, map, shareReplay, switchMap, tap, timeout } from 'rxjs/operators';

// --- IMPORTS FROM SWAGGER-GENERATED CODE ---
import { AuthControllerService } from '../api/api/auth-controller.service';
import { UserControllerService } from '../api/api/user-controller.service';
import {
  ApiResponseAuthData,
  ApiResponseTokenRefreshResponse,
  ApiResponseVoid,
  AuthRequest,
  UserInfo
} from '../api/model/models';

export interface JwtPayload {
  jti?: string;
  sub?: string;
  role?: string;
  exp?: number;
  iat?: number;
  iss?: string;
  id?: number | string;
  userId?: number | string;
  uid?: number | string;
  [key: string]: unknown;
}

const LEGACY_STORAGE_KEYS = [
  'token',
  'refreshToken',
  'role',
  'user',
  'forcePasswordChange'
] as const;

const AUTH_BROADCAST_CHANNEL = 'pts-auth';
const REFRESH_WEB_LOCK_NAME = 'pts-auth-refresh';

@Injectable({
  providedIn: 'root'
})
export class AuthService implements OnDestroy {
  private authApi = inject(AuthControllerService);
  private userApi = inject(UserControllerService);
  private router = inject(Router);

  /** Access token held strictly in memory (never persisted to Web Storage). */
  private readonly accessToken = signal<string | null>(null);

  /** Currently authenticated user profile held in memory. */
  readonly currentUser = signal<UserInfo | null>(null);

  /** Decoded JWT payload derived reactively from the in-memory access token. */
  readonly decodedToken = computed<JwtPayload | null>(() => this.parseJwt(this.accessToken()));

  /** Role derived from the signed JWT claim (fallback to in-memory user info). */
  readonly role = computed<string | null>(() => {
    const tokenRole = this.decodedToken()?.role;
    if (typeof tokenRole === 'string' && tokenRole.length > 0) {
      return tokenRole;
    }
    return this.currentUser()?.role ?? null;
  });

  /** Mandatory password change state derived from the in-memory user profile. */
  readonly forcePasswordChange = computed<boolean>(
    () => this.currentUser()?.forcePasswordChange === true
  );

  /** True when a non-expired access token is present in memory. */
  readonly isAuthenticated = computed<boolean>(() => {
    const token = this.accessToken();
    if (!token) return false;
    return !this.isTokenPayloadExpired(this.decodedToken());
  });

  /** Shared in-flight refresh observable to deduplicate concurrent 401 refresh calls. */
  private refreshInFlight$: Observable<ApiResponseTokenRefreshResponse> | null = null;

  /** Cross-tab communication channel to synchronize logouts. */
  private authChannel: BroadcastChannel | null = null;

  constructor() {
    this.purgeLegacyStorage();
    this.initBroadcastChannel();
  }

  ngOnDestroy(): void {
    this.authChannel?.close();
    this.authChannel = null;
  }

  getToken(): string | null {
    return this.accessToken();
  }

  setToken(token: string | null): void {
    this.accessToken.set(token);
  }

  clearAuthData(): void {
    this.accessToken.set(null);
    this.currentUser.set(null);
    this.purgeLegacyStorage();
  }

  /**
   * Authenticates the user. The refresh token is set by the backend as an HttpOnly cookie;
   * only the short-lived access token and user metadata are stored in memory signals.
   */
  login(request: AuthRequest): Observable<ApiResponseAuthData> {
    return this.authApi.login(request).pipe(
      tap((response: ApiResponseAuthData) => {
        if (response.success && response.data) {
          this.accessToken.set(response.data.token ?? null);
          const tokenRole = this.decodedToken()?.role;
          const user = response.data.user
            ? {
                ...response.data.user,
                role:
                  typeof tokenRole === 'string' && tokenRole.length > 0
                    ? tokenRole
                    : response.data.user.role
              }
            : null;
          this.currentUser.set(user);
        }
      })
    );
  }

  /**
   * Executes a single shared refresh call using the HttpOnly cookie.
   * Concurrent callers subscribe to the same in-flight observable; errors propagate to all.
   */
  refreshToken(): Observable<ApiResponseTokenRefreshResponse> {
    if (this.refreshInFlight$) {
      return this.refreshInFlight$;
    }

    const request$ = this.executeWithCrossTabLock(() =>
      this.authApi.refreshToken().pipe(
        tap((response: ApiResponseTokenRefreshResponse) => {
          const newAccessToken = response.data?.accessToken;
          if (!response.success || !newAccessToken) {
            throw new Error('EMPTY_REFRESH_TOKEN_RESPONSE');
          }
          this.accessToken.set(newAccessToken);
          const tokenRole = this.decodedToken()?.role;
          if (response.data?.user) {
            this.currentUser.set({
              ...response.data.user,
              role:
                typeof tokenRole === 'string' && tokenRole.length > 0
                  ? tokenRole
                  : response.data.user.role
            });
          } else if (tokenRole && this.currentUser()) {
            this.currentUser.set({
              ...this.currentUser()!,
              role: tokenRole
            });
          }
        })
      )
    ).pipe(
      finalize(() => {
        this.refreshInFlight$ = null;
      }),
      shareReplay({ bufferSize: 1, refCount: false })
    );

    this.refreshInFlight$ = request$;
    return request$;
  }

  /**
   * Convenience wrapper returning the refreshed access token string.
   */
  refreshSession(): Observable<string> {
    return this.refreshToken().pipe(
      map((response) => {
        const token = response.data?.accessToken;
        if (!token) {
          throw new Error('EMPTY_REFRESH_TOKEN_RESPONSE');
        }
        return token;
      })
    );
  }

  /**
   * Silent session restoration invoked at application startup (provideAppInitializer).
   * Never errors: resolves to true if session is active, false otherwise.
   */
  restoreSession(): Observable<boolean> {
    if (this.isAuthenticated()) {
      return of(true);
    }
    return this.refreshSession().pipe(
      map(() => true),
      catchError(() => {
        this.clearAuthData();
        return of(false);
      })
    );
  }

  /**
   * Calls backend to revoke the refresh token and clear the HttpOnly cookie,
   * then clears in-memory state and redirects to login.
   */
  logout(): void {
    this.authApi
      .logout()
      .pipe(
        timeout(3000),
        catchError(() => of(null)),
        finalize(() => {
          this.forceLogout(true);
        })
      )
      .subscribe();
  }

  /**
   * Clears local session state and navigates to login without calling the backend.
   */
  forceLogout(broadcast = true): void {
    this.clearAuthData();
    if (broadcast) {
      this.broadcastLogout();
    }
    this.router.navigate(['/auth/login']);
  }

  redirectToChangePassword(): void {
    const user = this.currentUser();
    if (user) {
      this.currentUser.set({ ...user, forcePasswordChange: true });
    } else {
      this.currentUser.set({ forcePasswordChange: true });
    }
    this.router.navigate(['/auth/change-password']);
  }

  changePasswordFirstLogin(
    newPassword: string,
    confirmNewPassword: string
  ): Observable<ApiResponseVoid> {
    return this.userApi.changePasswordFirstLogin({
      newPassword,
      confirmNewPassword
    });
  }

  isAccessTokenExpired(): boolean {
    return this.isTokenPayloadExpired(this.decodedToken());
  }

  decodeToken(): JwtPayload | null {
    return this.decodedToken();
  }

  getUserRole(): string | null {
    return this.role();
  }

  getUsernameFromToken(): string | null {
    const decoded = this.decodedToken();
    if (decoded && typeof decoded.sub === 'string' && decoded.sub.length > 0) {
      return decoded.sub;
    }
    return this.currentUser()?.username ?? null;
  }

  isForcePasswordChange(): boolean {
    return this.forcePasswordChange();
  }

  getUserIdFromToken(): number | null {
    const decoded = this.decodedToken();
    if (decoded) {
      const rawId = decoded.id ?? decoded.userId ?? decoded.uid;
      if (rawId !== undefined && rawId !== null && !isNaN(Number(rawId))) {
        return Number(rawId);
      }
    }
    if (this.currentUser()?.id !== undefined && this.currentUser()?.id !== null) {
      return Number(this.currentUser()!.id);
    }
    return null;
  }

  hasValidToken(): boolean {
    return this.isAuthenticated();
  }

  private isTokenPayloadExpired(decoded: JwtPayload | null): boolean {
    if (!decoded || typeof decoded.exp !== 'number') {
      return true;
    }
    const expirationDate = decoded.exp * 1000;
    return Date.now() >= expirationDate;
  }

  private parseJwt(token: string | null): JwtPayload | null {
    if (!token) return null;
    const parts = token.split('.');
    if (parts.length < 2 || !parts[1]) return null;

    try {
      let normalizedBase64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const padLength = (4 - (normalizedBase64.length % 4)) % 4;
      normalizedBase64 += '='.repeat(padLength);

      const jsonPayload = decodeURIComponent(
        atob(normalizedBase64)
          .split('')
          .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
          .join('')
      );
      return JSON.parse(jsonPayload) as JwtPayload;
    } catch {
      try {
        return JSON.parse(atob(parts[1])) as JwtPayload;
      } catch {
        return null;
      }
    }
  }

  private executeWithCrossTabLock<T>(operation: () => Observable<T>): Observable<T> {
    const locks =
      typeof navigator !== 'undefined'
        ? (navigator as Navigator & { locks?: { request?: Function } }).locks
        : undefined;

    if (!locks || typeof locks.request !== 'function') {
      return defer(operation);
    }

    return defer(() =>
      from(
        new Promise<T>((resolve, reject) => {
          locks.request!(REFRESH_WEB_LOCK_NAME, () =>
            new Promise<void>((releaseLock) => {
              operation().subscribe({
                next: (value) => {
                  resolve(value);
                  releaseLock();
                },
                error: (err) => {
                  reject(err);
                  releaseLock();
                }
              });
            })
          ).catch(reject);
        })
      )
    );
  }

  private initBroadcastChannel(): void {
    if (typeof BroadcastChannel === 'undefined') {
      return;
    }
    try {
      this.authChannel = new BroadcastChannel(AUTH_BROADCAST_CHANNEL);
      this.authChannel.onmessage = (event: MessageEvent<{ type?: string }>) => {
        if (event.data?.type === 'LOGOUT') {
          this.forceLogout(false);
        }
      };
    } catch {
      this.authChannel = null;
    }
  }

  private broadcastLogout(): void {
    try {
      this.authChannel?.postMessage({ type: 'LOGOUT' });
    } catch {
      // Ignore broadcast errors if channel is closed
    }
  }

  private purgeLegacyStorage(): void {
    if (typeof localStorage === 'undefined') {
      return;
    }
    try {
      for (const key of LEGACY_STORAGE_KEYS) {
        localStorage.removeItem(key);
      }
    } catch {
      // Ignore storage access errors in restricted environments
    }
  }
}
