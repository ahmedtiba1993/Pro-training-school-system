package com.tiba.pts.modules.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.modules.auth.dto.AuthData;
import com.tiba.pts.modules.auth.dto.AuthRequest;
import com.tiba.pts.modules.auth.dto.UserInfo;
import com.tiba.pts.modules.auth.dto.response.TokenRefreshResponse;
import com.tiba.pts.modules.auth.service.AuthService;
import com.tiba.pts.modules.auth.service.RefreshTokenCookieService;
import com.tiba.pts.modules.auth.service.RefreshTokenService.IssuedRefreshToken;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

  private MockMvc mockMvc;

  @Mock
  private AuthService authService;

  private RefreshTokenCookieService cookieService;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    cookieService = new RefreshTokenCookieService("/api/auth", true, "Strict");
    AuthController authController = new AuthController(authService, cookieService);
    mockMvc =
        MockMvcBuilders.standaloneSetup(authController)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  @Test
  void login_success_shouldReturn200WithHttpOnlyCookieAndNoRefreshTokenInBody() throws Exception {
    AuthRequest request = new AuthRequest("admin_user", "password123");
    AuthData authData =
        AuthData.builder()
            .token("valid.jwt.token")
            .type("Bearer")
            .expiresIn(1800L)
            .user(
                UserInfo.builder()
                    .id(1L)
                    .username("admin_user")
                    .role("ROLE_ADMIN")
                    .forcePasswordChange(false)
                    .build())
            .build();
    IssuedRefreshToken issuedRefresh =
        new IssuedRefreshToken("valid.refresh.token", Instant.now().plusSeconds(3600));

    when(authService.login(any(AuthRequest.class)))
        .thenReturn(new AuthService.LoginResult(authData, issuedRefresh));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isOk())
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE,
                    containsString("pts_refresh_token=valid.refresh.token")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("AUTH_LOGIN_SUCCESS"))
        .andExpect(jsonPath("$.data.token").value("valid.jwt.token"))
        .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
        .andExpect(jsonPath("$.data.type").value("Bearer"))
        .andExpect(jsonPath("$.data.expiresIn").value(1800))
        .andExpect(jsonPath("$.data.user.username").value("admin_user"));
  }

  @Test
  void login_blankUsername_shouldReturn400BadRequest() throws Exception {
    AuthRequest request = new AuthRequest("", "password123");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void login_blankPassword_shouldReturn400BadRequest() throws Exception {
    AuthRequest request = new AuthRequest("admin_user", "");

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void login_oversizedPassword_shouldReturn400BadRequest() throws Exception {
    String longPassword = "A".repeat(129);
    AuthRequest request = new AuthRequest("admin_user", longPassword);

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
  }

  @Test
  void login_badCredentials_shouldReturn401Unauthorized() throws Exception {
    AuthRequest request = new AuthRequest("admin_user", "wrong_password");
    when(authService.login(any(AuthRequest.class)))
        .thenThrow(new BadCredentialsException("Invalid credentials"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("BAD_CREDENTIALS"));
  }

  @Test
  void login_accountSuspended_shouldReturn401Unauthorized() throws Exception {
    AuthRequest request = new AuthRequest("suspended_user", "password123");
    when(authService.login(any(AuthRequest.class)))
        .thenThrow(new LockedException("Account suspended"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ACCOUNT_SUSPENDED"));
  }

  @Test
  void login_accountDisabled_shouldReturn401Unauthorized() throws Exception {
    AuthRequest request = new AuthRequest("disabled_user", "password123");
    when(authService.login(any(AuthRequest.class)))
        .thenThrow(new DisabledException("Account disabled"));

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
  }

  @Test
  void refreshToken_success_shouldReadCookieRotateCookieAndReturnAccessTokenWithUserInfo()
      throws Exception {
    TokenRefreshResponse response =
        TokenRefreshResponse.builder()
            .accessToken("new.access.token")
            .tokenType("Bearer")
            .expiresIn(1800L)
            .user(
                UserInfo.builder()
                    .id(1L)
                    .username("admin_user")
                    .role("ROLE_ADMIN")
                    .forcePasswordChange(false)
                    .build())
            .build();
    IssuedRefreshToken rotatedCookieToken =
        new IssuedRefreshToken("new.refresh.token", Instant.now().plusSeconds(3600));

    when(authService.refreshToken("valid.refresh.token"))
        .thenReturn(new AuthService.RefreshResult(response, rotatedCookieToken));

    mockMvc
        .perform(
            post("/api/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookieService.COOKIE_NAME, "valid.refresh.token")))
        .andExpect(status().isOk())
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE,
                    containsString("pts_refresh_token=new.refresh.token")))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("AUTH_TOKEN_REFRESH_SUCCESS"))
        .andExpect(jsonPath("$.data.accessToken").value("new.access.token"))
        .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
        .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.data.expiresIn").value(1800))
        .andExpect(jsonPath("$.data.user.username").value("admin_user"))
        .andExpect(jsonPath("$.data.user.role").value("ROLE_ADMIN"));
  }

  @Test
  void refreshToken_missingCookie_shouldReturn409ConflictAndClearCookie() throws Exception {
    when(authService.refreshToken(null))
        .thenThrow(new BusinessValidationException("AUTH_REFRESH_TOKEN_MISSING"));

    mockMvc
        .perform(post("/api/auth/refresh"))
        .andExpect(status().isConflict())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("AUTH_REFRESH_TOKEN_MISSING"));
  }

  @Test
  void refreshToken_tokenExpired_shouldReturn409ConflictAndClearCookie() throws Exception {
    when(authService.refreshToken("expired.refresh.token"))
        .thenThrow(new BusinessValidationException("AUTH_REFRESH_TOKEN_EXPIRED"));

    mockMvc
        .perform(
            post("/api/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookieService.COOKIE_NAME, "expired.refresh.token")))
        .andExpect(status().isConflict())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("AUTH_REFRESH_TOKEN_EXPIRED"));
  }

  @Test
  void refreshToken_tokenRevoked_shouldReturn409ConflictAndClearCookie() throws Exception {
    when(authService.refreshToken("revoked.refresh.token"))
        .thenThrow(new BusinessValidationException("AUTH_REFRESH_TOKEN_REVOKED"));

    mockMvc
        .perform(
            post("/api/auth/refresh")
                .cookie(new Cookie(RefreshTokenCookieService.COOKIE_NAME, "revoked.refresh.token")))
        .andExpect(status().isConflict())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("AUTH_REFRESH_TOKEN_REVOKED"));
  }

  @Test
  void logout_success_shouldRevokeTokenAndClearCookie() throws Exception {
    doNothing().when(authService).logout("token.to.revoke");

    mockMvc
        .perform(
            post("/api/auth/logout")
                .cookie(new Cookie(RefreshTokenCookieService.COOKIE_NAME, "token.to.revoke")))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("pts_refresh_token=")))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("AUTH_LOGOUT_SUCCESS"));

    verify(authService).logout("token.to.revoke");
  }

  @Test
  void logout_withoutCookie_shouldStillReturn200AndClearCookie() throws Exception {
    doNothing().when(authService).logout(null);

    mockMvc
        .perform(post("/api/auth/logout"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
        .andExpect(jsonPath("$.success").value(true));

    verify(authService).logout(null);
  }
}
