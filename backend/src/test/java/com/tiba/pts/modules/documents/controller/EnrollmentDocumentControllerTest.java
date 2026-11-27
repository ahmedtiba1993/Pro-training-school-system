package com.tiba.pts.modules.documents.controller;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.GlobalExceptionHandler;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.documents.dto.request.EnrollmentDocumentRequest;
import com.tiba.pts.modules.documents.service.EnrollmentDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class EnrollmentDocumentControllerTest {

  private MockMvc mockMvc;

  @Mock private EnrollmentDocumentService documentService;

  @InjectMocks private EnrollmentDocumentController documentController;

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(documentController)
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
  }

  @Test
  void createDocument_whenValid_shouldReturn201() throws Exception {
    when(documentService.addDocument(any(EnrollmentDocumentRequest.class))).thenReturn(10L);

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1, 2],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_CREATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(10));

    verify(documentService).addDocument(any(EnrollmentDocumentRequest.class));
  }

  @Test
  void createDocument_whenLevelIdsContainsOnlyNull_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [null],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_LEVEL_ID_REQUIRED")));

    verify(documentService, never()).addDocument(any());
  }

  @Test
  void createDocument_whenLevelIdsContainsValidIdAndNull_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1, null],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_LEVEL_ID_REQUIRED")));

    verify(documentService, never()).addDocument(any());
  }

  @Test
  void createDocument_whenLevelIdsEmpty_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_LEVEL_IDS_REQUIRED")));

    verify(documentService, never()).addDocument(any());
  }

  @Test
  void createDocument_whenCodeAlreadyExists_shouldReturn409() throws Exception {
    when(documentService.addDocument(any(EnrollmentDocumentRequest.class)))
        .thenThrow(
            new EntityAlreadyExistsException("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(
            jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS"))
        .andExpect(jsonPath("$.errorCode").value("ENTITY_ALREADY_EXISTS"));
  }

  @Test
  void updateDocument_whenValid_shouldReturn200() throws Exception {
    when(documentService.update(eq(10L), any(EnrollmentDocumentRequest.class)))
        .thenReturn(10L);

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 2,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.success").value(true))
        .andExpect(
            jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_UPDATED_SUCCESSFULLY"))
        .andExpect(jsonPath("$.data").value(10));

    verify(documentService).update(eq(10L), any(EnrollmentDocumentRequest.class));
  }

  @Test
  void updateDocument_whenLevelIdsContainsOnlyNull_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [null],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_LEVEL_ID_REQUIRED")));

    verify(documentService, never()).update(any(), any());
  }

  @Test
  void updateDocument_whenLevelIdsContainsValidIdAndNull_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1, null],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_LEVEL_ID_REQUIRED")));

    verify(documentService, never()).update(any(), any());
  }

  @Test
  void updateDocument_whenNotFound_shouldReturn404() throws Exception {
    when(documentService.update(eq(999L), any(EnrollmentDocumentRequest.class)))
        .thenThrow(new ResourceNotFoundException("DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 999L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_NOT_FOUND"))
        .andExpect(jsonPath("$.errorCode").value("ERR_NOT_FOUND"));
  }

  @Test
  void createDocument_whenLevelNotActive_shouldReturn409() throws Exception {
    when(documentService.addDocument(any(EnrollmentDocumentRequest.class)))
        .thenThrow(new BusinessValidationException("DOCUMENTS_LEVEL_NOT_ACTIVE"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [2],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.message").value("DOCUMENTS_LEVEL_NOT_ACTIVE"))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));
  }

  @Test
  void updateDocument_whenLevelNotActive_shouldReturn409() throws Exception {
    when(documentService.update(eq(10L), any(EnrollmentDocumentRequest.class)))
        .thenThrow(new BusinessValidationException("DOCUMENTS_LEVEL_NOT_ACTIVE"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [2],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.message").value("DOCUMENTS_LEVEL_NOT_ACTIVE"))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));
  }

  @Test
  void updateDocument_whenCodeImmutableViolation_shouldReturn409() throws Exception {
    when(documentService.update(eq(10L), any(EnrollmentDocumentRequest.class)))
        .thenThrow(
            new BusinessValidationException("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "OTHER_CODE",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE"))
        .andExpect(jsonPath("$.errorCode").value("ERR_VALIDATION"));
  }

  @Test
  void createDocument_whenQuantityExceeds20_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 21,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_QUANTITY_MAX_EXCEEDED")));

    verify(documentService, never()).addDocument(any());
  }

  @Test
  void updateDocument_whenQuantityExceeds20_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 21,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_QUANTITY_MAX_EXCEEDED")));

    verify(documentService, never()).update(any(), any());
  }

  @Test
  void createDocument_whenCodeHasOnlyUnderscores_shouldReturn400() throws Exception {
    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "___",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.errors[*].message", hasItem("DOCUMENTS_CODE_INVALID_FORMAT")));

    verify(documentService, never()).addDocument(any());
  }

  @Test
  void createDocument_whenLabelArAlreadyExists_shouldReturn409() throws Exception {
    when(documentService.addDocument(any(EnrollmentDocumentRequest.class)))
        .thenThrow(
            new EntityAlreadyExistsException(
                "DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            post("/api/v1/enrollment-documents")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(
            jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS"))
        .andExpect(jsonPath("$.errorCode").value("ENTITY_ALREADY_EXISTS"));
  }

  @Test
  void updateDocument_whenLabelArAlreadyExists_shouldReturn409() throws Exception {
    when(documentService.update(eq(10L), any(EnrollmentDocumentRequest.class)))
        .thenThrow(
            new EntityAlreadyExistsException(
                "DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS"));

    String payload =
        """
        {
          "label": "Acte de naissance",
          "labelAr": "شهادة الميلاد",
          "code": "ACT_NAIS",
          "quantity": 1,
          "nature": "ORIGINAL",
          "condition": "ALL_REGISTRATIONS",
          "levelIds": [1],
          "mandatory": true
        }
        """;

    mockMvc
        .perform(
            put("/api/v1/enrollment-documents/{id}", 10L)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.success").value(false))
        .andExpect(
            jsonPath("$.message").value("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS"))
        .andExpect(jsonPath("$.errorCode").value("ENTITY_ALREADY_EXISTS"));
  }
}
