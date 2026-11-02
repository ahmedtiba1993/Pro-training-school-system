package com.tiba.pts.core.security.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthOriginValidationFilterTest {

  @Mock
  private HandlerExceptionResolver resolver;

  @Mock
  private FilterChain filterChain;

  private AuthOriginValidationFilter filter;

  @BeforeEach
  void setUp() {
    filter =
        new AuthOriginValidationFilter(
            "http://localhost:4200, https://app.pts.ma/", resolver);
  }

  @Test
  void shouldNotFilter_nonProtectedEndpoints() {
    MockHttpServletRequest loginReq = new MockHttpServletRequest("POST", "/api/auth/login");
    loginReq.setServletPath("/api/auth/login");
    assertTrue(filter.shouldNotFilter(loginReq));

    MockHttpServletRequest getReq = new MockHttpServletRequest("GET", "/api/v1/students");
    getReq.setServletPath("/api/v1/students");
    assertTrue(filter.shouldNotFilter(getReq));
  }

  @Test
  void shouldFilter_refreshAndLogoutPostEndpoints() {
    MockHttpServletRequest refreshReq = new MockHttpServletRequest("POST", "/api/auth/refresh");
    refreshReq.setServletPath("/api/auth/refresh");
    assertFalse(filter.shouldNotFilter(refreshReq));

    MockHttpServletRequest logoutReq = new MockHttpServletRequest("POST", "/api/auth/logout");
    logoutReq.setServletPath("/api/auth/logout");
    assertFalse(filter.shouldNotFilter(logoutReq));
  }

  @Test
  void doFilter_whenAllowedOriginHeaderPresent_shouldContinueChain() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/refresh");
    request.setServletPath("/api/auth/refresh");
    request.addHeader(HttpHeaders.ORIGIN, "http://localhost:4200");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    verifyNoInteractions(resolver);
  }

  @Test
  void doFilter_whenOriginMissingButRefererMatchesAllowedOrigin_shouldContinueChain()
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/logout");
    request.setServletPath("/api/auth/logout");
    request.addHeader(HttpHeaders.REFERER, "https://app.pts.ma/admin/dashboard?tab=1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    verifyNoInteractions(resolver);
  }

  @Test
  void doFilter_whenForeignOriginHeader_shouldRejectWith403AuthOriginNotAllowed()
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/refresh");
    request.setServletPath("/api/auth/refresh");
    request.addHeader(HttpHeaders.ORIGIN, "https://evil.example.com");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    ArgumentCaptor<Exception> captor = ArgumentCaptor.forClass(Exception.class);
    verify(resolver).resolveException(eq(request), eq(response), isNull(), captor.capture());
    verify(filterChain, never()).doFilter(any(), any());
    assertInstanceOf(AccessDeniedException.class, captor.getValue());
    assertEquals("AUTH_ORIGIN_NOT_ALLOWED", captor.getValue().getMessage());
  }

  @Test
  void doFilter_whenBothOriginAndRefererMissing_shouldRejectWith403() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/refresh");
    request.setServletPath("/api/auth/refresh");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, filterChain);

    verify(resolver).resolveException(eq(request), eq(response), isNull(), any(AccessDeniedException.class));
    verify(filterChain, never()).doFilter(any(), any());
  }
}
