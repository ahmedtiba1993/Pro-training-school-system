package com.tiba.pts.modules.auth.service;

import com.tiba.pts.modules.auth.service.RefreshTokenService.IssuedRefreshToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * Builds HttpOnly cookies carrying the refresh token.
 *
 * <p>The cookie is never readable by JavaScript (HttpOnly), is restricted to authentication
 * endpoints (Path), and is protected against cross-site leakage (SameSite).
 */
@Component
public class RefreshTokenCookieService {

  public static final String COOKIE_NAME = "pts_refresh_token";

  private static final Set<String> ALLOWED_SAME_SITE_VALUES = Set.of("Strict", "Lax", "None");

  private final String path;
  private final boolean secure;
  private final String sameSite;

  public RefreshTokenCookieService(
      @Value("${app.auth.refresh-cookie.path:/api/auth}") String path,
      @Value("${app.auth.refresh-cookie.secure:true}") boolean secure,
      @Value("${app.auth.refresh-cookie.same-site:Strict}") String sameSite) {
    if (!ALLOWED_SAME_SITE_VALUES.contains(sameSite)) {
      throw new IllegalStateException(
          "app.auth.refresh-cookie.same-site must be one of " + ALLOWED_SAME_SITE_VALUES);
    }
    if ("None".equals(sameSite) && !secure) {
      throw new IllegalStateException(
          "app.auth.refresh-cookie.same-site=None requires app.auth.refresh-cookie.secure=true");
    }
    this.path = path;
    this.secure = secure;
    this.sameSite = sameSite;
  }

  /** Cookie containing the raw refresh token, aligned with its database expiration timestamp. */
  public ResponseCookie build(IssuedRefreshToken refreshToken) {
    long maxAgeSeconds =
        Math.max(0L, Duration.between(Instant.now(), refreshToken.expiryDate()).getSeconds());
    return baseCookie(refreshToken.rawToken()).maxAge(maxAgeSeconds).build();
  }

  /** Clear cookie (same name and path, Max-Age=0). */
  public ResponseCookie clear() {
    return baseCookie("").maxAge(0L).build();
  }

  private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
    return ResponseCookie.from(COOKIE_NAME, value)
        .httpOnly(true)
        .secure(secure)
        .path(path)
        .sameSite(sameSite);
  }
}
