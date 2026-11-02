package com.tiba.pts.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Login response. The refresh token is intentionally NOT exposed in the JSON body: it is
 * transmitted exclusively via an HttpOnly cookie (see RefreshTokenCookieService).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthData {
  private String token;
  private String type;
  private long expiresIn;
  private UserInfo user;
}
