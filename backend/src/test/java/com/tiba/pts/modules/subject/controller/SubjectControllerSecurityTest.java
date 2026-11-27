package com.tiba.pts.modules.subject.controller;

import com.tiba.pts.core.dto.ApiResponse;
import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.response.SubjectResponse;
import com.tiba.pts.modules.subject.service.SubjectService;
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
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(classes = SubjectControllerSecurityTest.TestConfig.class)
class SubjectControllerSecurityTest {

  private static final String VALID_SUBJECT_PAYLOAD =
      """
      {
        "code": "INFO_ALGO",
        "name": "Algorithmique",
        "theoryHours": 2,
        "practicalHours": 2,
        "defaultCoefficient": 1.5,
        "trainingId": 10
      }
      """;

  private static final String VALID_SUBJECT_UPDATE_PAYLOAD =
      """
      {
        "name": "Algorithmique",
        "theoryHours": 2,
        "practicalHours": 2,
        "defaultCoefficient": 1.5
      }
      """;

  @Autowired private WebApplicationContext context;
  @Autowired private SubjectService subjectService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    reset(subjectService);
    this.mockMvc =
        MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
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

  private static Resource samplePdfResource() {
    return new ByteArrayResource("%PDF-1.4".getBytes(StandardCharsets.UTF_8)) {
      @Override
      public String getFilename() {
        return "INFO_ALGO.pdf";
      }
    };
  }

  private static List<RequestBuilder> adminOnlyRequestsFor(User caller) {
    MockMultipartFile pdfFile =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    return List.of(
        post("/api/v1/subjects")
            .contentType(MediaType.APPLICATION_JSON)
            .content(VALID_SUBJECT_PAYLOAD)
            .with(user(caller)),
        get("/api/v1/subjects").with(user(caller)),
        get("/api/v1/subjects/all").with(user(caller)),
        get("/api/v1/subjects/{id}", 1L).with(user(caller)),
        put("/api/v1/subjects/{id}", 1L)
            .contentType(MediaType.APPLICATION_JSON)
            .content(VALID_SUBJECT_UPDATE_PAYLOAD)
            .with(user(caller)),
        patch("/api/v1/subjects/{id}/status", 1L)
            .param("newStatus", "ACTIVE")
            .with(user(caller)),
        delete("/api/v1/subjects/{id}", 1L).with(user(caller)),
        multipart("/api/v1/subjects/{id}/pdf", 1L).file(pdfFile).with(user(caller)),
        get("/api/v1/subjects/{id}/pdf", 1L).with(user(caller)),
        get("/api/v1/subjects/promotion/{promotionId}/catalog-subjects", 5L).with(user(caller)));
  }

  @Test
  void getSubjectPdf_whenUnauthenticated_shouldReturn401() throws Exception {
    mockMvc
        .perform(get("/api/v1/subjects/{id}/pdf", 1L))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("AUTH_UNAUTHORIZED"));

    verifyNoInteractions(subjectService);
  }

  @Test
  void getSubjectPdf_whenAdmin_shouldPassMethodSecurityAndReturn200() throws Exception {
    byte[] pdfBytes = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    User admin = buildUser(Role.ROLE_ADMIN);
    when(subjectService.getSubjectPdf(1L)).thenReturn(samplePdfResource());

    mockMvc
        .perform(get("/api/v1/subjects/{id}/pdf", 1L).with(user(admin)))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_PDF))
        .andExpect(
            header()
                .string(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.inline()
                        .filename("INFO_ALGO.pdf", StandardCharsets.UTF_8)
                        .build()
                        .toString()))
        .andExpect(content().bytes(pdfBytes));

    verify(subjectService).getSubjectPdf(1L);
  }

  @Test
  void adminOnlyEndpoints_whenAdmin_shouldPassPreAuthorizeEvaluation() throws Exception {
    User admin = buildUser(Role.ROLE_ADMIN);
    when(subjectService.createSubject(any())).thenReturn(1L);
    when(subjectService.getAllSubjectsPaged(any(), any(), any(), any()))
        .thenReturn(new PageResponse<>(List.of(), 0, 10, 0L, 0, true));
    when(subjectService.getAllSubjects()).thenReturn(List.of());
    when(subjectService.getSubjectById(1L)).thenReturn(new SubjectResponse());
    when(subjectService.updateSubject(eq(1L), any())).thenReturn(1L);
    when(subjectService.uploadPdf(eq(1L), any())).thenReturn(1L);
    when(subjectService.getCatalogSubjectsByPromotion(5L)).thenReturn(List.of());

    MockMultipartFile pdfFile =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    mockMvc
        .perform(
            post("/api/v1/subjects")
                .with(user(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_SUBJECT_PAYLOAD))
        .andExpect(status().isCreated());
    mockMvc.perform(get("/api/v1/subjects").with(user(admin))).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/subjects/all").with(user(admin))).andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/subjects/{id}", 1L).with(user(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .with(user(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_SUBJECT_UPDATE_PAYLOAD))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            patch("/api/v1/subjects/{id}/status", 1L)
                .with(user(admin))
                .param("newStatus", SubjectStatus.ACTIVE.name()))
        .andExpect(status().isOk());
    mockMvc
        .perform(delete("/api/v1/subjects/{id}", 1L).with(user(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(pdfFile).with(user(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/api/v1/subjects/promotion/{promotionId}/catalog-subjects", 5L).with(user(admin)))
        .andExpect(status().isOk());
  }

  @Test
  void adminOnlyEndpoints_whenTeacherStudentOrParent_shouldReturn403WithoutCallingService()
      throws Exception {
    for (Role role : List.of(Role.ROLE_TEACHER, Role.ROLE_STUDENT, Role.ROLE_PARENT)) {
      User nonAdmin = buildUser(role);
      for (RequestBuilder request : adminOnlyRequestsFor(nonAdmin)) {
        mockMvc
            .perform(request)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
      }
    }

    verifyNoInteractions(subjectService);
  }

  @Configuration
  @EnableWebMvc
  @EnableWebSecurity
  @EnableMethodSecurity
  static class TestConfig implements WebMvcConfigurer {

    @Bean
    SubjectService subjectService() {
      return Mockito.mock(SubjectService.class);
    }

    @Bean
    SubjectController subjectController(SubjectService subjectService) {
      return new SubjectController(subjectService);
    }

    @Bean
    GlobalExceptionHandler globalExceptionHandler() {
      return new GlobalExceptionHandler();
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
                            ApiResponse.error(
                                "Full authentication is required to access this resource",
                                "AUTH_UNAUTHORIZED"));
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
