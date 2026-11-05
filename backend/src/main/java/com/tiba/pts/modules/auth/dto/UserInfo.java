package com.tiba.pts.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfo {
  private Long id;
  private String username;
  private String role;
  private boolean forcePasswordChange;
  private Instant lastLoginAt;
}
