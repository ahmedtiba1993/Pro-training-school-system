package com.tiba.pts.core.security.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountStatusValidatorTest {

  @Mock
  private UserDetails userDetails;

  private AccountStatusValidator validator;

  @BeforeEach
  void setUp() {
    validator = new AccountStatusValidator();
  }

  @Test
  void validate_whenAccountLocked_shouldThrowLockedException() {
    when(userDetails.isAccountNonLocked()).thenReturn(false);

    LockedException exception =
        assertThrows(LockedException.class, () -> validator.validate(userDetails));
    assertEquals("AUTH_ACCOUNT_SUSPENDED", exception.getMessage());
  }

  @Test
  void validate_whenAccountDisabled_shouldThrowDisabledException() {
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isEnabled()).thenReturn(false);

    DisabledException exception =
        assertThrows(DisabledException.class, () -> validator.validate(userDetails));
    assertEquals("AUTH_ACCOUNT_DISABLED", exception.getMessage());
  }

  @Test
  void validate_whenAccountExpired_shouldThrowDisabledException() {
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isEnabled()).thenReturn(true);
    when(userDetails.isAccountNonExpired()).thenReturn(false);

    DisabledException exception =
        assertThrows(DisabledException.class, () -> validator.validate(userDetails));
    assertEquals("AUTH_ACCOUNT_DISABLED", exception.getMessage());
  }

  @Test
  void validate_whenCredentialsExpired_shouldThrowCredentialsExpiredException() {
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isEnabled()).thenReturn(true);
    when(userDetails.isAccountNonExpired()).thenReturn(true);
    when(userDetails.isCredentialsNonExpired()).thenReturn(false);

    CredentialsExpiredException exception =
        assertThrows(CredentialsExpiredException.class, () -> validator.validate(userDetails));
    assertEquals("AUTH_CREDENTIALS_EXPIRED", exception.getMessage());
  }

  @Test
  void validate_whenAccountIsValid_shouldPassWithoutException() {
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isEnabled()).thenReturn(true);
    when(userDetails.isAccountNonExpired()).thenReturn(true);
    when(userDetails.isCredentialsNonExpired()).thenReturn(true);

    assertDoesNotThrow(() -> validator.validate(userDetails));
  }
}
