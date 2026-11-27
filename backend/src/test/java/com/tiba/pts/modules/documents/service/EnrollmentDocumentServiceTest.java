package com.tiba.pts.modules.documents.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.core.service.PdfGeneratorService;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.classmanagement.repository.ClassGroupRepository;
import com.tiba.pts.modules.documents.domain.entity.EnrollmentDocument;
import com.tiba.pts.modules.documents.domain.enums.DocumentCondition;
import com.tiba.pts.modules.documents.domain.enums.DocumentNature;
import com.tiba.pts.modules.documents.dto.request.EnrollmentDocumentRequest;
import com.tiba.pts.modules.documents.dto.response.EnrollmentDocumentResponse;
import com.tiba.pts.modules.documents.mapper.EnrollmentDocumentMapper;
import com.tiba.pts.modules.documents.repository.EnrollmentDocumentRepository;
import com.tiba.pts.modules.specialty.domain.entity.Level;
import com.tiba.pts.modules.specialty.repository.LevelRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnrollmentDocumentServiceTest {

  @Mock private EnrollmentDocumentRepository documentRepository;
  @Mock private EnrollmentDocumentMapper mapper;
  @Mock private LevelRepository levelRepository;
  @Mock private PdfGeneratorService pdfGeneratorService;
  @Mock private AcademicYearRepository academicYearRepository;
  @Mock private ClassGroupRepository classGroupRepository;

  @InjectMocks private EnrollmentDocumentService service;

  @Test
  void addDocument_success_shouldResolveLevelsAndSave() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument mapped = new EnrollmentDocument();
    EnrollmentDocument saved = new EnrollmentDocument();
    saved.setId(42L);

    Level level = new Level();
    level.setId(1L);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(false);
    when(mapper.toEntity(request)).thenReturn(mapped);
    when(levelRepository.findAllById(Set.of(1L))).thenReturn(List.of(level));
    when(documentRepository.save(mapped)).thenReturn(saved);

    Long resultId = service.addDocument(request);

    assertEquals(42L, resultId);
    assertEquals(Set.of(level), mapped.getLevels());
    verify(levelRepository).findAllById(Set.of(1L));
    verify(documentRepository).save(mapped);
  }

  @Test
  void addDocument_whenLevelIdsContainsNull_shouldThrowBusinessValidationExceptionWithoutQueryingRepo() {
    Set<Long> levelIdsWithNull = Collections.singleton(null);
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            levelIdsWithNull,
            true);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(false);
    when(mapper.toEntity(request)).thenReturn(new EnrollmentDocument());

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_LEVEL_ID_REQUIRED", ex.getMessage());
    verify(levelRepository, never()).findAllById(any());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_whenLevelIdsContainsNull_shouldThrowBusinessValidationExceptionWithoutQueryingRepo() {
    Set<Long> levelIdsWithNull = new HashSet<>(Arrays.asList(1L, null));
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            levelIdsWithNull,
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.update(10L, request));

    assertEquals("DOCUMENTS_LEVEL_ID_REQUIRED", ex.getMessage());
    verify(levelRepository, never()).findAllById(any());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void addDocument_whenLevelNotFound_shouldThrowResourceNotFoundException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L, 99L),
            true);

    Level level = new Level();
    level.setId(1L);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(false);
    when(mapper.toEntity(request)).thenReturn(new EnrollmentDocument());
    when(levelRepository.findAllById(Set.of(1L, 99L))).thenReturn(List.of(level));

    ResourceNotFoundException ex =
        assertThrows(ResourceNotFoundException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_LEVEL_NOT_FOUND", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void addDocument_whenLevelIsInactive_shouldThrowBusinessValidationException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L, 2L),
            true);

    Level activeLevel = new Level();
    activeLevel.setId(1L);
    activeLevel.setIsActive(true);

    Level inactiveLevel = new Level();
    inactiveLevel.setId(2L);
    inactiveLevel.setIsActive(false);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(false);
    when(mapper.toEntity(request)).thenReturn(new EnrollmentDocument());
    when(levelRepository.findAllById(Set.of(1L, 2L))).thenReturn(List.of(activeLevel, inactiveLevel));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_LEVEL_NOT_ACTIVE", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void addDocument_whenLevelIsActiveIsNull_shouldThrowBusinessValidationException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    Level levelWithNullStatus = new Level();
    levelWithNullStatus.setId(1L);
    levelWithNullStatus.setIsActive(null);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(false);
    when(mapper.toEntity(request)).thenReturn(new EnrollmentDocument());
    when(levelRepository.findAllById(Set.of(1L))).thenReturn(List.of(levelWithNullStatus));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_LEVEL_NOT_ACTIVE", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_success_shouldResolveActiveLevelsAndSave() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            2,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    Level activeLevel = new Level();
    activeLevel.setId(1L);
    activeLevel.setIsActive(true);

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));
    when(documentRepository.existsByLabelIgnoreCaseAndIdNot("Acte de naissance", 10L))
        .thenReturn(false);
    when(levelRepository.findAllById(Set.of(1L))).thenReturn(List.of(activeLevel));
    when(documentRepository.save(existing)).thenReturn(existing);

    Long resultId = service.update(10L, request);

    assertEquals(10L, resultId);
    assertEquals(Set.of(activeLevel), existing.getLevels());
    verify(documentRepository).existsByLabelIgnoreCaseAndIdNot("Acte de naissance", 10L);
    verify(documentRepository, never()).existsByLabelIgnoreCase(any());
    verify(documentRepository).save(existing);
  }

  @Test
  void update_whenCodeChanged_shouldThrowBusinessValidationException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "NEW_CODE",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.update(10L, request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_IMMUTABLE", ex.getMessage());
    verify(documentRepository, never()).existsByLabelIgnoreCaseAndIdNot(any(), any());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_whenLevelIsInactive_shouldThrowBusinessValidationException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(2L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    Level inactiveLevel = new Level();
    inactiveLevel.setId(2L);
    inactiveLevel.setIsActive(false);

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));
    when(levelRepository.findAllById(Set.of(2L))).thenReturn(List.of(inactiveLevel));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> service.update(10L, request));

    assertEquals("DOCUMENTS_LEVEL_NOT_ACTIVE", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void addDocument_whenLabelExists_shouldThrowEntityAlreadyExistsException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS", ex.getMessage());
  }

  @Test
  void addDocument_whenLabelArExists_shouldThrowEntityAlreadyExistsException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByLabelArIgnoreCase("شهادة الميلاد")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void addDocument_whenCodeExists_shouldThrowEntityAlreadyExistsException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Acte de naissance",
            "شهادة الميلاد",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    when(documentRepository.existsByLabelIgnoreCase("Acte de naissance")).thenReturn(false);
    when(documentRepository.existsByCodeIgnoreCase("ACT_NAIS")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> service.addDocument(request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_CODE_ALREADY_EXISTS", ex.getMessage());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_whenLabelAlreadyExistsForAnotherDocument_shouldThrowEntityAlreadyExistsException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Copie CIN",
            "نسخة البطاقة",
            "ACT_NAIS",
            1,
            DocumentNature.SIMPLE_COPY,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));
    when(documentRepository.existsByLabelIgnoreCaseAndIdNot("Copie CIN", 10L)).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> service.update(10L, request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_ALREADY_EXISTS", ex.getMessage());
    verify(documentRepository, never()).existsByLabelIgnoreCase(any());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_whenLabelArAlreadyExistsForAnotherDocument_shouldThrowEntityAlreadyExistsException() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Copie CIN",
            "نسخة البطاقة",
            "ACT_NAIS",
            1,
            DocumentNature.SIMPLE_COPY,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel("Acte de naissance");

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));
    when(documentRepository.existsByLabelIgnoreCaseAndIdNot("Copie CIN", 10L)).thenReturn(false);
    when(documentRepository.existsByLabelArIgnoreCaseAndIdNot("نسخة البطاقة", 10L))
        .thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(EntityAlreadyExistsException.class, () -> service.update(10L, request));

    assertEquals("DOCUMENTS_ENROLLMENT_DOCUMENT_LABEL_AR_ALREADY_EXISTS", ex.getMessage());
    verify(documentRepository, never()).existsByLabelArIgnoreCase(any());
    verify(documentRepository, never()).save(any());
  }

  @Test
  void update_whenExistingLabelIsNullAndNewLabelIsUnique_shouldUpdateWithoutNpe() {
    EnrollmentDocumentRequest request =
        new EnrollmentDocumentRequest(
            "Nouveau libellé",
            "تسمية جديدة",
            "ACT_NAIS",
            1,
            DocumentNature.ORIGINAL,
            DocumentCondition.ALL_REGISTRATIONS,
            Set.of(1L),
            true);

    EnrollmentDocument existing = new EnrollmentDocument();
    existing.setId(10L);
    existing.setCode("ACT_NAIS");
    existing.setLabel(null);

    Level activeLevel = new Level();
    activeLevel.setId(1L);
    activeLevel.setIsActive(true);

    when(documentRepository.findById(10L)).thenReturn(Optional.of(existing));
    when(documentRepository.existsByLabelIgnoreCaseAndIdNot("Nouveau libellé", 10L))
        .thenReturn(false);
    when(levelRepository.findAllById(Set.of(1L))).thenReturn(List.of(activeLevel));
    when(documentRepository.save(existing)).thenReturn(existing);

    Long resultId = service.update(10L, request);

    assertEquals(10L, resultId);
    verify(documentRepository).existsByLabelIgnoreCaseAndIdNot("Nouveau libellé", 10L);
    verify(documentRepository).save(existing);
  }

  @Test
  @SuppressWarnings("unchecked")
  void exportArabicEnrollmentForm_whenLevelIdProvided_shouldPassLevelLabelAndCodeToTemplate() {
    Level level = new Level();
    level.setId(3L);
    level.setCode("BTP");
    level.setLabel("Brevet de Technicien Professionnel");

    EnrollmentDocument doc = new EnrollmentDocument();
    doc.setId(1L);
    doc.setLabelAr("شهادة الميلاد");
    doc.setQuantity(2);

    EnrollmentDocumentResponse response =
        EnrollmentDocumentResponse.builder()
            .id(1L)
            .labelAr("شهادة الميلاد")
            .quantity(2)
            .build();

    AcademicYear year = new AcademicYear();
    year.setLabel("2025-2026");

    byte[] expectedPdf = new byte[] {37, 80, 68, 70};

    when(levelRepository.findById(3L)).thenReturn(Optional.of(level));
    when(documentRepository.findByLevelsIdAndIsActiveTrue(3L)).thenReturn(List.of(doc));
    when(mapper.toResponse(doc)).thenReturn(response);
    when(academicYearRepository.findByIsDefaultTrue()).thenReturn(Optional.of(year));
    when(pdfGeneratorService.generateArPdf(eq("enrollment-documents-ar"), any()))
        .thenReturn(expectedPdf);

    byte[] result = service.exportArabicEnrollmentForm(3L);

    assertArrayEquals(expectedPdf, result);

    ArgumentCaptor<Map<String, Object>> dataCaptor = ArgumentCaptor.forClass(Map.class);
    verify(pdfGeneratorService)
        .generateArPdf(eq("enrollment-documents-ar"), dataCaptor.capture());

    Map<String, Object> templateData = dataCaptor.getValue();
    assertEquals(List.of(response), templateData.get("documents"));
    assertEquals("2025-2026", templateData.get("academicYear"));
    assertEquals("Brevet de Technicien Professionnel", templateData.get("levelLabel"));
    assertEquals("BTP", templateData.get("levelCode"));
  }

  @Test
  void exportArabicEnrollmentForm_whenLevelNotFound_shouldThrowResourceNotFoundException() {
    when(levelRepository.findById(99L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class, () -> service.exportArabicEnrollmentForm(99L));

    assertEquals("DOCUMENTS_LEVEL_NOT_FOUND", ex.getMessage());
    verify(pdfGeneratorService, never()).generateArPdf(any(), any());
  }

  @Test
  @SuppressWarnings("unchecked")
  void exportArabicEnrollmentForm_whenLevelIdIsNull_shouldFetchAllActiveAndSetNullLevelMetadata() {
    EnrollmentDocument doc = new EnrollmentDocument();
    doc.setId(1L);

    EnrollmentDocumentResponse response =
        EnrollmentDocumentResponse.builder()
            .id(1L)
            .labelAr("نسخة من بطاقة التعريف")
            .quantity(1)
            .build();

    byte[] expectedPdf = new byte[] {37, 80, 68, 70};

    when(documentRepository.findAllActiveWithLevels()).thenReturn(List.of(doc));
    when(mapper.toResponse(doc)).thenReturn(response);
    when(academicYearRepository.findByIsDefaultTrue()).thenReturn(Optional.empty());
    when(pdfGeneratorService.generateArPdf(eq("enrollment-documents-ar"), any()))
        .thenReturn(expectedPdf);

    byte[] result = service.exportArabicEnrollmentForm(null);

    assertArrayEquals(expectedPdf, result);

    ArgumentCaptor<Map<String, Object>> dataCaptor = ArgumentCaptor.forClass(Map.class);
    verify(pdfGeneratorService)
        .generateArPdf(eq("enrollment-documents-ar"), dataCaptor.capture());

    Map<String, Object> templateData = dataCaptor.getValue();
    assertEquals(List.of(response), templateData.get("documents"));
    assertNull(templateData.get("academicYear"));
    assertNull(templateData.get("levelLabel"));
    assertNull(templateData.get("levelCode"));
  }
}
