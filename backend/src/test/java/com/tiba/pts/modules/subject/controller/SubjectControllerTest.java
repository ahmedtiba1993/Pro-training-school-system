package com.tiba.pts.modules.subject.controller;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.response.SubjectResponse;
import com.tiba.pts.modules.subject.dto.response.SubjectShortResponse;
import com.tiba.pts.modules.subject.service.SubjectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class SubjectControllerTest {

  private MockMvc mockMvc;

  @Mock private SubjectService subjectService;

  @InjectMocks private SubjectController subjectController;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(subjectController)
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();
  }

  @Test
  void uploadSubjectPdf_whenValid_shouldReturn200() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    when(subjectService.uploadPdf(eq(1L), any())).thenReturn(1L);

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(file))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_PDF_UPLOADED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(1));
  }

  @Test
  void uploadSubjectPdf_whenInvalidPdfFormat_shouldReturn409() throws Exception {
    MockMultipartFile spoofed =
        new MockMultipartFile(
            "file",
            "xss.html",
            "application/pdf",
            "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));

    when(subjectService.uploadPdf(eq(1L), any()))
        .thenThrow(new BusinessValidationException("SUBJECT_PDF_INVALID_FORMAT"));

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(spoofed))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_PDF_INVALID_FORMAT"));
  }

  @Test
  void uploadSubjectPdf_whenSubjectNotFound_shouldReturn404() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    when(subjectService.uploadPdf(eq(999L), any()))
        .thenThrow(new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 999L).file(file))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("SUBJECT_NOT_FOUND"));
  }

  @Test
  void uploadSubjectPdf_whenAccessDenied_shouldReturn403() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    when(subjectService.uploadPdf(eq(1L), any()))
        .thenThrow(new AccessDeniedException("Access is denied"));

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(file))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
  }

  @Test
  void getSubjectPdf_whenFound_shouldReturnPdfResource() throws Exception {
    byte[] pdfBytes = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    Resource resource =
        new ByteArrayResource(pdfBytes) {
          @Override
          public String getFilename() {
            return "INFO_ALGO.pdf";
          }
        };

    when(subjectService.getSubjectPdf(1L)).thenReturn(resource);

    mockMvc
        .perform(get("/api/v1/subjects/{id}/pdf", 1L))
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
  }

  @Test
  void getSubjectPdf_whenResourceFilenameIsNull_shouldFallbackToDefaultFilename() throws Exception {
    byte[] pdfBytes = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    Resource resource = new ByteArrayResource(pdfBytes);

    when(subjectService.getSubjectPdf(1L)).thenReturn(resource);

    mockMvc
        .perform(get("/api/v1/subjects/{id}/pdf", 1L))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_PDF))
        .andExpect(
            header()
                .string(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.inline()
                        .filename("syllabus.pdf", StandardCharsets.UTF_8)
                        .build()
                        .toString()))
        .andExpect(content().bytes(pdfBytes));
  }

  @Test
  void getSubjectPdf_whenPdfNotFound_shouldReturn404() throws Exception {
    when(subjectService.getSubjectPdf(1L))
        .thenThrow(new ResourceNotFoundException("SUBJECT_PDF_NOT_FOUND"));

    mockMvc
        .perform(get("/api/v1/subjects/{id}/pdf", 1L))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("SUBJECT_PDF_NOT_FOUND"));
  }

  @Test
  void getAllSubjects_whenValid_shouldReturn200WithPageResponse() throws Exception {
    SubjectResponse item = new SubjectResponse();
    item.setId(1L);
    item.setCode("INFO_ALGO");
    item.setName("Algorithmique");
    item.setTrainingId(10L);
    item.setTrainingLabel("L1 Génie Logiciel");

    PageResponse<SubjectResponse> pageResponse =
        new PageResponse<>(List.of(item), 0, 5, 1L, 1, true);

    when(subjectService.getAllSubjectsPaged(eq("Algo"), eq(1L), eq(10L), any(Pageable.class)))
        .thenReturn(pageResponse);

    mockMvc
        .perform(
            get("/api/v1/subjects")
                .param("search", "Algo")
                .param("levelId", "1")
                .param("trainingId", "10")
                .param("page", "0")
                .param("size", "5"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_PAGED_RETRIEVED"))
        .andExpect(jsonPath("$.data.content[0].code").value("INFO_ALGO"))
        .andExpect(jsonPath("$.data.totalElements").value(1))
        .andExpect(jsonPath("$.data.pageSize").value(5));
  }

  @Test
  void getAllSubjects_whenAccessDenied_shouldReturn403() throws Exception {
    when(subjectService.getAllSubjectsPaged(any(), any(), any(), any(Pageable.class)))
        .thenThrow(new AccessDeniedException("Access is denied"));

    mockMvc
        .perform(get("/api/v1/subjects"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_ACCESS_DENIED"));
  }

  @Test
  void getAllSubjectsLookup_whenValid_shouldReturn200WithList() throws Exception {
    SubjectResponse item = new SubjectResponse();
    item.setId(1L);
    item.setCode("INFO_ALGO");
    item.setName("Algorithmique");

    when(subjectService.getAllSubjects()).thenReturn(List.of(item));

    mockMvc
        .perform(get("/api/v1/subjects/all"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_LIST_RETRIEVED"))
        .andExpect(jsonPath("$.data[0].code").value("INFO_ALGO"));
  }

  @Test
  void createSubject_whenDefaultCoefficientIsNull_shouldReturn400ValidationError()
      throws Exception {
    String payload =
        """
        {
          "code": "INFO_ARCH",
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "trainingId": 10
        }
        """;

    mockMvc
        .perform(post("/api/v1/subjects").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[0].field").value("defaultCoefficient"))
        .andExpect(jsonPath("$.errors[0].message").value("SUBJECT_DEFAULT_COEFFICIENT_REQUIRED"));

    verify(subjectService, never()).createSubject(any());
  }

  @Test
  void createSubject_whenDefaultCoefficientIsZeroOrNegative_shouldReturn400ValidationError()
      throws Exception {
    for (String invalidCoefficient : List.of("0", "-5.0")) {
      String payload =
          """
          {
            "code": "INFO_ARCH",
            "name": "Architecture",
            "theoryHours": 2,
            "practicalHours": 2,
            "defaultCoefficient": %s,
            "trainingId": 10
          }
          """
              .formatted(invalidCoefficient);

      mockMvc
          .perform(
              post("/api/v1/subjects").contentType(MediaType.APPLICATION_JSON).content(payload))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.success").value(false))
          .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
          .andExpect(jsonPath("$.errors[0].field").value("defaultCoefficient"))
          .andExpect(
              jsonPath("$.errors[0].message").value("SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW"));
    }

    verify(subjectService, never()).createSubject(any());
  }

  @Test
  void updateSubject_whenDefaultCoefficientIsNegative_shouldReturn400ValidationError()
      throws Exception {
    String payload =
        """
        {
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": -5.0
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[0].field").value("defaultCoefficient"))
        .andExpect(
            jsonPath("$.errors[0].message").value("SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW"));

    verify(subjectService, never()).updateSubject(any(), any());
  }

  @Test
  void updateSubject_whenValid_shouldReturn200() throws Exception {
    String payload =
        """
        {
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": 1.5
        }
        """;

    when(subjectService.updateSubject(eq(1L), any())).thenReturn(1L);

    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_UPDATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(1));
  }

  @Test
  void updateSubject_whenTotalHoursIsZero_shouldReturn400ValidationError() throws Exception {
    String payload =
        """
        {
          "name": "Architecture",
          "theoryHours": 0,
          "practicalHours": 0,
          "defaultCoefficient": 1.5
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(
            jsonPath("$.errors[0].message").value("SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO"));

    verify(subjectService, never()).updateSubject(any(), any());
  }

  @Test
  void createSubject_whenValid_shouldReturn201() throws Exception {
    String payload =
        """
        {
          "code": "INFO_ARCH",
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": 1.5,
          "trainingId": 10
        }
        """;

    when(subjectService.createSubject(any())).thenReturn(42L);

    mockMvc
        .perform(post("/api/v1/subjects").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_CREATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(42));
  }

  @Test
  void getCatalogSubjectsByPromotionId_whenFound_shouldReturn200() throws Exception {
    SubjectShortResponse item =
        new SubjectShortResponse(1L, "Algorithmique", new BigDecimal("2.0"), 2, 2);
    when(subjectService.getCatalogSubjectsByPromotion(5L)).thenReturn(List.of(item));

    mockMvc
        .perform(get("/api/v1/subjects/promotion/{promotionId}/catalog-subjects", 5L))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_CATALOG_RETRIEVED"))
        .andExpect(jsonPath("$.data[0].id").value(1))
        .andExpect(jsonPath("$.data[0].name").value("Algorithmique"))
        .andExpect(jsonPath("$.data[0].defaultCoefficient").value(2.0))
        .andExpect(jsonPath("$.data[0].theoryHours").value(2))
        .andExpect(jsonPath("$.data[0].practicalHours").value(2));
  }

  @Test
  void getCatalogSubjectsByPromotionId_whenPromotionNotFound_shouldReturn404() throws Exception {
    when(subjectService.getCatalogSubjectsByPromotion(999L))
        .thenThrow(new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    mockMvc
        .perform(get("/api/v1/subjects/promotion/{promotionId}/catalog-subjects", 999L))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("PROMOTION_NOT_FOUND"));
  }

  @Test
  void updateSubject_whenArchived_shouldReturn409() throws Exception {
    String payload =
        """
        {
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": 1.5
        }
        """;

    when(subjectService.updateSubject(eq(1L), any()))
        .thenThrow(new BusinessValidationException("SUBJECT_CANNOT_MODIFY_ARCHIVED"));

    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_CANNOT_MODIFY_ARCHIVED"));
  }

  @Test
  void updateSubject_whenTrainingStatusNotAllowed_shouldReturn409() throws Exception {
    String payload =
        """
        {
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": 1.5
        }
        """;

    when(subjectService.updateSubject(eq(1L), any()))
        .thenThrow(new BusinessValidationException("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));

    mockMvc
        .perform(
            put("/api/v1/subjects/{id}", 1L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));
  }

  @Test
  void uploadSubjectPdf_whenArchived_shouldReturn409() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    when(subjectService.uploadPdf(eq(1L), any()))
        .thenThrow(new BusinessValidationException("SUBJECT_CANNOT_UPLOAD_PDF_ARCHIVED"));

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(file))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_CANNOT_UPLOAD_PDF_ARCHIVED"));
  }

  @Test
  void uploadSubjectPdf_whenTrainingStatusNotAllowed_shouldReturn409() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    when(subjectService.uploadPdf(eq(1L), any()))
        .thenThrow(new BusinessValidationException("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));

    mockMvc
        .perform(multipart("/api/v1/subjects/{id}/pdf", 1L).file(file))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));
  }

  @Test
  void changeSubjectStatus_whenInvalidTransition_shouldReturn409() throws Exception {
    doThrow(new BusinessValidationException("SUBJECT_ARCHIVED_STATUS_IMMUTABLE"))
        .when(subjectService)
        .changeStatus(1L, SubjectStatus.ACTIVE);

    mockMvc
        .perform(patch("/api/v1/subjects/{id}/status", 1L).param("newStatus", "ACTIVE"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_ARCHIVED_STATUS_IMMUTABLE"));
  }

  @Test
  void changeSubjectStatus_whenTrainingStatusNotAllowed_shouldReturn409() throws Exception {
    doThrow(new BusinessValidationException("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"))
        .when(subjectService)
        .changeStatus(1L, SubjectStatus.ACTIVE);

    mockMvc
        .perform(patch("/api/v1/subjects/{id}/status", 1L).param("newStatus", "ACTIVE"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));
  }

  @Test
  void deleteSubject_whenDraft_shouldReturn200() throws Exception {
    mockMvc
        .perform(delete("/api/v1/subjects/{id}", 1L))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("SUBJECT_DELETED_SUCCESSFULLY"));

    verify(subjectService).deleteSubject(1L);
  }

  @Test
  void deleteSubject_whenNotDraft_shouldReturn409() throws Exception {
    doThrow(new BusinessValidationException("SUBJECT_ONLY_DRAFT_CAN_BE_DELETED"))
        .when(subjectService)
        .deleteSubject(1L);

    mockMvc
        .perform(delete("/api/v1/subjects/{id}", 1L))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_ONLY_DRAFT_CAN_BE_DELETED"));
  }

  @Test
  void deleteSubject_whenNotFound_shouldReturn404() throws Exception {
    doThrow(new ResourceNotFoundException("SUBJECT_NOT_FOUND"))
        .when(subjectService)
        .deleteSubject(999L);

    mockMvc
        .perform(delete("/api/v1/subjects/{id}", 999L))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("SUBJECT_NOT_FOUND"));
  }

  @Test
  void createSubject_whenTotalHoursIsZero_shouldReturn400ValidationError() throws Exception {
    String payload =
        """
        {
          "code": "INFO_ZERO",
          "name": "Architecture",
          "theoryHours": 0,
          "practicalHours": 0,
          "defaultCoefficient": 1.5,
          "trainingId": 10
        }
        """;

    mockMvc
        .perform(post("/api/v1/subjects").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[0].message").value("SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO"));

    verify(subjectService, never()).createSubject(any());
  }

  @Test
  void createSubject_whenTrainingStatusNotAllowed_shouldReturn409() throws Exception {
    String payload =
        """
        {
          "code": "INFO_ARCH",
          "name": "Architecture",
          "theoryHours": 2,
          "practicalHours": 2,
          "defaultCoefficient": 1.5,
          "trainingId": 10
        }
        """;

    when(subjectService.createSubject(any()))
        .thenThrow(new BusinessValidationException("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));

    mockMvc
        .perform(post("/api/v1/subjects").contentType(MediaType.APPLICATION_JSON).content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"))
        .andExpect(jsonPath("$.message").value("SUBJECT_TRAINING_STATUS_NOT_ALLOWED"));
  }
}
