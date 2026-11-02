package com.tiba.pts.modules.auth.service;

import com.tiba.pts.modules.auth.service.RefreshTokenService.IssuedRefreshToken;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RefreshTokenCookieServiceTest {

  @Test
  void build_shouldCreateHttpOnlySecureCookieWithConfiguredAttributes() {
    RefreshTokenCookieService service =
        new RefreshTokenCookieService("/api/auth", true, "Strict");
    IssuedRefreshToken issued =
        new IssuedRefreshToken("raw-token-value", Instant.now().plusSeconds(3600));

    ResponseCookie cookie = service.build(issued);

    assertEquals(RefreshTokenCookieService.COOKIE_NAME, cookie.getName());
    assertEquals("raw-token-value", cookie.getValue());
    assertTrue(cookie.isHttpOnly());
    assertTrue(cookie.isSecure());
    assertEquals("/api/auth", cookie.getPath());
    assertEquals("Strict", cookie.getSameSite());
    assertTrue(cookie.getMaxAge().getSeconds() > 3500 && cookie.getMaxAge().getSeconds() <= 3600);
  }

  @Test
  void clear_shouldReturnExpiredCookieWithZeroMaxAge() {
    RefreshTokenCookieService service =
        new RefreshTokenCookieService("/api/auth", false, "Lax");

    ResponseCookie cookie = service.clear();

    assertEquals(RefreshTokenCookieService.COOKIE_NAME, cookie.getName());
    assertEquals("", cookie.getValue());
    assertTrue(cookie.isHttpOnly());
    assertFalse(cookie.isSecure());
    assertEquals("/api/auth", cookie.getPath());
    assertEquals("Lax", cookie.getSameSite());
    assertEquals(Duration.ZERO, cookie.getMaxAge());
  }

  @Test
  void constructor_shouldRejectInvalidSameSite() {
    assertThrows(
        IllegalStateException.class,
        () -> new RefreshTokenCookieService("/api/auth", true, "Invalid"));
  }

  @Test
  void constructor_shouldRejectSameSiteNoneWithoutSecure() {
    assertThrows(
        IllegalStateException.class,
        () -> new RefreshTokenCookieService("/api/auth", false, "None"));
  }
}
