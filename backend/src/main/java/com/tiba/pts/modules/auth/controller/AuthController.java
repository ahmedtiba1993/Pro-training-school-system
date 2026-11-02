package com.tiba.pts.modules.auth.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.modules.auth.dto.AuthData;
import com.tiba.pts.modules.auth.dto.AuthRequest;
import com.tiba.pts.modules.auth.dto.response.TokenRefreshResponse;
import com.tiba.pts.modules.auth.service.AuthService;
import com.tiba.pts.modules.auth.service.RefreshTokenCookieService;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;
  private final RefreshTokenCookieService refreshTokenCookieService;

  @PostMapping("/login")
  public ResponseEntity<ApiResponse<AuthData>> login(@Valid @RequestBody AuthRequest request) {
    AuthService.LoginResult result = authService.login(request);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.SET_COOKIE,
            refreshTokenCookieService.build(result.refreshToken()).toString())
        .body(ApiResponse.success("AUTH_LOGIN_SUCCESS", result.authData()));
  }

  @PostMapping("/refresh")
  public ResponseEntity<ApiResponse<TokenRefreshResponse>> refreshToken(
      @Parameter(hidden = true)
          @CookieValue(name = RefreshTokenCookieService.COOKIE_NAME, required = false)
          String refreshToken,
      HttpServletResponse servletResponse) {
    servletResponse.setHeader(
        HttpHeaders.SET_COOKIE, refreshTokenCookieService.clear().toString());
    AuthService.RefreshResult result = authService.refreshToken(refreshToken);
    servletResponse.setHeader(
        HttpHeaders.SET_COOKIE,
        refreshTokenCookieService.build(result.refreshToken()).toString());
    return ResponseEntity.ok(
        ApiResponse.success("AUTH_TOKEN_REFRESH_SUCCESS", result.response()));
  }

  @PostMapping("/logout")
  public ResponseEntity<ApiResponse<Void>> logout(
      @Parameter(hidden = true)
          @CookieValue(name = RefreshTokenCookieService.COOKIE_NAME, required = false)
          String refreshToken) {
    authService.logout(refreshToken);
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshTokenCookieService.clear().toString())
        .body(ApiResponse.success("AUTH_LOGOUT_SUCCESS", null));
  }
}
