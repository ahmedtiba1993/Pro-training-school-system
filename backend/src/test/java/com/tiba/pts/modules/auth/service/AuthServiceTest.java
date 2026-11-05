package com.tiba.pts.modules.auth.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.security.jwt.JwtService;
import com.tiba.pts.modules.auth.dto.AuthRequest;
import com.tiba.pts.modules.auth.dto.UserInfo;
import com.tiba.pts.modules.auth.mapper.AuthMapper;
import com.tiba.pts.modules.auth.service.RefreshTokenService.IssuedRefreshToken;
import com.tiba.pts.modules.auth.service.RefreshTokenService.RotatedRefreshToken;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import com.tiba.pts.modules.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock
  private AuthenticationManager authenticationManager;

  @Mock
  private JwtService jwtService;

  @Mock
  private RefreshTokenService refreshTokenService;

  @Mock
  private AuthMapper authMapper;

  @Mock
  private UserRepository userRepository;

  @InjectMocks
  private AuthService authService;

  @Test
  void login_success_shouldReturnLoginResultWithAuthDataAndIssuedRefreshToken() {
    AuthRequest request = new AuthRequest("admin_user", "password123");
    User user =
        User.builder()
            .id(1L)
            .username("admin_user")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .forcePasswordChange(false)
            .build();

    UserInfo userInfo =
        UserInfo.builder()
            .id(1L)
            .username("admin_user")
            .role("ROLE_ADMIN")
            .forcePasswordChange(false)
            .build();

    IssuedRefreshToken issuedRefreshToken =
        new IssuedRefreshToken("mock.raw.refresh.token", Instant.now().plusSeconds(3600));

    Authentication auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenReturn(auth);
    when(jwtService.generateToken(user)).thenReturn("mock.jwt.token");
    when(jwtService.getExpirationInSeconds()).thenReturn(1800L);
    when(refreshTokenService.createRefreshToken(user)).thenReturn(issuedRefreshToken);
    when(authMapper.toUserInfo(user)).thenReturn(userInfo);
    when(userRepository.save(user)).thenReturn(user);

    AuthService.LoginResult result = authService.login(request);

    assertNotNull(result);
    assertNotNull(result.authData());
    assertEquals("mock.jwt.token", result.authData().getToken());
    assertEquals("Bearer", result.authData().getType());
    assertEquals(1800L, result.authData().getExpiresIn());
    assertNotNull(result.authData().getUser());
    assertEquals("admin_user", result.authData().getUser().getUsername());
    assertEquals("ROLE_ADMIN", result.authData().getUser().getRole());
    assertFalse(result.authData().getUser().isForcePasswordChange());
    assertEquals("mock.raw.refresh.token", result.refreshToken().rawToken());
    assertNotNull(user.getLastLoginAt());

    verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
    verify(userRepository).save(user);
    verify(jwtService).generateToken(user);
    verify(jwtService).getExpirationInSeconds();
    verify(refreshTokenService).createRefreshToken(user);
    verify(authMapper).toUserInfo(user);
  }

  @Test
  void login_shouldThrowBadCredentialsException_whenCredentialsAreInvalid() {
    AuthRequest request = new AuthRequest("admin_user", "wrong_password");
    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenThrow(new BadCredentialsException("Bad credentials"));

    assertThrows(BadCredentialsException.class, () -> authService.login(request));
    verify(jwtService, never()).generateToken(any());
    verify(refreshTokenService, never()).createRefreshToken(any());
    verify(userRepository, never()).save(any());
  }

  @Test
  void login_shouldThrowLockedException_whenAccountIsSuspended() {
    AuthRequest request = new AuthRequest("suspended_user", "password123");
    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenThrow(new LockedException("AUTH_ACCOUNT_SUSPENDED"));

    assertThrows(LockedException.class, () -> authService.login(request));
    verify(jwtService, never()).generateToken(any());
    verify(refreshTokenService, never()).createRefreshToken(any());
    verify(userRepository, never()).save(any());
  }

  @Test
  void login_shouldThrowDisabledException_whenAccountIsArchived() {
    AuthRequest request = new AuthRequest("archived_user", "password123");
    when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
        .thenThrow(new DisabledException("AUTH_ACCOUNT_DISABLED"));

    assertThrows(DisabledException.class, () -> authService.login(request));
    verify(jwtService, never()).generateToken(any());
    verify(refreshTokenService, never()).createRefreshToken(any());
    verify(userRepository, never()).save(any());
  }

  @Test
  void refreshToken_success_shouldReturnRefreshResultWithUserInfoAndRotatedCookieToken() {
    User user =
        User.builder()
            .id(1L)
            .username("admin_user")
            .role(Role.ROLE_ADMIN)
            .status(UserStatus.ACTIVE)
            .forcePasswordChange(false)
            .build();

    UserInfo userInfo =
        UserInfo.builder()
            .id(1L)
            .username("admin_user")
            .role("ROLE_ADMIN")
            .forcePasswordChange(false)
            .build();

    IssuedRefreshToken newIssuedToken =
        new IssuedRefreshToken("new.raw.rotated.token", Instant.now().plusSeconds(3600));
    RotatedRefreshToken rotatedResult = new RotatedRefreshToken(user, newIssuedToken);

    when(refreshTokenService.rotateRefreshToken("valid.refresh.token")).thenReturn(rotatedResult);
    when(jwtService.generateToken(user)).thenReturn("new.access.token");
    when(jwtService.getExpirationInSeconds()).thenReturn(1800L);
    when(authMapper.toUserInfo(user)).thenReturn(userInfo);

    AuthService.RefreshResult result = authService.refreshToken("valid.refresh.token");

    assertNotNull(result);
    assertEquals("new.access.token", result.response().getAccessToken());
    assertEquals("Bearer", result.response().getTokenType());
    assertEquals(1800L, result.response().getExpiresIn());
    assertNotNull(result.response().getUser());
    assertEquals("admin_user", result.response().getUser().getUsername());
    assertEquals("ROLE_ADMIN", result.response().getUser().getRole());
    assertEquals("new.raw.rotated.token", result.refreshToken().rawToken());

    verify(refreshTokenService).rotateRefreshToken("valid.refresh.token");
    verify(jwtService).generateToken(user);
    verify(jwtService).getExpirationInSeconds();
    verify(authMapper).toUserInfo(user);
  }

  @Test
  void refreshToken_missingOrBlankToken_shouldThrowBusinessValidationException() {
    BusinessValidationException exNull =
        assertThrows(BusinessValidationException.class, () -> authService.refreshToken(null));
    assertEquals("AUTH_REFRESH_TOKEN_MISSING", exNull.getMessage());

    BusinessValidationException exBlank =
        assertThrows(BusinessValidationException.class, () -> authService.refreshToken("   "));
    assertEquals("AUTH_REFRESH_TOKEN_MISSING", exBlank.getMessage());

    verifyNoInteractions(refreshTokenService);
  }

  @Test
  void logout_shouldCallRefreshTokenServiceRevokeToken_whenTokenPresent() {
    doNothing().when(refreshTokenService).revokeToken("token-to-revoke");

    authService.logout("token-to-revoke");

    verify(refreshTokenService).revokeToken("token-to-revoke");
  }

  @Test
  void logout_shouldBeIdempotent_whenTokenNullOrBlank() {
    authService.logout(null);
    authService.logout("  ");

    verifyNoInteractions(refreshTokenService);
  }
}
