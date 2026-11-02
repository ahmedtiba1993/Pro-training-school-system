package com.tiba.pts.core.security.service;

import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
public class AccountStatusValidator {

  public void validate(UserDetails user) {
    if (!user.isAccountNonLocked()) {
      throw new LockedException("AUTH_ACCOUNT_SUSPENDED");
    }
    if (!user.isEnabled() || !user.isAccountNonExpired()) {
      throw new DisabledException("AUTH_ACCOUNT_DISABLED");
    }
    if (!user.isCredentialsNonExpired()) {
      throw new CredentialsExpiredException("AUTH_CREDENTIALS_EXPIRED");
    }
  }
}
