package com.tiba.pts.core.security.config;

import com.tiba.pts.core.security.service.AccountStatusValidator;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationProviderTest {

  @Mock
  private UserDetailsService userDetailsService;

  private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
  private final AccountStatusValidator accountStatusValidator = new AccountStatusValidator();
  private final SecurityConfig securityConfig =
      new SecurityConfig(null, null, null, null, null, null);

  private AuthenticationProvider authenticationProvider;

  @BeforeEach
  void setUp() {
    authenticationProvider =
        securityConfig.authenticationProvider(
            userDetailsService, passwordEncoder, accountStatusValidator);
  }

  @Test
  void authenticate_withInvalidPasswordOnSuspendedAccount_shouldThrowBadCredentialsException() {
    String rawPassword = "validPassword123";
    String encodedPassword = passwordEncoder.encode(rawPassword);

    User suspendedUser =
        User.builder()
            .id(1L)
            .username("suspended_user")
            .password(encodedPassword)
            .status(UserStatus.SUSPENDED)
            .role(Role.ROLE_ADMIN)
            .build();

    when(userDetailsService.loadUserByUsername("suspended_user")).thenReturn(suspendedUser);

    UsernamePasswordAuthenticationToken token =
        UsernamePasswordAuthenticationToken.unauthenticated("suspended_user", "wrongPassword");

    assertThrows(BadCredentialsException.class, () -> authenticationProvider.authenticate(token));
  }

  @Test
  void authenticate_withInvalidPasswordOnArchivedAccount_shouldThrowBadCredentialsException() {
    String rawPassword = "validPassword123";
    String encodedPassword = passwordEncoder.encode(rawPassword);

    User archivedUser =
        User.builder()
            .id(2L)
            .username("archived_user")
            .password(encodedPassword)
            .status(UserStatus.ARCHIVED)
            .role(Role.ROLE_ADMIN)
            .build();

    when(userDetailsService.loadUserByUsername("archived_user")).thenReturn(archivedUser);

    UsernamePasswordAuthenticationToken token =
        UsernamePasswordAuthenticationToken.unauthenticated("archived_user", "wrongPassword");

    assertThrows(BadCredentialsException.class, () -> authenticationProvider.authenticate(token));
  }

  @Test
  void authenticate_withValidPasswordOnSuspendedAccount_shouldThrowLockedException() {
    String rawPassword = "validPassword123";
    String encodedPassword = passwordEncoder.encode(rawPassword);

    User suspendedUser =
        User.builder()
            .id(1L)
            .username("suspended_user")
            .password(encodedPassword)
            .status(UserStatus.SUSPENDED)
            .role(Role.ROLE_ADMIN)
            .build();

    when(userDetailsService.loadUserByUsername("suspended_user")).thenReturn(suspendedUser);

    UsernamePasswordAuthenticationToken token =
        UsernamePasswordAuthenticationToken.unauthenticated("suspended_user", rawPassword);

    LockedException exception =
        assertThrows(LockedException.class, () -> authenticationProvider.authenticate(token));
    assertEquals("AUTH_ACCOUNT_SUSPENDED", exception.getMessage());
  }

  @Test
  void authenticate_withValidPasswordOnArchivedAccount_shouldThrowDisabledException() {
    String rawPassword = "validPassword123";
    String encodedPassword = passwordEncoder.encode(rawPassword);

    User archivedUser =
        User.builder()
            .id(2L)
            .username("archived_user")
            .password(encodedPassword)
            .status(UserStatus.ARCHIVED)
            .role(Role.ROLE_ADMIN)
            .build();

    when(userDetailsService.loadUserByUsername("archived_user")).thenReturn(archivedUser);

    UsernamePasswordAuthenticationToken token =
        UsernamePasswordAuthenticationToken.unauthenticated("archived_user", rawPassword);

    DisabledException exception =
        assertThrows(DisabledException.class, () -> authenticationProvider.authenticate(token));
    assertEquals("AUTH_ACCOUNT_DISABLED", exception.getMessage());
  }

  @Test
  void authenticate_withValidPasswordOnActiveAccount_shouldSucceed() {
    String rawPassword = "validPassword123";
    String encodedPassword = passwordEncoder.encode(rawPassword);

    User activeUser =
        User.builder()
            .id(3L)
            .username("active_user")
            .password(encodedPassword)
            .status(UserStatus.ACTIVE)
            .role(Role.ROLE_ADMIN)
            .build();

    when(userDetailsService.loadUserByUsername("active_user")).thenReturn(activeUser);

    UsernamePasswordAuthenticationToken token =
        UsernamePasswordAuthenticationToken.unauthenticated("active_user", rawPassword);

    Authentication authResult = authenticationProvider.authenticate(token);

    assertNotNull(authResult);
    assertTrue(authResult.isAuthenticated());
    assertEquals(activeUser, authResult.getPrincipal());
  }
}
