package com.tiba.pts.core.security.filter;

import com.tiba.pts.core.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
public class AuthRateLimitFilter extends OncePerRequestFilter {

  private static final int MAX_REQUESTS_PER_MINUTE = 10;
  private static final long WINDOW_SECONDS = 60L;

  private final ObjectMapper objectMapper;
  private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getServletPath();
    return !path.startsWith("/api/auth/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String clientKey = request.getRemoteAddr() + ":" + request.getServletPath();
    long now = Instant.now().getEpochSecond();

    WindowCounter counter =
        counters.compute(
            clientKey,
            (key, existing) -> {
              if (existing == null || now - existing.windowStart >= WINDOW_SECONDS) {
                return new WindowCounter(now, new AtomicInteger(1));
              }
              existing.count.incrementAndGet();
              return existing;
            });

    if (counter.count.get() > MAX_REQUESTS_PER_MINUTE) {
      response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      objectMapper.writeValue(
          response.getOutputStream(),
          ApiResponse.error("Too many authentication attempts, please try again later", "AUTH_RATE_LIMIT_EXCEEDED"));
      return;
    }

    filterChain.doFilter(request, response);
  }

  private record WindowCounter(long windowStart, AtomicInteger count) {}
}
