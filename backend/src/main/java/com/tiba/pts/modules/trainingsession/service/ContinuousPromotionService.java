package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.classmanagement.domain.enums.ClassStatus;
import com.tiba.pts.modules.classmanagement.repository.ClassGroupRepository;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.ContinuousPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.ContinuousPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.ContinuousPromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionSubjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ContinuousPromotionService {

  private static final int MAX_LIST_LIMIT = 100;

  private final ContinuousPromotionRepository continuousPromotionRepository;
  private final ContinuousPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final ClassGroupRepository classGroupRepository;
  private final PromotionSubjectRepository promotionSubjectRepository;
  private final PromotionCodeGenerator promotionCodeGenerator;

  /** Creates a new continuous training promotion. */
  @Transactional
  public Long create(ContinuousPromotionRequest request) {
    if (continuousPromotionRepository.existsByNameIgnoreCase(request.name())) {
      throw new EntityAlreadyExistsException("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
    }

    Training training =
        trainingRepository
            .findById(request.trainingId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_TRAINING_NOT_FOUND"));

    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("SESSION_TRAINING_MUST_BE_ACTIVE");
    }

    if (training.getTrainingType() != TrainingType.CONTINUOUS) {
      throw new BusinessValidationException("SESSION_TRAINING_TYPE_MUST_BE_CONTINUOUS");
    }

    String uniqueCode = promotionCodeGenerator.generateSessionCode(training, request.startDate());

    ContinuousPromotion promotion = mapper.toEntity(request);
    promotion.setTraining(training);
    promotion.setCode(uniqueCode);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setDurationValue(training.getDurationValue());
    promotion.setDurationUnit(training.getDurationUnit());

    return continuousPromotionRepository.save(promotion).getId();
  }

  /** Retrieves a paginated list of continuous training promotions. */
  @Transactional(readOnly = true)
  public PageResponse<ContinuousPromotionResponse> getAllPaged(Pageable pageable) {
    Page<ContinuousPromotion> pageResult = continuousPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  /** Retrieves a continuous training promotion by its ID. */
  @Transactional(readOnly = true)
  public ContinuousPromotionResponse getById(Long id) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  /** Updates an existing continuous training promotion. */
  @Transactional
  public Long update(Long id, ContinuousPromotionUpdateRequest request) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    if (promotion.getStatus() == PromotionStatus.CLOSING
        || promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    }

    if (!promotion.getName().equalsIgnoreCase(request.name())
        && continuousPromotionRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
      throw new EntityAlreadyExistsException("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
    }

    if (promotion.getEnrollmentCount() > 0) {
      boolean isRegistrationFeeChanged =
          request.registrationFee().compareTo(promotion.getRegistrationFee()) != 0;
      boolean isTuitionFeeChanged =
          request.tuitionFee().compareTo(promotion.getTuitionFee()) != 0;

      if (isRegistrationFeeChanged || isTuitionFeeChanged) {
        throw new BusinessValidationException("SESSION_CANNOT_MODIFY_FEES_WITH_ENROLLMENTS");
      }
    }

    if (request.capacity() < promotion.getEnrollmentCount()) {
      throw new BusinessValidationException("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");
    }

    if (request.minCapacity() == null && promotion.getMinCapacity() > request.capacity()) {
      throw new BusinessValidationException("SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY");
    }

    boolean isOpeningDateChanged =
        !request.registrationOpeningDate().isEqual(promotion.getRegistrationOpeningDate());

    if (promotion.getStatus() == PromotionStatus.IN_PROGRESS) {
      if (isOpeningDateChanged
          || !request.registrationDeadline().isEqual(promotion.getRegistrationDeadline())) {
        throw new BusinessValidationException(
            "SESSION_CANNOT_MODIFY_REGISTRATION_DATES_IN_CURRENT_STATUS");
      }
      if (!request.startDate().isEqual(promotion.getStartDate())) {
        throw new BusinessValidationException("SESSION_CANNOT_MODIFY_START_DATE_IN_CURRENT_STATUS");
      }
      if (request.minCapacity() != null
          && !request.minCapacity().equals(promotion.getMinCapacity())) {
        throw new BusinessValidationException(
            "SESSION_CANNOT_MODIFY_MIN_CAPACITY_IN_CURRENT_STATUS");
      }
    } else if (promotion.getEnrollmentCount() > 0 && isOpeningDateChanged) {
      throw new BusinessValidationException(
          "SESSION_CANNOT_MODIFY_REGISTRATION_OPENING_DATE_WITH_ENROLLMENTS");
    }

    mapper.updateEntity(request, promotion);

    return continuousPromotionRepository.save(promotion).getId();
  }

  /** Retrieves continuous training promotions by status. */
  @Transactional(readOnly = true)
  public List<ContinuousPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    int effectiveLimit = (limit == null || limit <= 0) ? MAX_LIST_LIMIT : Math.min(limit, MAX_LIST_LIMIT);
    Pageable pageable = PageRequest.of(0, effectiveLimit, Sort.by(Sort.Direction.DESC, "startDate"));

    return continuousPromotionRepository
        .findByStatus(status, pageable)
        .stream()
        .map(mapper::toResponse)
        .toList();
  }

  /**
   * Transitions the status of a continuous training promotion and records the cancellation reason
   * when cancelled.
   */
  @Transactional
  public void changeStatus(Long id, PromotionStatus status, String cancellationReason) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    PromotionStatus currentStatus = promotion.getStatus();
    if (currentStatus == status) {
      return;
    }

    if (!isTransitionAllowed(currentStatus, status)) {
      throw new BusinessValidationException("SESSION_INVALID_STATUS_TRANSITION");
    }

    if (status == PromotionStatus.IN_PROGRESS) {
      if (promotion.getEnrollmentCount() == null || promotion.getEnrollmentCount() <= 0) {
        throw new BusinessValidationException(
            "SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");
      }
      if (!promotionSubjectRepository.existsByPromotionId(id)) {
        throw new BusinessValidationException("SESSION_PROMOTION_REQUIRES_SUBJECTS_BEFORE_START");
      }
    }

    if (status == PromotionStatus.CANCELLED) {
      if (currentStatus == PromotionStatus.ENROLLMENT
          && classGroupRepository.existsByPromotionIdAndStatusNot(id, ClassStatus.ARCHIVED)) {
        throw new BusinessValidationException(
            "SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES");
      }
      String normalizedReason =
          (cancellationReason != null && !cancellationReason.trim().isEmpty())
              ? cancellationReason.trim()
              : null;
      if (normalizedReason == null) {
        throw new BusinessValidationException("SESSION_CANCELLATION_REASON_REQUIRED");
      }
      promotion.setCancellationReason(normalizedReason);
    }

    promotion.setStatus(status);
    continuousPromotionRepository.save(promotion);
  }

  private boolean isTransitionAllowed(
      PromotionStatus currentStatus, PromotionStatus targetStatus) {
    if (targetStatus == null || currentStatus == targetStatus) {
      return false;
    }
    return switch (currentStatus) {
      case PLANNED ->
          targetStatus == PromotionStatus.ENROLLMENT
              || targetStatus == PromotionStatus.CANCELLED;
      case ENROLLMENT ->
          targetStatus == PromotionStatus.IN_PROGRESS
              || targetStatus == PromotionStatus.CANCELLED;
      case IN_PROGRESS -> targetStatus == PromotionStatus.CLOSING;
      case CLOSING -> targetStatus == PromotionStatus.COMPLETED;
      case COMPLETED, CANCELLED -> false;
    };
  }
}
