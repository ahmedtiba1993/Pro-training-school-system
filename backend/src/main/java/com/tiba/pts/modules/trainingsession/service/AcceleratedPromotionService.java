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
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionUpdateRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AcceleratedPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.AcceleratedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AcceleratedPromotionRepository;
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
public class AcceleratedPromotionService {

  private static final int MAX_LIST_LIMIT = 100;

  private final AcceleratedPromotionRepository acceleratedPromotionRepository;
  private final AcceleratedPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final ClassGroupRepository classGroupRepository;
  private final PromotionCodeGenerator promotionCodeGenerator;

  @Transactional
  public Long create(AcceleratedPromotionRequest request) {
    if (acceleratedPromotionRepository.existsByNameIgnoreCase(request.name())) {
      throw new EntityAlreadyExistsException("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
    }

    Training training =
        trainingRepository
            .findById(request.trainingId())
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_TRAINING_NOT_FOUND"));

    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("SESSION_TRAINING_MUST_BE_ACTIVE");
    }

    if (training.getTrainingType() != TrainingType.ACCELERATED) {
      throw new BusinessValidationException("SESSION_TRAINING_TYPE_MUST_BE_ACCELERATED");
    }

    String uniqueCode = promotionCodeGenerator.generateSessionCode(training, request.startDate());

    AcceleratedPromotion promotion = mapper.toEntity(request);
    promotion.setTraining(training);
    promotion.setCode(uniqueCode);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setDurationValue(training.getDurationValue());
    promotion.setDurationUnit(training.getDurationUnit());

    return acceleratedPromotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public PageResponse<AcceleratedPromotionResponse> getAllPaged(Pageable pageable) {
    Page<AcceleratedPromotion> pageResult = acceleratedPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public AcceleratedPromotionResponse getById(Long id) {
    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  @Transactional
  public Long update(Long id, AcceleratedPromotionUpdateRequest request) {
    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    if (promotion.getStatus() == PromotionStatus.CLOSING
        || promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("SESSION_PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    }

    if (!promotion.getName().equalsIgnoreCase(request.name())
        && acceleratedPromotionRepository.existsByNameIgnoreCaseAndIdNot(request.name(), id)) {
      throw new EntityAlreadyExistsException("SESSION_PROMOTION_NAME_ALREADY_EXISTS");
    }

    if (promotion.getEnrollmentCount() > 0
        && (request.registrationFee().compareTo(promotion.getRegistrationFee()) != 0
            || request.tuitionFee().compareTo(promotion.getTuitionFee()) != 0)) {
      throw new BusinessValidationException("SESSION_CANNOT_MODIFY_FEES_WITH_ENROLLMENTS");
    }

    if (request.capacity() < promotion.getEnrollmentCount()) {
      throw new BusinessValidationException("SESSION_CAPACITY_LESS_THAN_ENROLLMENT_COUNT");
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
      if (request.totalDuration() != null
          && !request.totalDuration().equals(promotion.getTotalDuration())) {
        throw new BusinessValidationException(
            "SESSION_CANNOT_MODIFY_TOTAL_DURATION_IN_CURRENT_STATUS");
      }
    } else if (promotion.getEnrollmentCount() > 0 && isOpeningDateChanged) {
      throw new BusinessValidationException(
          "SESSION_CANNOT_MODIFY_REGISTRATION_OPENING_DATE_WITH_ENROLLMENTS");
    }

    mapper.updateEntity(request, promotion);

    return acceleratedPromotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public List<AcceleratedPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    int effectiveLimit = (limit == null || limit <= 0) ? MAX_LIST_LIMIT : Math.min(limit, MAX_LIST_LIMIT);
    Pageable pageable = PageRequest.of(0, effectiveLimit, Sort.by(Sort.Direction.DESC, "startDate"));

    return acceleratedPromotionRepository
        .findByStatus(status, pageable)
        .getContent()
        .stream()
        .map(mapper::toResponse)
        .toList();
  }

  @Transactional
  public void changeStatus(Long id, PromotionStatus status, String cancellationReason) {
    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("SESSION_PROMOTION_NOT_FOUND"));

    PromotionStatus currentStatus = promotion.getStatus();
    if (currentStatus == status) {
      return;
    }

    if (currentStatus == PromotionStatus.COMPLETED
        || currentStatus == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("SESSION_INVALID_STATUS_TRANSITION");
    }

    if (status == PromotionStatus.IN_PROGRESS
        && (promotion.getEnrollmentCount() == null || promotion.getEnrollmentCount() <= 0)) {
      throw new BusinessValidationException("SESSION_PROMOTION_REQUIRES_ENROLLMENTS_BEFORE_START");
    }

    if (status == PromotionStatus.CANCELLED) {
      if (classGroupRepository.existsByPromotionIdAndStatusNot(id, ClassStatus.ARCHIVED)) {
        throw new BusinessValidationException("SESSION_PROMOTION_CANNOT_CANCEL_WITH_ACTIVE_CLASSES");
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
    acceleratedPromotionRepository.save(promotion);
  }
}
