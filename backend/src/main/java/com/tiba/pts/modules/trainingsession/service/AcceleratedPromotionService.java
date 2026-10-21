package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AcceleratedPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.AcceleratedPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.response.AcceleratedPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.AcceleratedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AcceleratedPromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AcceleratedPromotionService {

  private final AcceleratedPromotionRepository acceleratedPromotionRepository;
  private final AcceleratedPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final PromotionRepository promotionRepository;

  @Transactional
  public Long create(AcceleratedPromotionRequest request) {

    // Check existence of linked Training
    Training training =
        trainingRepository
            .findById(request.getTrainingId())
            .orElseThrow(() -> new ResourceNotFoundException("TRAINING_NOT_FOUND"));

    // Training must be active
    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("TRAINING_MUST_BE_ACTIVE");
    }

    // Training must necessarily be of type ACCELERATED
    if (training.getTrainingType() != TrainingType.ACCELERATED) {
      throw new BusinessValidationException("TRAINING_TYPE_MUST_BE_ACCELERATED");
    }

    // Dynamic SKU generation: {TRAINING_CODE}-{YY}{MM}-S{SEQ}
    String uniqueCode = generatePromotionCode(training, request.getStartDate());

    // Mapping and forcing system rules
    AcceleratedPromotion promotion = mapper.toEntity(request);
    promotion.setTraining(training);
    promotion.setCode(uniqueCode);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setDurationValue(training.getDurationValue());
    promotion.setDurationUnit(training.getDurationUnit());

    return promotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public PageResponse<AcceleratedPromotionResponse> getAllPaged(int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdDate").descending());
    Page<AcceleratedPromotion> pageResult = acceleratedPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public AcceleratedPromotionResponse getById(Long id) {
    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  @Transactional
  public Long update(Long id, AcceleratedPromotionRequest request) {

    // Retrieve existing entity
    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    // Business rule: Cannot be modified if COMPLETED or CANCELLED
    if (promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    }

    // Business rule: If enrolled > 0, prohibition to modify fees
    if (promotion.getEnrollmentCount() > 0) {
      boolean isRegistrationFeeChanged =
          request.getRegistrationFee().compareTo(promotion.getRegistrationFee()) != 0;
      boolean isTuitionFeeChanged =
          request.getTuitionFee().compareTo(promotion.getTuitionFee()) != 0;

      if (isRegistrationFeeChanged || isTuitionFeeChanged) {
        throw new BusinessValidationException("CANNOT_MODIFY_FEES_WITH_ACTIVE_ENROLLMENTS");
      }
    }

    // Business rule: If IN_PROGRESS, formal prohibition to change startDate
    if (promotion.getStatus() == PromotionStatus.IN_PROGRESS) {
      if (!request.getStartDate().isEqual(promotion.getStartDate())) {
        throw new BusinessValidationException("CANNOT_MODIFY_START_DATE_WHEN_IN_PROGRESS");
      }
    }

    // Apply allowed modifications via MapStruct
    mapper.updateEntityFromRequest(request, promotion);

    // Return the response
    return promotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public List<AcceleratedPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    Sort sort = Sort.by(Sort.Direction.DESC, "startDate");
    List<AcceleratedPromotion> promotions;

    if (limit != null && limit > 0) {
      // DB optimization: we only request 'limit' results
      Pageable pageable = PageRequest.of(0, limit, sort);
      promotions = acceleratedPromotionRepository.findByStatus(status, pageable).getContent();
    } else {
      // Retrieves everything
      promotions = acceleratedPromotionRepository.findByStatus(status, sort);
    }

    return promotions.stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public void changeStatus(Long id, PromotionStatus status) {

    AcceleratedPromotion promotion =
        acceleratedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    PromotionStatus currentStatus = promotion.getStatus();

    // If status is identical, return directly (idempotent)
    if (currentStatus == status) {
      return;
    }

    // Check business transition rules using Rich Enum
    if (!currentStatus.canTransitionTo(status)) {
      throw new BusinessValidationException("INVALID_STATUS_TRANSITION");
    }

    promotion.setStatus(status);
    promotionRepository.save(promotion);
  }

  private String generatePromotionCode(Training training, LocalDate startDate) {
    String trainingCode = training.getCode().trim().toUpperCase();
    String dateSuffix = startDate.format(DateTimeFormatter.ofPattern("yyMM"));
    String baseCodePrefix = String.format("%s-%s-S", trainingCode, dateSuffix);

    long existingCount = promotionRepository.countByCodeStartingWithIgnoreCase(baseCodePrefix);
    long seq = existingCount + 1;

    String generatedCode = String.format("%s%02d", baseCodePrefix, seq);
    while (promotionRepository.existsByCodeIgnoreCase(generatedCode)) {
      seq++;
      generatedCode = String.format("%s%02d", baseCodePrefix, seq);
    }

    return generatedCode;
  }
}
