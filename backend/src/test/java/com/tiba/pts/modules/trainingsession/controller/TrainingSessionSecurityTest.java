package com.tiba.pts.modules.trainingsession.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionResponse;
import com.tiba.pts.modules.trainingsession.service.*;
import com.tiba.pts.modules.user.domain.entity.User;
import com.tiba.pts.modules.user.domain.enums.Role;
import com.tiba.pts.modules.user.domain.enums.UserStatus;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.MethodValidationPostProcessor;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitWebConfig(classes = TrainingSessionSecurityTest.TestConfig.class)
class TrainingSessionSecurityTest {

  @Autowired private WebApplicationContext context;
  @Autowired private PromotionService promotionService;
  @Autowired private AccreditedPromotionService accreditedService;
  @Autowired private AcceleratedPromotionService acceleratedService;
  @Autowired private ContinuousPromotionService continuousService;
  @Autowired private PromotionSubjectService promotionSubjectService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    reset(
        promotionService,
        accreditedService,
        acceleratedService,
        continuousService,
        promotionSubjectService);
    this.mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
  }

  private static User buildUser(Role role) {
    return User.builder()
        .id((long) role.ordinal() + 1)
        .username(role.name().toLowerCase())
        .password("encoded")
        .role(role)
        .status(UserStatus.ACTIVE)
        .forcePasswordChange(false)
        .build();
  }

  private List<RequestBuilder> adminEndpoints(User actor) {
    return List.of(
        get("/api/v1/promotions/statistics").with(user(actor)),
        get("/api/v1/promotions/accredited").with(user(actor)),
        get("/api/v1/promotions/accelerated").with(user(actor)),
        get("/api/v1/promotions/continuous").with(user(actor)),
        get("/api/v1/promotion-subjects/promotion/1").with(user(actor)),
        delete("/api/v1/promotion-subjects/1").with(user(actor)));
  }

  @Test
  void unauthenticatedRequests_shouldReturn401() throws Exception {
    mockMvc.perform(get("/api/v1/promotions/accredited")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/promotions/accelerated")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/promotions/continuous")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/promotion-subjects/promotion/1")).andExpect(status().isUnauthorized());
  }

  @Test
  void nonAdminRoles_shouldReturn403WithoutCallingServices() throws Exception {
    for (Role role : List.of(Role.ROLE_TEACHER, Role.ROLE_STUDENT, Role.ROLE_PARENT)) {
      User nonAdmin = buildUser(role);
      for (RequestBuilder req : adminEndpoints(nonAdmin)) {
        mockMvc
            .perform(req)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
      }
    }

    verifyNoInteractions(
        promotionService,
        accreditedService,
        acceleratedService,
        continuousService,
        promotionSubjectService);
  }

  @Test
  void adminRole_shouldAccessEndpointsAndRespectLimitMaxValidation() throws Exception {
    User admin = buildUser(Role.ROLE_ADMIN);
    when(accreditedService.getAllPaged(any(Pageable.class)))
        .thenReturn(PageResponse.of(new PageImpl<AccreditedPromotionResponse>(List.of()), r -> r));

    mockMvc
        .perform(get("/api/v1/promotions/accredited").with(user(admin)))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/promotions/accredited/ongoing").param("limit", "101").with(user(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));

    mockMvc
        .perform(
            patch("/api/v1/promotions/accelerated/10/status")
                .param("status", "CANCELLED")
                .param("cancellationReason", "a".repeat(501))
                .with(user(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));

    verifyNoInteractions(acceleratedService);

    mockMvc
        .perform(
            patch("/api/v1/promotions/continuous/10/status")
                .param("status", "CANCELLED")
                .param("cancellationReason", "a".repeat(501))
                .with(user(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));

    verifyNoInteractions(continuousService);
  }

  @Configuration
  @EnableWebMvc
  @EnableWebSecurity
  @EnableMethodSecurity
  static class TestConfig implements WebMvcConfigurer {

    @Bean
    PromotionService promotionService() {
      return Mockito.mock(PromotionService.class);
    }

    @Bean
    AccreditedPromotionService accreditedPromotionService() {
      return Mockito.mock(AccreditedPromotionService.class);
    }

    @Bean
    AcceleratedPromotionService acceleratedPromotionService() {
      return Mockito.mock(AcceleratedPromotionService.class);
    }

    @Bean
    ContinuousPromotionService continuousPromotionService() {
      return Mockito.mock(ContinuousPromotionService.class);
    }

    @Bean
    PromotionSubjectService promotionSubjectService() {
      return Mockito.mock(PromotionSubjectService.class);
    }

    @Bean
    PromotionController promotionController(PromotionService promotionService) {
      return new PromotionController(promotionService);
    }

    @Bean
    AccreditedPromotionController accreditedPromotionController(
        AccreditedPromotionService service) {
      return new AccreditedPromotionController(service);
    }

    @Bean
    AcceleratedPromotionController acceleratedPromotionController(
        AcceleratedPromotionService service) {
      return new AcceleratedPromotionController(service);
    }

    @Bean
    ContinuousPromotionController continuousPromotionController(
        ContinuousPromotionService service) {
      return new ContinuousPromotionController(service);
    }

    @Bean
    PromotionSubjectController promotionSubjectController(PromotionSubjectService service) {
      return new PromotionSubjectController(service);
    }

    @Bean
    GlobalExceptionHandler globalExceptionHandler() {
      return new GlobalExceptionHandler();
    }

    @Bean
    MethodValidationPostProcessor methodValidationPostProcessor() {
      return new MethodValidationPostProcessor();
    }

    @Bean
    ObjectMapper objectMapper() {
      return new ObjectMapper();
    }

    @Bean
    SecurityFilterChain testSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper)
        throws Exception {
      return http.csrf(AbstractHttpConfigurer::disable)
          .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
          .exceptionHandling(
              ex ->
                  ex.authenticationEntryPoint(
                      (request, response, authException) -> {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                        objectMapper.writeValue(
                            response.getOutputStream(),
                            ApiResponse.error("Authentication required", "AUTH_UNAUTHORIZED"));
                      }))
          .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
          .build();
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
      resolvers.add(new PageableHandlerMethodArgumentResolver());
    }
  }
}
