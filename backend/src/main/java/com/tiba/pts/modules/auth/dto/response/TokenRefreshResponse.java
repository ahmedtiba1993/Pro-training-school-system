package com.tiba.pts.modules.auth.dto.response;

import com.tiba.pts.modules.auth.dto.UserInfo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Session refresh response. The refresh token rotates via the HttpOnly cookie; the body
 * contains only the new access token and updated user metadata (role, forcePasswordChange)
 * allowing the frontend to restore its session without local storage persistence.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenRefreshResponse {
  private String accessToken;
  private String tokenType;
  private long expiresIn;
  private UserInfo user;
}
