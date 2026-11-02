package com.tiba.pts.core.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSRF protection by validating the {@code Origin} header (with fallback to {@code Referer})
 * on authentication endpoints that consume the HttpOnly refresh token cookie
 * ({@code /api/auth/refresh} and {@code /api/auth/logout}).
 */
@Component
public class AuthOriginValidationFilter extends OncePerRequestFilter {

  private static final Set<String> PROTECTED_COOKIE_PATHS =
      Set.of("/api/auth/refresh", "/api/auth/logout");

  private final Set<String> allowedOrigins;
  private final HandlerExceptionResolver resolver;

  public AuthOriginValidationFilter(
      @Value("${app.cors.allowed-origins}") String allowedOriginsConfig,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
    this.allowedOrigins =
        Arrays.stream(allowedOriginsConfig.split(","))
            .map(String::trim)
            .map(AuthOriginValidationFilter::stripTrailingSlash)
            .filter(origin -> !origin.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
    this.resolver = resolver;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if (!HttpMethod.POST.matches(request.getMethod())) {
      return true;
    }
    String path = extractApplicationPath(request);
    return !PROTECTED_COOKIE_PATHS.contains(path);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String requestOrigin = resolveRequestOrigin(request);
    if (requestOrigin == null || !allowedOrigins.contains(requestOrigin)) {
      resolver.resolveException(
          request, response, null, new AccessDeniedException("AUTH_ORIGIN_NOT_ALLOWED"));
      return;
    }

    filterChain.doFilter(request, response);
  }

  private String resolveRequestOrigin(HttpServletRequest request) {
    String origin = request.getHeader(HttpHeaders.ORIGIN);
    if (origin != null && !origin.isBlank() && !"null".equalsIgnoreCase(origin.trim())) {
      return stripTrailingSlash(origin.trim());
    }

    String referer = request.getHeader(HttpHeaders.REFERER);
    if (referer == null || referer.isBlank()) {
      return null;
    }

    try {
      URI uri = URI.create(referer.trim());
      if (uri.getScheme() == null || uri.getHost() == null) {
        return null;
      }
      StringBuilder sb = new StringBuilder(uri.getScheme()).append("://").append(uri.getHost());
      if (uri.getPort() != -1) {
        sb.append(':').append(uri.getPort());
      }
      return sb.toString();
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }

  private String extractApplicationPath(HttpServletRequest request) {
    String path = request.getServletPath();
    if (path == null || path.isEmpty()) {
      path = request.getRequestURI();
      String contextPath = request.getContextPath();
      if (contextPath != null && !contextPath.isEmpty() && path != null && path.startsWith(contextPath)) {
        path = path.substring(contextPath.length());
      }
    }
    if (path == null) {
      return "";
    }
    return (path.length() > 1 && path.endsWith("/")) ? path.substring(0, path.length() - 1) : path;
  }

  private static String stripTrailingSlash(String value) {
    return (value.length() > 1 && value.endsWith("/"))
        ? value.substring(0, value.length() - 1)
        : value;
  }
}
