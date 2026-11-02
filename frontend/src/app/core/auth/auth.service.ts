import { Injectable, OnDestroy, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, defer, from, of } from 'rxjs';
import { catchError, finalize, map, shareReplay, tap, timeout } from 'rxjs/operators';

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

type AuthBroadcastMessage =
  | { type: 'LOGOUT' }
  | { type: 'SESSION_REFRESHED'; accessToken: string; user: UserInfo | null };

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
  private readonly authApi = inject(AuthControllerService);
  private readonly userApi = inject(UserControllerService);
  private readonly router = inject(Router);

  /** Access token held strictly in memory (never persisted to Web Storage). */
  private readonly accessToken = signal<string | null>(null);

  /** Backing signal for the currently authenticated user profile held in memory. */
  private readonly _currentUser = signal<UserInfo | null>(null);

  /** Read-only signal exposing the currently authenticated user profile. */
  readonly currentUser = this._currentUser.asReadonly();

  /** Tracks whether initial startup session restoration has completed. */
  private readonly _sessionInitialized = signal<boolean>(false);
  readonly sessionInitialized = this._sessionInitialized.asReadonly();

  /** Tracks whether a silent startup session check is currently in flight. */
  private readonly _isSilentRestoreInProgress = signal<boolean>(false);
  readonly isSilentRestoreInProgress = this._isSilentRestoreInProgress.asReadonly();

  /** Decoded JWT payload derived reactively from the in-memory access token. */
  readonly decodedToken = computed<JwtPayload | null>(() => this.parseJwt(this.accessToken()));

  /** Role derived from the signed JWT claim (fallback to in-memory user info). */
  readonly role = computed<string | null>(() => {
    const tokenRole = this.decodedToken()?.role;
    if (typeof tokenRole === 'string' && tokenRole.length > 0) {
      return tokenRole;
    }
    return this._currentUser()?.role ?? null;
  });

  /** Mandatory password change state derived from the in-memory user profile. */
  readonly forcePasswordChange = computed<boolean>(
    () => this._currentUser()?.forcePasswordChange === true
  );

  /** True when a non-expired access token is present in memory. */
  readonly isAuthenticated = computed<boolean>(() => {
    const token = this.accessToken();
    if (!token) return false;
    return !this.isTokenPayloadExpired(this.decodedToken());
  });

  /** Shared in-flight refresh observable to deduplicate concurrent 401 refresh calls. */
  private refreshInFlight$: Observable<ApiResponseTokenRefreshResponse> | null = null;

  /** Cross-tab communication channel to synchronize logouts and token rotations. */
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
    this._currentUser.set(null);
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
          this._currentUser.set(user);
          this._sessionInitialized.set(true);
          if (response.data.token) {
            this.broadcastSessionRefreshed(response.data.token, user);
          }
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

    const tokenBeforeRefresh = this.accessToken();

    const request$ = this.executeWithCrossTabLock(tokenBeforeRefresh, () =>
      this.authApi.refreshToken().pipe(
        tap((response: ApiResponseTokenRefreshResponse) => {
          const newAccessToken = response.data?.accessToken;
          if (!response.success || !newAccessToken) {
            throw new Error('EMPTY_REFRESH_TOKEN_RESPONSE');
          }
          this.accessToken.set(newAccessToken);
          const tokenRole = this.decodedToken()?.role;
          if (response.data?.user) {
            this._currentUser.set({
              ...response.data.user,
              role:
                typeof tokenRole === 'string' && tokenRole.length > 0
                  ? tokenRole
                  : response.data.user.role
            });
          } else if (tokenRole && this._currentUser()) {
            this._currentUser.set({
              ...this._currentUser()!,
              role: tokenRole
            });
          }
          this._sessionInitialized.set(true);
          this.broadcastSessionRefreshed(newAccessToken, this._currentUser());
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
      this._sessionInitialized.set(true);
      return of(true);
    }
    this._isSilentRestoreInProgress.set(true);
    return this.refreshSession().pipe(
      map(() => true),
      catchError(() => {
        this.clearAuthData();
        return of(false);
      }),
      finalize(() => {
        this._isSilentRestoreInProgress.set(false);
        this._sessionInitialized.set(true);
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
    this._sessionInitialized.set(true);
    if (broadcast) {
      this.broadcastLogout();
    }
    this.router.navigate(['/auth/login']);
  }

  redirectToChangePassword(): void {
    const user = this._currentUser();
    if (user) {
      this._currentUser.set({ ...user, forcePasswordChange: true });
    } else {
      this._currentUser.set({ forcePasswordChange: true });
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
    return this._currentUser()?.username ?? null;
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
    if (this._currentUser()?.id !== undefined && this._currentUser()?.id !== null) {
      return Number(this._currentUser()!.id);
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

  private executeWithCrossTabLock(
    tokenBeforeLock: string | null,
    operation: () => Observable<ApiResponseTokenRefreshResponse>
  ): Observable<ApiResponseTokenRefreshResponse> {
    const locks =
      typeof navigator !== 'undefined'
        ? (navigator as Navigator & { locks?: { request?: Function } }).locks
        : undefined;

    if (!locks || typeof locks.request !== 'function') {
      return defer(operation);
    }

    return defer(() =>
      from(
        new Promise<ApiResponseTokenRefreshResponse>((resolve, reject) => {
          locks.request!(REFRESH_WEB_LOCK_NAME, () =>
            new Promise<void>((releaseLock) => {
              // If another tab already rotated the token while we were waiting for the lock,
              // reuse the broadcasted in-memory token instead of rotating the cookie a second time.
              const currentToken = this.accessToken();
              if (currentToken && currentToken !== tokenBeforeLock && this.isAuthenticated()) {
                resolve({
                  success: true,
                  message: 'AUTH_TOKEN_REFRESH_SUCCESS',
                  data: {
                    accessToken: currentToken,
                    tokenType: 'Bearer',
                    user: this._currentUser() ?? undefined
                  }
                });
                releaseLock();
                return;
              }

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
      this.authChannel.onmessage = (event: MessageEvent<AuthBroadcastMessage>) => {
        if (event.data?.type === 'LOGOUT') {
          this.forceLogout(false);
        } else if (event.data?.type === 'SESSION_REFRESHED' && event.data.accessToken) {
          this.accessToken.set(event.data.accessToken);
          if (event.data.user !== undefined) {
            this._currentUser.set(event.data.user);
          }
          this._sessionInitialized.set(true);
        }
      };
    } catch {
      this.authChannel = null;
    }
  }

  private broadcastLogout(): void {
    try {
      this.authChannel?.postMessage({ type: 'LOGOUT' } satisfies AuthBroadcastMessage);
    } catch {
      // Ignore broadcast errors if channel is closed
    }
  }

  private broadcastSessionRefreshed(accessToken: string, user: UserInfo | null): void {
    try {
      this.authChannel?.postMessage({
        type: 'SESSION_REFRESHED',
        accessToken,
        user
      } satisfies AuthBroadcastMessage);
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
