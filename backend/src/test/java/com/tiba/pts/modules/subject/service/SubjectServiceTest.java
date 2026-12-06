package com.tiba.pts.modules.subject.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.core.service.FileStorageService;
import com.tiba.pts.core.service.PdfValidationService;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.subject.domain.entity.Subject;
import com.tiba.pts.modules.subject.domain.enums.SubjectStatus;
import com.tiba.pts.modules.subject.dto.request.SubjectRequest;
import com.tiba.pts.modules.subject.dto.request.SubjectUpdateRequest;
import com.tiba.pts.modules.subject.dto.response.SubjectResponse;
import com.tiba.pts.modules.subject.dto.response.SubjectShortResponse;
import com.tiba.pts.modules.subject.mapper.SubjectMapper;
import com.tiba.pts.modules.subject.repository.SubjectRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.transaction.annotation.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubjectServiceTest {

  @Mock private SubjectRepository subjectRepository;
  @Mock private PromotionRepository promotionRepository;
  @Mock private SubjectMapper subjectMapper;
  @Mock private FileStorageService fileStorageService;
  @Mock private PdfValidationService pdfValidationService;
  @Mock private TrainingRepository trainingRepository;

  @InjectMocks private SubjectService subjectService;

  private Subject subject;

  @BeforeEach
  void setUp() {
    ReflectionTestUtils.setField(subjectService, "subjectsDir", "subjects/");
    subject =
        Subject.builder()
            .id(1L)
            .code("INFO_ALGO")
            .name("Algorithmique")
            .theoryHours(2)
            .practicalHours(2)
            .totalHours(4)
            .defaultCoefficient(new BigDecimal("2.0"))
            .status(SubjectStatus.DRAFT)
            .training(Training.builder().id(10L).status(TrainingStatus.ACTIVE).build())
            .build();
  }

  @Test
  void uploadPdf_whenValidPdf_shouldStoreValidatedBytesWithForcedPdfExtension() {
    byte[] validPdf = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/pdf", validPdf);

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(pdfValidationService.validateAndReadPdf(file, "SUBJECT")).thenReturn(validPdf);
    when(fileStorageService.storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf"))
        .thenReturn("subjects/INFO_ALGO.pdf");

    Long resultId = subjectService.uploadPdf(1L, file);

    assertEquals(1L, resultId);
    assertEquals("subjects/INFO_ALGO.pdf", subject.getPdfFilePath());
    verify(pdfValidationService).validateAndReadPdf(file, "SUBJECT");
    verify(fileStorageService).storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf");
    verify(fileStorageService, never()).deleteFile(any());
    verify(subjectRepository).save(subject);
  }

  @Test
  void uploadPdf_whenTrainingIsDraft_shouldStorePdf() {
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.DRAFT).build());
    byte[] validPdf = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/pdf", validPdf);

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(pdfValidationService.validateAndReadPdf(file, "SUBJECT")).thenReturn(validPdf);
    when(fileStorageService.storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf"))
        .thenReturn("subjects/INFO_ALGO.pdf");

    Long resultId = subjectService.uploadPdf(1L, file);

    assertEquals(1L, resultId);
    verify(fileStorageService).storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf");
    verify(subjectRepository).save(subject);
  }

  @Test
  void uploadPdf_whenTrainingStatusNotAllowed_shouldRejectBeforeValidatingOrStoringFile() {
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    for (TrainingStatus disallowedStatus :
        Arrays.asList(TrainingStatus.SUSPENDED, TrainingStatus.ARCHIVED, null)) {
      subject.setTraining(Training.builder().id(10L).status(disallowedStatus).build());

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class, () -> subjectService.uploadPdf(1L, file));

      assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", ex.getMessage());
    }

    subject.setTraining(null);
    BusinessValidationException nullTrainingEx =
        assertThrows(
            BusinessValidationException.class, () -> subjectService.uploadPdf(1L, file));
    assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", nullTrainingEx.getMessage());

    verifyNoInteractions(pdfValidationService, fileStorageService);
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void uploadPdf_whenPreviousFileHadDifferentPath_shouldDeleteOldFileAfterStoringNewOne() {
    subject.setPdfFilePath("subjects/INFO_ALGO.html");
    byte[] validPdf = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/pdf", validPdf);

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(pdfValidationService.validateAndReadPdf(file, "SUBJECT")).thenReturn(validPdf);
    when(fileStorageService.storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf"))
        .thenReturn("subjects/INFO_ALGO.pdf");

    subjectService.uploadPdf(1L, file);

    verify(fileStorageService).storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf");
    verify(fileStorageService).deleteFile("subjects/INFO_ALGO.html");
    assertEquals("subjects/INFO_ALGO.pdf", subject.getPdfFilePath());
  }

  @Test
  void uploadPdf_whenPreviousFilePathMatchesNewPath_shouldNotDeleteNewlyStoredFile() {
    subject.setPdfFilePath("subjects/INFO_ALGO.pdf");
    byte[] validPdf = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
    MockMultipartFile file =
        new MockMultipartFile("file", "syllabus.pdf", "application/pdf", validPdf);

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(pdfValidationService.validateAndReadPdf(file, "SUBJECT")).thenReturn(validPdf);
    when(fileStorageService.storeFile(validPdf, "subjects/", "INFO_ALGO", ".pdf"))
        .thenReturn("subjects/INFO_ALGO.pdf");

    subjectService.uploadPdf(1L, file);

    verify(fileStorageService, never()).deleteFile(any());
  }

  @Test
  void uploadPdf_whenPdfValidationFails_shouldPropagateAndNotStoreOrSave() {
    MockMultipartFile badFile =
        new MockMultipartFile("file", "bad.pdf", "text/html", "bad".getBytes(StandardCharsets.UTF_8));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(pdfValidationService.validateAndReadPdf(badFile, "SUBJECT"))
        .thenThrow(new BusinessValidationException("SUBJECT_PDF_INVALID_FORMAT"));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class, () -> subjectService.uploadPdf(1L, badFile));

    assertEquals("SUBJECT_PDF_INVALID_FORMAT", ex.getMessage());
    verifyNoInteractions(fileStorageService);
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void uploadPdf_whenSubjectNotFound_shouldThrowResourceNotFound() {
    MockMultipartFile file =
        new MockMultipartFile("file", "doc.pdf", "application/pdf", new byte[] {1, 2, 3});
    when(subjectRepository.findWithTrainingById(eq(999L))).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(ResourceNotFoundException.class, () -> subjectService.uploadPdf(999L, file));

    assertEquals("SUBJECT_NOT_FOUND", ex.getMessage());
    verifyNoInteractions(pdfValidationService, fileStorageService);
  }

  @Test
  void createSubject_whenValid_shouldReturnIdWithoutMappingToResponse() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ARCH");
    request.setName("Architecture");
    request.setTrainingId(10L);
    request.setTheoryHours(2);
    request.setPracticalHours(2);
    request.setDefaultCoefficient(new BigDecimal("2.0"));

    Training training = Training.builder().id(10L).status(TrainingStatus.ACTIVE).build();
    Subject mapped =
        Subject.builder()
            .code("INFO_ARCH")
            .name("Architecture")
            .defaultCoefficient(new BigDecimal("2.0"))
            .build();
    Subject saved =
        Subject.builder()
            .id(99L)
            .code("INFO_ARCH")
            .name("Architecture")
            .defaultCoefficient(new BigDecimal("2.0"))
            .build();

    when(subjectRepository.existsByCode("INFO_ARCH")).thenReturn(false);
    when(trainingRepository.findById(10L)).thenReturn(Optional.of(training));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCase(10L, "Architecture"))
        .thenReturn(false);
    when(subjectMapper.toEntity(request)).thenReturn(mapped);
    when(subjectRepository.save(mapped)).thenReturn(saved);

    Long createdId = subjectService.createSubject(request);

    assertEquals(99L, createdId);
    assertEquals(SubjectStatus.DRAFT, mapped.getStatus());
    assertEquals(4, mapped.getTotalHours());
    assertSame(training, mapped.getTraining());
    verify(subjectMapper, never()).toResponse(any());
  }

  @Test
  void createSubject_whenTrainingIsDraft_shouldCreateSubjectInDraftStatus() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_DRAFT");
    request.setName("Compilation");
    request.setTrainingId(10L);
    request.setTheoryHours(3);
    request.setPracticalHours(1);
    request.setDefaultCoefficient(new BigDecimal("1.5"));

    Training draftTraining = Training.builder().id(10L).status(TrainingStatus.DRAFT).build();
    Subject mapped =
        Subject.builder()
            .code("INFO_DRAFT")
            .name("Compilation")
            .defaultCoefficient(new BigDecimal("1.5"))
            .build();
    Subject saved =
        Subject.builder()
            .id(100L)
            .code("INFO_DRAFT")
            .name("Compilation")
            .defaultCoefficient(new BigDecimal("1.5"))
            .build();

    when(subjectRepository.existsByCode("INFO_DRAFT")).thenReturn(false);
    when(trainingRepository.findById(10L)).thenReturn(Optional.of(draftTraining));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCase(10L, "Compilation"))
        .thenReturn(false);
    when(subjectMapper.toEntity(request)).thenReturn(mapped);
    when(subjectRepository.save(mapped)).thenReturn(saved);

    Long createdId = subjectService.createSubject(request);

    assertEquals(100L, createdId);
    assertEquals(SubjectStatus.DRAFT, mapped.getStatus());
    assertEquals(4, mapped.getTotalHours());
    assertSame(draftTraining, mapped.getTraining());
    verify(subjectRepository).save(mapped);
  }

  @Test
  void createSubject_whenTrainingStatusNotAllowed_shouldThrowBusinessValidationException() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ARCH");
    request.setName("Architecture");
    request.setTrainingId(10L);
    request.setTheoryHours(2);
    request.setPracticalHours(2);
    request.setDefaultCoefficient(new BigDecimal("2.0"));

    when(subjectRepository.existsByCode("INFO_ARCH")).thenReturn(false);

    for (TrainingStatus disallowedStatus :
        Arrays.asList(TrainingStatus.SUSPENDED, TrainingStatus.ARCHIVED, null)) {
      Training training = Training.builder().id(10L).status(disallowedStatus).build();
      when(trainingRepository.findById(10L)).thenReturn(Optional.of(training));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class, () -> subjectService.createSubject(request));

      assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", ex.getMessage());
    }

    verify(subjectRepository, never()).existsByTrainingIdAndNameIgnoreCase(any(), any());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void createSubject_whenCodeAlreadyExists_shouldThrowEntityAlreadyExistsException() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ALGO");
    request.setName("Algorithmique");
    request.setTrainingId(10L);

    when(subjectRepository.existsByCode("INFO_ALGO")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(
            EntityAlreadyExistsException.class, () -> subjectService.createSubject(request));

    assertEquals("SUBJECT_CODE_ALREADY_EXISTS", ex.getMessage());
    verifyNoInteractions(trainingRepository);
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void createSubject_whenTrainingNotFound_shouldThrowResourceNotFoundException() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ARCH");
    request.setName("Architecture");
    request.setTrainingId(999L);

    when(subjectRepository.existsByCode("INFO_ARCH")).thenReturn(false);
    when(trainingRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(ResourceNotFoundException.class, () -> subjectService.createSubject(request));

    assertEquals("SUBJECT_TRAINING_NOT_FOUND", ex.getMessage());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void createSubject_whenNameAlreadyExistsInTraining_shouldThrowEntityAlreadyExistsException() {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ARCH");
    request.setName("Architecture");
    request.setTrainingId(10L);

    Training training = Training.builder().id(10L).status(TrainingStatus.ACTIVE).build();
    when(subjectRepository.existsByCode("INFO_ARCH")).thenReturn(false);
    when(trainingRepository.findById(10L)).thenReturn(Optional.of(training));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCase(10L, "Architecture")).thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(
            EntityAlreadyExistsException.class, () -> subjectService.createSubject(request));

    assertEquals("SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING", ex.getMessage());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void getSubjectById_whenFound_shouldUseFindByIdWithDetails() {
    SubjectResponse mappedResponse = new SubjectResponse();
    mappedResponse.setId(1L);
    mappedResponse.setCode("INFO_ALGO");
    mappedResponse.setTrainingLabel("L1 Génie Logiciel");

    when(subjectRepository.findByIdWithDetails(1L)).thenReturn(Optional.of(subject));
    when(subjectMapper.toResponse(subject)).thenReturn(mappedResponse);

    SubjectResponse result = subjectService.getSubjectById(1L);

    assertEquals("L1 Génie Logiciel", result.getTrainingLabel());
    verify(subjectRepository).findByIdWithDetails(1L);
    verify(subjectRepository, never()).findById(any());
  }

  @Test
  void getAllSubjects_shouldUseFindAllWithDetails() {
    SubjectResponse mappedResponse = new SubjectResponse();
    mappedResponse.setId(1L);
    mappedResponse.setCode("INFO_ALGO");

    when(subjectRepository.findAllWithDetails()).thenReturn(List.of(subject));
    when(subjectMapper.toResponse(subject)).thenReturn(mappedResponse);

    List<SubjectResponse> result = subjectService.getAllSubjects();

    assertEquals(1, result.size());
    verify(subjectRepository).findAllWithDetails();
    verify(subjectRepository, never()).findAll();
  }

  @Test
  void getAllSubjectsPaged_shouldDelegateToRepositoryAndReturnPageResponse() {
    SubjectResponse mappedResponse = new SubjectResponse();
    mappedResponse.setId(1L);
    mappedResponse.setCode("INFO_ALGO");
    mappedResponse.setTrainingLabel("L1 Génie Logiciel");

    Pageable pageable = PageRequest.of(0, 10);
    Page<Subject> subjectPage = new PageImpl<>(List.of(subject), pageable, 1L);

    when(subjectRepository.findAllPagedWithDetails("Algo", 1L, 10L, pageable))
        .thenReturn(subjectPage);
    when(subjectMapper.toResponse(subject)).thenReturn(mappedResponse);

    PageResponse<SubjectResponse> response =
        subjectService.getAllSubjectsPaged("Algo", 1L, 10L, pageable);

    assertEquals(1, response.content().size());
    assertEquals(1L, response.totalElements());
    assertEquals(10, response.pageSize());
    verify(subjectRepository).findAllPagedWithDetails("Algo", 1L, 10L, pageable);
  }

  @Test
  void getCatalogSubjectsByPromotion_shouldBeAnnotatedWithReadOnlyTransactional()
      throws NoSuchMethodException {
    Transactional transactional =
        SubjectService.class
            .getMethod("getCatalogSubjectsByPromotion", Long.class)
            .getAnnotation(Transactional.class);

    assertNotNull(transactional);
    assertTrue(transactional.readOnly());
  }

  @Test
  void getCatalogSubjectsByPromotion_whenPromotionNotFound_shouldThrowResourceNotFoundException() {
    when(promotionRepository.findTrainingIdById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class,
            () -> subjectService.getCatalogSubjectsByPromotion(999L));

    assertEquals("PROMOTION_NOT_FOUND", ex.getMessage());
    verifyNoInteractions(subjectRepository, subjectMapper);
  }

  @Test
  void getCatalogSubjectsByPromotion_whenFound_shouldReturnActiveShortResponses() {
    SubjectShortResponse shortResponse =
        new SubjectShortResponse(1L, "Algorithmique", new BigDecimal("2.0"), 2, 2);

    when(promotionRepository.findTrainingIdById(5L)).thenReturn(Optional.of(10L));
    when(subjectRepository.findShortByTrainingIdAndStatus(10L, SubjectStatus.ACTIVE))
        .thenReturn(List.of(shortResponse));

    List<SubjectShortResponse> result = subjectService.getCatalogSubjectsByPromotion(5L);

    assertEquals(1, result.size());
    assertEquals("Algorithmique", result.get(0).name());
    assertEquals(2, result.get(0).theoryHours());
    assertEquals(2, result.get(0).practicalHours());
    verify(subjectRepository).findShortByTrainingIdAndStatus(10L, SubjectStatus.ACTIVE);
    verifyNoInteractions(subjectMapper);
  }

  @Test
  void updateSubject_whenArchived_shouldThrowBusinessValidationExceptionAndNotSave() {
    subject.setStatus(SubjectStatus.ARCHIVED);
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique Avancée", null, 3, 1, new BigDecimal("2.0"));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    BusinessValidationException ex =
        assertThrows(
            BusinessValidationException.class, () -> subjectService.updateSubject(1L, request));

    assertEquals("SUBJECT_CANNOT_MODIFY_ARCHIVED", ex.getMessage());
    verify(subjectMapper, never()).updateEntityFromRequest(any(), any());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void updateSubject_whenDraftOrActive_shouldUpdateAndSave() {
    subject.setStatus(SubjectStatus.ACTIVE);
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.ACTIVE).build());

    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique Avancée", null, 3, 1, new BigDecimal("2.5"));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCaseAndIdNot(
            10L, "Algorithmique Avancée", 1L))
        .thenReturn(false);
    when(subjectRepository.save(subject)).thenReturn(subject);

    Long updatedId = subjectService.updateSubject(1L, request);

    assertEquals(1L, updatedId);
    assertEquals(4, subject.getTotalHours());
    verify(subjectMapper).updateEntityFromRequest(request, subject);
    verify(subjectRepository).save(subject);
  }

  @Test
  void updateSubject_whenDraftSubjectAndDraftTraining_shouldUpdateAndSave() {
    subject.setStatus(SubjectStatus.DRAFT);
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.DRAFT).build());

    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique Avancée", "Desc", 2, 3, new BigDecimal("1.5"));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCaseAndIdNot(
            10L, "Algorithmique Avancée", 1L))
        .thenReturn(false);
    when(subjectRepository.save(subject)).thenReturn(subject);

    Long updatedId = subjectService.updateSubject(1L, request);

    assertEquals(1L, updatedId);
    assertEquals(5, subject.getTotalHours());
    verify(subjectMapper).updateEntityFromRequest(request, subject);
    verify(subjectRepository).save(subject);
  }

  @Test
  void updateSubject_whenNotFound_shouldThrowResourceNotFoundException() {
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique Avancée", null, 3, 1, new BigDecimal("2.0"));

    when(subjectRepository.findWithTrainingById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class, () -> subjectService.updateSubject(999L, request));

    assertEquals("SUBJECT_NOT_FOUND", ex.getMessage());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void updateSubject_whenTrainingStatusNotAllowed_shouldThrowBusinessValidationException() {
    subject.setStatus(SubjectStatus.ACTIVE);
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique Avancée", null, 3, 1, new BigDecimal("2.0"));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    for (TrainingStatus disallowedStatus :
        Arrays.asList(TrainingStatus.SUSPENDED, TrainingStatus.ARCHIVED, null)) {
      subject.setTraining(Training.builder().id(10L).status(disallowedStatus).build());

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class, () -> subjectService.updateSubject(1L, request));

      assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", ex.getMessage());
    }

    subject.setTraining(null);
    BusinessValidationException nullTrainingEx =
        assertThrows(
            BusinessValidationException.class, () -> subjectService.updateSubject(1L, request));
    assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", nullTrainingEx.getMessage());

    verify(subjectMapper, never()).updateEntityFromRequest(any(), any());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void updateSubject_whenNameAlreadyExistsInTraining_shouldThrowEntityAlreadyExistsException() {
    subject.setStatus(SubjectStatus.ACTIVE);
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.ACTIVE).build());
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Architecture", null, 3, 1, new BigDecimal("2.0"));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));
    when(subjectRepository.existsByTrainingIdAndNameIgnoreCaseAndIdNot(10L, "Architecture", 1L))
        .thenReturn(true);

    EntityAlreadyExistsException ex =
        assertThrows(
            EntityAlreadyExistsException.class, () -> subjectService.updateSubject(1L, request));

    assertEquals("SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING", ex.getMessage());
    verify(subjectMapper, never()).updateEntityFromRequest(any(), any());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void uploadPdf_whenArchived_shouldRejectBeforeValidatingOrStoringFile() {
    subject.setStatus(SubjectStatus.ARCHIVED);
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "syllabus.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    BusinessValidationException ex =
        assertThrows(BusinessValidationException.class, () -> subjectService.uploadPdf(1L, file));

    assertEquals("SUBJECT_CANNOT_UPLOAD_PDF_ARCHIVED", ex.getMessage());
    verifyNoInteractions(pdfValidationService, fileStorageService);
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void changeStatus_whenValidTransitions_shouldUpdateStatus() {
    subject.setStatus(SubjectStatus.DRAFT);
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.ACTIVE).build());
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    subjectService.changeStatus(1L, SubjectStatus.ACTIVE);
    assertEquals(SubjectStatus.ACTIVE, subject.getStatus());

    subjectService.changeStatus(1L, SubjectStatus.ARCHIVED);
    assertEquals(SubjectStatus.ARCHIVED, subject.getStatus());

    verify(subjectRepository, times(2)).save(subject);
  }

  @Test
  void changeStatus_whenSameStatus_shouldBeIdempotent() {
    subject.setStatus(SubjectStatus.ACTIVE);
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    subjectService.changeStatus(1L, SubjectStatus.ACTIVE);

    assertEquals(SubjectStatus.ACTIVE, subject.getStatus());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void changeStatus_whenInvalidTransitions_shouldThrowBusinessValidationException() {
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    BusinessValidationException nullTargetEx =
        assertThrows(
            BusinessValidationException.class, () -> subjectService.changeStatus(1L, null));
    assertEquals("SUBJECT_STATUS_REQUIRED", nullTargetEx.getMessage());

    subject.setStatus(SubjectStatus.DRAFT);
    BusinessValidationException draftToArchivedEx =
        assertThrows(
            BusinessValidationException.class,
            () -> subjectService.changeStatus(1L, SubjectStatus.ARCHIVED));
    assertEquals("SUBJECT_INVALID_STATUS_TRANSITION", draftToArchivedEx.getMessage());

    subject.setStatus(SubjectStatus.ACTIVE);
    BusinessValidationException activeToDraftEx =
        assertThrows(
            BusinessValidationException.class,
            () -> subjectService.changeStatus(1L, SubjectStatus.DRAFT));
    assertEquals("SUBJECT_INVALID_STATUS_TRANSITION", activeToDraftEx.getMessage());

    subject.setStatus(SubjectStatus.ARCHIVED);
    BusinessValidationException archivedToActiveEx =
        assertThrows(
            BusinessValidationException.class,
            () -> subjectService.changeStatus(1L, SubjectStatus.ACTIVE));
    assertEquals("SUBJECT_ARCHIVED_STATUS_IMMUTABLE", archivedToActiveEx.getMessage());

    BusinessValidationException archivedToDraftEx =
        assertThrows(
            BusinessValidationException.class,
            () -> subjectService.changeStatus(1L, SubjectStatus.DRAFT));
    assertEquals("SUBJECT_ARCHIVED_STATUS_IMMUTABLE", archivedToDraftEx.getMessage());

    verify(subjectRepository, never()).save(any());
  }

  @Test
  void changeStatus_whenActivatingWithDraftTraining_shouldSucceed() {
    subject.setStatus(SubjectStatus.DRAFT);
    subject.setTraining(Training.builder().id(10L).status(TrainingStatus.DRAFT).build());
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    subjectService.changeStatus(1L, SubjectStatus.ACTIVE);

    assertEquals(SubjectStatus.ACTIVE, subject.getStatus());
    verify(subjectRepository).save(subject);
  }

  @Test
  void changeStatus_whenActivatingWithDisallowedTrainingStatus_shouldThrowBusinessValidationException() {
    subject.setStatus(SubjectStatus.DRAFT);
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    for (TrainingStatus disallowedStatus :
        Arrays.asList(TrainingStatus.SUSPENDED, TrainingStatus.ARCHIVED, null)) {
      subject.setTraining(Training.builder().id(10L).status(disallowedStatus).build());

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> subjectService.changeStatus(1L, SubjectStatus.ACTIVE));

      assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", ex.getMessage());
    }

    subject.setTraining(null);
    BusinessValidationException nullTrainingEx =
        assertThrows(
            BusinessValidationException.class,
            () -> subjectService.changeStatus(1L, SubjectStatus.ACTIVE));
    assertEquals("SUBJECT_TRAINING_STATUS_NOT_ALLOWED", nullTrainingEx.getMessage());

    assertEquals(SubjectStatus.DRAFT, subject.getStatus());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void changeStatus_whenArchivingWithSuspendedOrArchivedTraining_shouldSucceed() {
    when(subjectRepository.findWithTrainingById(1L)).thenReturn(Optional.of(subject));

    for (TrainingStatus trainingStatus :
        List.of(TrainingStatus.SUSPENDED, TrainingStatus.ARCHIVED)) {
      subject.setStatus(SubjectStatus.ACTIVE);
      subject.setTraining(Training.builder().id(10L).status(trainingStatus).build());

      subjectService.changeStatus(1L, SubjectStatus.ARCHIVED);

      assertEquals(SubjectStatus.ARCHIVED, subject.getStatus());
    }

    verify(subjectRepository, times(2)).save(subject);
  }

  @Test
  void changeStatus_whenSubjectNotFound_shouldThrowResourceNotFoundException() {
    when(subjectRepository.findWithTrainingById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(
            ResourceNotFoundException.class,
            () -> subjectService.changeStatus(999L, SubjectStatus.ACTIVE));

    assertEquals("SUBJECT_NOT_FOUND", ex.getMessage());
    verify(subjectRepository, never()).save(any());
  }

  @Test
  void deleteSubject_whenDraftWithoutPdf_shouldDeleteWithoutFileCleanup() {
    subject.setStatus(SubjectStatus.DRAFT);
    subject.setPdfFilePath(null);
    when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));

    subjectService.deleteSubject(1L);

    verify(subjectRepository).delete(subject);
    verify(subjectRepository, never()).flush();
    verifyNoInteractions(fileStorageService);
  }

  @Test
  void deleteSubject_whenDraftWithPdf_shouldDeleteFlushAndDeletePdfFile() {
    subject.setStatus(SubjectStatus.DRAFT);
    subject.setPdfFilePath("subjects/INFO_ALGO.pdf");
    when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));

    subjectService.deleteSubject(1L);

    verify(subjectRepository).delete(subject);
    verify(subjectRepository).flush();
    verify(fileStorageService).deleteFile("subjects/INFO_ALGO.pdf");
  }

  @Test
  void deleteSubject_whenNotDraft_shouldThrowBusinessValidationException() {
    when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));

    for (SubjectStatus nonDraft : List.of(SubjectStatus.ACTIVE, SubjectStatus.ARCHIVED)) {
      subject.setStatus(nonDraft);

      BusinessValidationException ex =
          assertThrows(BusinessValidationException.class, () -> subjectService.deleteSubject(1L));

      assertEquals("SUBJECT_ONLY_DRAFT_CAN_BE_DELETED", ex.getMessage());
    }

    verify(subjectRepository, never()).delete(any());
    verifyNoInteractions(fileStorageService);
  }

  @Test
  void deleteSubject_whenNotFound_shouldThrowResourceNotFoundException() {
    when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(ResourceNotFoundException.class, () -> subjectService.deleteSubject(999L));

    assertEquals("SUBJECT_NOT_FOUND", ex.getMessage());
    verify(subjectRepository, never()).delete(any());
  }

  @Test
  void getSubjectPdf_whenFoundWithPdf_shouldAllowAnySubjectStatus() {
    Resource expectedResource = new ByteArrayResource("%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    subject.setPdfFilePath("subjects/INFO_ALGO.pdf");

    when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));
    when(fileStorageService.loadFileAsResource("subjects/INFO_ALGO.pdf")).thenReturn(expectedResource);

    for (SubjectStatus status : List.of(SubjectStatus.DRAFT, SubjectStatus.ACTIVE, SubjectStatus.ARCHIVED)) {
      subject.setStatus(status);
      Resource result = subjectService.getSubjectPdf(1L);
      assertSame(expectedResource, result);
    }
  }

  @Test
  void getSubjectPdf_whenSubjectNotFound_shouldThrowResourceNotFoundException() {
    when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

    ResourceNotFoundException ex =
        assertThrows(ResourceNotFoundException.class, () -> subjectService.getSubjectPdf(999L));

    assertEquals("SUBJECT_NOT_FOUND", ex.getMessage());
    verifyNoInteractions(fileStorageService);
  }

  @Test
  void getSubjectPdf_whenPdfPathNullOrBlank_shouldThrowResourceNotFoundException() {
    when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));

    for (String missingPath : Arrays.asList(null, "", "   ")) {
      subject.setPdfFilePath(missingPath);
      ResourceNotFoundException ex =
          assertThrows(ResourceNotFoundException.class, () -> subjectService.getSubjectPdf(1L));
      assertEquals("SUBJECT_PDF_NOT_FOUND", ex.getMessage());
    }

    verifyNoInteractions(fileStorageService);
  }
}
