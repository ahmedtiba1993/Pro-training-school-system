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
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SubjectService {

  private final SubjectRepository subjectRepository;
  private final PromotionRepository promotionRepository;
  private final SubjectMapper subjectMapper;
  private final FileStorageService fileStorageService;
  private final PdfValidationService pdfValidationService;
  private final TrainingRepository trainingRepository;

  @Value("${app.storage.subjects-dir}")
  private String subjectsDir;

  /**
   * Creates a new subject.
   */
  @Transactional
  public Long createSubject(SubjectRequest request) {

    if (subjectRepository.existsByCode(request.getCode())) {
      throw new EntityAlreadyExistsException("SUBJECT_CODE_ALREADY_EXISTS");
    }

    Training training =
        trainingRepository
            .findById(request.getTrainingId())
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_TRAINING_NOT_FOUND"));

    verifyTrainingStatus(training);

    validateUniqueNameInTraining(training.getId(), request.getName(), null);

    Subject subject = subjectMapper.toEntity(request);
    subject.setTotalHours(request.getTheoryHours() + request.getPracticalHours());
    subject.setTraining(training);
    subject.setStatus(SubjectStatus.DRAFT);

    return subjectRepository.save(subject).getId();
  }

  /**
   * Retrieves a subject by its ID.
   */
  @Transactional(readOnly = true)
  public SubjectResponse getSubjectById(Long id) {
    Subject subject =
        subjectRepository
            .findByIdWithDetails(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));
    return subjectMapper.toResponse(subject);
  }

  /**
   * Retrieves all subjects.
   */
  @Transactional(readOnly = true)
  public List<SubjectResponse> getAllSubjects() {
    return subjectRepository.findAllWithDetails().stream().map(subjectMapper::toResponse).toList();
  }

  /**
   * Retrieves a paginated list of subjects with optional filters.
   */
  @Transactional(readOnly = true)
  public PageResponse<SubjectResponse> getAllSubjectsPaged(
      String search, Long levelId, Long trainingId, Pageable pageable) {
    Page<Subject> page =
        subjectRepository.findAllPagedWithDetails(search, levelId, trainingId, pageable);
    return PageResponse.of(page, subjectMapper::toResponse);
  }

  /**
   * Updates an existing subject.
   */
  @Transactional
  public Long updateSubject(Long id, SubjectUpdateRequest request) {
    Subject subject =
        subjectRepository
            .findWithTrainingById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    if (subject.getStatus() == SubjectStatus.ARCHIVED) {
      throw new BusinessValidationException("SUBJECT_CANNOT_MODIFY_ARCHIVED");
    }

    verifyTrainingStatus(subject.getTraining());

    validateUniqueNameInTraining(subject.getTraining().getId(), request.name(), id);

    subjectMapper.updateEntityFromRequest(request, subject);
    subject.setTotalHours(request.theoryHours() + request.practicalHours());

    Subject updatedSubject = subjectRepository.save(subject);
    return updatedSubject.getId();
  }

  /**
   * Changes the status of a subject.
   */
  @Transactional
  public void changeStatus(Long id, SubjectStatus newStatus) {
    if (newStatus == null) {
      throw new BusinessValidationException("SUBJECT_STATUS_REQUIRED");
    }

    Subject subject =
        subjectRepository
            .findWithTrainingById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    SubjectStatus currentStatus = subject.getStatus();
    if (currentStatus == newStatus) {
      return;
    }

    if (currentStatus == SubjectStatus.ARCHIVED) {
      throw new BusinessValidationException("SUBJECT_ARCHIVED_STATUS_IMMUTABLE");
    }

    if (currentStatus == null || !currentStatus.canTransitionTo(newStatus)) {
      throw new BusinessValidationException("SUBJECT_INVALID_STATUS_TRANSITION");
    }

    if (newStatus == SubjectStatus.ACTIVE) {
      verifyTrainingStatus(subject.getTraining());
    }

    subject.setStatus(newStatus);
    subjectRepository.save(subject);
  }

  /**
   * Deletes a draft subject.
   */
  @Transactional
  public void deleteSubject(Long id) {
    Subject subject =
        subjectRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    if (subject.getStatus() != SubjectStatus.DRAFT) {
      throw new BusinessValidationException("SUBJECT_ONLY_DRAFT_CAN_BE_DELETED");
    }

    String pdfFilePath = subject.getPdfFilePath();
    subjectRepository.delete(subject);
    if (pdfFilePath != null && !pdfFilePath.isBlank()) {
      subjectRepository.flush();
      fileStorageService.deleteFile(pdfFilePath);
    }
  }

  /**
   * Uploads or replaces the syllabus PDF of a subject.
   */
  @Transactional
  public Long uploadPdf(Long id, MultipartFile file) {
    Subject subject =
        subjectRepository
            .findWithTrainingById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    if (subject.getStatus() == SubjectStatus.ARCHIVED) {
      throw new BusinessValidationException("SUBJECT_CANNOT_UPLOAD_PDF_ARCHIVED");
    }

    verifyTrainingStatus(subject.getTraining());

    byte[] pdfContent = pdfValidationService.validateAndReadPdf(file, "SUBJECT");

    String oldFilePath = subject.getPdfFilePath();
    String customFilename = subject.getCode();
    String newFilePath =
        fileStorageService.storeFile(pdfContent, subjectsDir, customFilename, ".pdf");

    if (oldFilePath != null && !oldFilePath.equals(newFilePath)) {
      fileStorageService.deleteFile(oldFilePath);
    }

    subject.setPdfFilePath(newFilePath);
    subjectRepository.save(subject);

    return subject.getId();
  }

  private void verifyTrainingStatus(Training training) {
    if (training == null
        || (training.getStatus() != TrainingStatus.DRAFT
            && training.getStatus() != TrainingStatus.ACTIVE)) {
      throw new BusinessValidationException("SUBJECT_TRAINING_STATUS_NOT_ALLOWED");
    }
  }

  private void validateUniqueNameInTraining(Long trainingId, String name, Long excludeSubjectId) {
    boolean exists =
        (excludeSubjectId == null)
            ? subjectRepository.existsByTrainingIdAndNameIgnoreCase(trainingId, name)
            : subjectRepository.existsByTrainingIdAndNameIgnoreCaseAndIdNot(
                trainingId, name, excludeSubjectId);

    if (exists) {
      throw new EntityAlreadyExistsException("SUBJECT_NAME_ALREADY_EXISTS_IN_TRAINING");
    }
  }

  /** Retrieves a subject's syllabus PDF as a readable resource. */
  @Transactional(readOnly = true)
  public Resource getSubjectPdf(Long id) {
    Subject subject =
        subjectRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SUBJECT_NOT_FOUND"));

    if (subject.getPdfFilePath() == null || subject.getPdfFilePath().isBlank()) {
      throw new ResourceNotFoundException("SUBJECT_PDF_NOT_FOUND");
    }

    return fileStorageService.loadFileAsResource(subject.getPdfFilePath());
  }

  /** Retrieves active catalog subjects for a given promotion. */
  @Transactional(readOnly = true)
  public List<SubjectShortResponse> getCatalogSubjectsByPromotion(Long promotionId) {
    Long trainingId =
        promotionRepository
            .findTrainingIdById(promotionId)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    return subjectRepository.findShortByTrainingIdAndStatus(trainingId, SubjectStatus.ACTIVE);
  }
}
