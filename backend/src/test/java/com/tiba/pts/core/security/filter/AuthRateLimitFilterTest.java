package com.tiba.pts.core.security.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import jakarta.servlet.ServletException;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class AuthRateLimitFilterTest {

  private ObjectMapper objectMapper;
  private AuthRateLimitFilter filter;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper();
    filter = new AuthRateLimitFilter(objectMapper);
  }

  @Test
  @DisplayName("shouldNotFilter doit renvoyer true pour les routes hors /api/auth/")
  void shouldNotFilter_nonAuthRoutes() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServletPath("/api/v1/students");

    assertTrue(filter.shouldNotFilter(request));
  }

  @Test
  @DisplayName("shouldNotFilter doit renvoyer false pour les routes /api/auth/*")
  void shouldNotFilter_authRoutes() {
    MockHttpServletRequest loginRequest = new MockHttpServletRequest();
    loginRequest.setServletPath("/api/auth/login");
    assertFalse(filter.shouldNotFilter(loginRequest));

    MockHttpServletRequest refreshRequest = new MockHttpServletRequest();
    refreshRequest.setServletPath("/api/auth/refresh");
    assertFalse(filter.shouldNotFilter(refreshRequest));

    MockHttpServletRequest logoutRequest = new MockHttpServletRequest();
    logoutRequest.setServletPath("/api/auth/logout");
    assertFalse(filter.shouldNotFilter(logoutRequest));
  }

  @Test
  @DisplayName("Les 10 premières requêtes sur /api/auth/login doivent passer avec succès")
  void shouldAllowUpToTenRequests() throws ServletException, IOException {
    for (int i = 1; i <= 10; i++) {
      MockHttpServletRequest request = new MockHttpServletRequest();
      request.setRemoteAddr("192.168.1.100");
      request.setServletPath("/api/auth/login");
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain filterChain = new MockFilterChain();

      filter.doFilterInternal(request, response, filterChain);

      assertEquals(HttpStatus.OK.value(), response.getStatus());
    }
  }

  @Test
  @DisplayName("La 11ème requête doit être bloquée avec le statut HTTP 429 Too Many Requests")
  void shouldBlockEleventhRequestWith429() throws ServletException, IOException {
    String clientIp = "192.168.1.200";

    for (int i = 1; i <= 10; i++) {
      MockHttpServletRequest req = new MockHttpServletRequest();
      req.setRemoteAddr(clientIp);
      req.setServletPath("/api/auth/login");
      MockHttpServletResponse resp = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();
      filter.doFilterInternal(req, resp, chain);
    }

    // 11ème requête
    MockHttpServletRequest blockedReq = new MockHttpServletRequest();
    blockedReq.setRemoteAddr(clientIp);
    blockedReq.setServletPath("/api/auth/login");
    MockHttpServletResponse blockedResp = new MockHttpServletResponse();
    MockFilterChain blockedChain = new MockFilterChain();

    filter.doFilterInternal(blockedReq, blockedResp, blockedChain);

    assertEquals(HttpStatus.TOO_MANY_REQUESTS.value(), blockedResp.getStatus());
    assertTrue(blockedResp.getContentType().startsWith(MediaType.APPLICATION_JSON_VALUE));
    String content = blockedResp.getContentAsString();
    assertTrue(content.contains("AUTH_RATE_LIMIT_EXCEEDED"));
    assertTrue(content.contains("Too many authentication attempts, please try again later"));
  }

  @Test
  @DisplayName("Les limites doivent être isolées par adresse IP cliente")
  void shouldIsolateLimitsByIp() throws ServletException, IOException {
    // Épuiser le quota pour l'IP 1
    for (int i = 1; i <= 10; i++) {
      MockHttpServletRequest req = new MockHttpServletRequest();
      req.setRemoteAddr("10.0.0.1");
      req.setServletPath("/api/auth/login");
      filter.doFilterInternal(req, new MockHttpServletResponse(), new MockFilterChain());
    }

    // L'IP 2 doit pouvoir faire une requête sans être bloquée
    MockHttpServletRequest reqIp2 = new MockHttpServletRequest();
    reqIp2.setRemoteAddr("10.0.0.2");
    reqIp2.setServletPath("/api/auth/login");
    MockHttpServletResponse respIp2 = new MockHttpServletResponse();
    MockFilterChain chainIp2 = new MockFilterChain();

    filter.doFilterInternal(reqIp2, respIp2, chainIp2);

    assertEquals(HttpStatus.OK.value(), respIp2.getStatus());
  }
}
