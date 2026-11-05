package com.tiba.pts.modules.auth.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.security.jwt.JwtService;
import com.tiba.pts.modules.auth.dto.AuthData;
import com.tiba.pts.modules.auth.dto.AuthRequest;
import com.tiba.pts.modules.auth.dto.response.TokenRefreshResponse;
import com.tiba.pts.modules.auth.mapper.AuthMapper;
import com.tiba.pts.modules.auth.service.RefreshTokenService.IssuedRefreshToken;
import com.tiba.pts.modules.auth.service.RefreshTokenService.RotatedRefreshToken;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

  private static final String TOKEN_TYPE = "Bearer";

  private final AuthenticationManager authenticationManager;
  private final JwtService jwtService;
  private final RefreshTokenService refreshTokenService;
  private final AuthMapper authMapper;
  private final UserRepository userRepository;

  /** Internal login result: JSON response body + refresh token to be set as an HttpOnly cookie. */
  public record LoginResult(AuthData authData, IssuedRefreshToken refreshToken) {}

  /** Internal refresh result: JSON response body + rotated refresh token to be set as an HttpOnly cookie. */
  public record RefreshResult(TokenRefreshResponse response, IssuedRefreshToken refreshToken) {}

  @Transactional
  public LoginResult login(AuthRequest request) {
    Authentication authentication =
        authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated(
                request.username(), request.password()));

    User user = (User) authentication.getPrincipal();

    user.setLastLoginAt(Instant.now());
    userRepository.save(user);

    IssuedRefreshToken refreshToken = refreshTokenService.createRefreshToken(user);

    AuthData authData =
        AuthData.builder()
            .token(jwtService.generateToken(user))
            .type(TOKEN_TYPE)
            .expiresIn(jwtService.getExpirationInSeconds())
            .user(authMapper.toUserInfo(user))
            .build();

    return new LoginResult(authData, refreshToken);
  }

  @Transactional(noRollbackFor = BusinessValidationException.class)
  public RefreshResult refreshToken(String rawRefreshToken) {
    if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
      throw new BusinessValidationException("AUTH_REFRESH_TOKEN_MISSING");
    }

    RotatedRefreshToken rotated = refreshTokenService.rotateRefreshToken(rawRefreshToken);
    User user = rotated.user();

    TokenRefreshResponse response =
        TokenRefreshResponse.builder()
            .accessToken(jwtService.generateToken(user))
            .tokenType(TOKEN_TYPE)
            .expiresIn(jwtService.getExpirationInSeconds())
            .user(authMapper.toUserInfo(user))
            .build();

    return new RefreshResult(response, rotated.refreshToken());
  }

  /** Revokes the refresh token if present. Idempotent: missing cookie results in a no-op. */
  @Transactional
  public void logout(String rawRefreshToken) {
    if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
      return;
    }
    refreshTokenService.revokeToken(rawRefreshToken);
  }
}
