package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.domain.event.AcademicYearStatusChangedEvent;
import com.tiba.pts.modules.academicyear.domain.event.BeforeAcademicYearDeleteEvent;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AccreditedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionResponse;
import com.tiba.pts.modules.trainingsession.dto.response.OngoingPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.AccreditedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AccreditedPromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AccreditedPromotionService {

  private static final int MAX_LIST_LIMIT = 100;

  private final AccreditedPromotionRepository accreditedPromotionRepository;
  private final AccreditedPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final AcademicYearRepository academicYearRepository;
  private final PromotionCodeGenerator promotionCodeGenerator;

  /** Creates a new accredited promotion. */
  @Transactional
  public Long createAccreditedPromotion(AccreditedPromotionRequest request) {

    Training training =
        trainingRepository
            .findById(request.trainingId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_TRAINING_NOT_FOUND"));

    AcademicYear academicYear =
        academicYearRepository
            .findById(request.academicYearId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_ACADEMIC_YEAR_NOT_FOUND"));

    if (academicYear.getStatus() != YearStatus.PLANNED
        && academicYear.getStatus() != YearStatus.ENROLLMENT) {
      throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_MUST_BE_ACTIVE");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_IS_LOCKED");
    }

    if (request.registrationDeadline().isAfter(academicYear.getStartDate())) {
      throw new BusinessValidationException(
          "SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");
    }

    if (training.getTrainingType() != TrainingType.ACCREDITED) {
      throw new BusinessValidationException("SESSION_TRAINING_MUST_BE_ACCREDITED");
    }

    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("SESSION_TRAINING_MUST_BE_ACTIVE");
    }

    if (accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndStatusNot(
        training.getId(), academicYear.getId(), PromotionStatus.CANCELLED)) {
      throw new EntityAlreadyExistsException("SESSION_ACCREDITED_PROMOTION_ALREADY_EXISTS");
    }

    String generatedCode = promotionCodeGenerator.generateAccreditedCode(training, academicYear);

    AccreditedPromotion promotion = mapper.toEntity(request);
    promotion.setTraining(training);
    promotion.setAcademicYear(academicYear);
    promotion.setCode(generatedCode);
    PromotionStatus initialStatus =
        academicYear.getStatus() == YearStatus.ENROLLMENT
            ? PromotionStatus.ENROLLMENT
            : PromotionStatus.PLANNED;
    promotion.setStatus(initialStatus);
    promotion.setEnrollmentCount(0);

    return accreditedPromotionRepository.save(promotion).getId();
  }

  /** Retrieves a paginated list of accredited promotions. */
  @Transactional(readOnly = true)
  public PageResponse<AccreditedPromotionResponse> getAllPaged(Pageable pageable) {
    Page<AccreditedPromotion> pageResult = accreditedPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  /** Retrieves an accredited promotion by its ID. */
  @Transactional(readOnly = true)
  public AccreditedPromotionResponse getById(Long id) {
    AccreditedPromotion promotion =
        accreditedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  /** Updates an existing accredited promotion. */
  @Transactional
  public void updateAccreditedPromotion(Long id, AccreditedPromotionUpdateRequest request) {

    AccreditedPromotion promotion =
        accreditedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    if (promotion.getStatus() == PromotionStatus.CLOSING
        || promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    }

    if (Boolean.TRUE.equals(promotion.getAcademicYear().getIsLocked())) {
      throw new BusinessValidationException("SESSION_ACADEMIC_YEAR_IS_LOCKED");
    }

    if (promotion.getStatus() == PromotionStatus.IN_PROGRESS
        && (!request.registrationOpeningDate().isEqual(promotion.getRegistrationOpeningDate())
            || !request.registrationDeadline().isEqual(promotion.getRegistrationDeadline()))) {
      throw new BusinessValidationException(
          "SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");
    }

    int enrollmentCount = promotion.getEnrollmentCount() != null ? promotion.getEnrollmentCount() : 0;

    if (enrollmentCount > 0
        && request.registrationFee().compareTo(promotion.getRegistrationFee()) != 0) {
      throw new BusinessValidationException("SESSION_CANNOT_MODIFY_REGISTRATION_FEE_WITH_ENROLLMENTS");
    }
    if (enrollmentCount > 0
        && request.tuitionFee().compareTo(promotion.getTuitionFee()) != 0) {
      throw new BusinessValidationException("SESSION_CANNOT_MODIFY_TUITION_FEE_WITH_ENROLLMENTS");
    }

    if (request.capacity() < enrollmentCount) {
      throw new BusinessValidationException("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");
    }

    if (request.registrationDeadline().isAfter(promotion.getAcademicYear().getStartDate())) {
      throw new BusinessValidationException(
          "SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");
    }

    mapper.updateEntity(request, promotion);
  }

  /** Retrieves accredited promotions by status. */
  @Transactional(readOnly = true)
  public List<AccreditedPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    Pageable pageable = boundedStartDatePageable(limit);
    return accreditedPromotionRepository
        .findByStatus(status, pageable)
        .stream()
        .map(mapper::toResponse)
        .toList();
  }

  /** Synchronizes active accredited promotions status when an academic year status changes. */
  @EventListener
  @Transactional
  public void onAcademicYearStatusChanged(AcademicYearStatusChangedEvent event) {
    if (event.newStatus() == YearStatus.IN_PROGRESS
        && accreditedPromotionRepository.existsActivePromotionWithoutSubjectsByAcademicYearId(
            event.academicYearId())) {
      throw new BusinessValidationException("SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START");
    }

    PromotionStatus targetStatus = mapYearStatusToPromotionStatus(event.newStatus());
    accreditedPromotionRepository.updateStatusByAcademicYearId(
        targetStatus, event.academicYearId());
  }

  private PromotionStatus mapYearStatusToPromotionStatus(YearStatus yearStatus) {
    return switch (yearStatus) {
      case PLANNED -> PromotionStatus.PLANNED;
      case ENROLLMENT -> PromotionStatus.ENROLLMENT;
      case IN_PROGRESS -> PromotionStatus.IN_PROGRESS;
      case CLOSING -> PromotionStatus.CLOSING;
      case COMPLETED -> PromotionStatus.COMPLETED;
    };
  }

  /** Retrieves ongoing accredited promotions. */
  @Transactional(readOnly = true)
  public List<OngoingPromotionResponse> getOngoingPromotions(Integer limit) {
    List<PromotionStatus> targetStatuses =
        List.of(PromotionStatus.ENROLLMENT, PromotionStatus.IN_PROGRESS);

    Pageable pageable = boundedStartDatePageable(limit);
    return accreditedPromotionRepository
        .findByStatusIn(targetStatuses, pageable)
        .stream()
        .map(mapper::toOngoingResponse)
        .toList();
  }

  /** Prevents deleting an academic year when it has accredited promotions. */
  @EventListener
  @Transactional(readOnly = true)
  public void onBeforeAcademicYearDelete(BeforeAcademicYearDeleteEvent event) {
    if (accreditedPromotionRepository.existsByAcademicYearId(event.academicYearId())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_BE_DELETED_HAS_PROMOTIONS");
    }
  }

  private Pageable boundedStartDatePageable(Integer limit) {
    int effectiveLimit = (limit == null || limit <= 0) ? MAX_LIST_LIMIT : Math.min(limit, MAX_LIST_LIMIT);
    return PageRequest.of(0, effectiveLimit, Sort.by(Sort.Direction.DESC, "academicYear.startDate"));
  }
}
