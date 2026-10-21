package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.specialty.domain.entity.Training;
import com.tiba.pts.modules.specialty.domain.enums.TrainingStatus;
import com.tiba.pts.modules.specialty.domain.enums.TrainingType;
import com.tiba.pts.modules.specialty.repository.TrainingRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.ContinuousPromotion;
import com.tiba.pts.modules.trainingsession.domain.enums.PromotionStatus;
import com.tiba.pts.modules.trainingsession.dto.request.ContinuousPromotionRequest;
import com.tiba.pts.modules.trainingsession.dto.response.ContinuousPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.ContinuousPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.ContinuousPromotionRepository;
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
public class ContinuousPromotionService {

  private final ContinuousPromotionRepository continuousPromotionRepository;
  private final ContinuousPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final PromotionRepository promotionRepository;

  @Transactional
  public Long create(ContinuousPromotionRequest request) {
    if (continuousPromotionRepository.existsByNameIgnoreCase(request.getName())) {
      throw new EntityAlreadyExistsException("PROMOTION_NAME_ALREADY_EXISTS");
    }

    Training training =
        trainingRepository
            .findById(request.getTrainingId())
            .orElseThrow(() -> new ResourceNotFoundException("TRAINING_NOT_FOUND"));

    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("TRAINING_MUST_BE_ACTIVE");
    }

    if (training.getTrainingType() != TrainingType.CONTINUOUS) {
      throw new BusinessValidationException("TRAINING_TYPE_MUST_BE_CONTINUOUS");
    }

    // Dynamic SKU generation: {TRAINING_CODE}-{YY}{MM}-S{SEQ}
    String uniqueCode = generatePromotionCode(training, request.getStartDate());

    ContinuousPromotion promotion = mapper.toEntity(request);
    promotion.setTraining(training);
    promotion.setCode(uniqueCode);
    promotion.setStatus(PromotionStatus.PLANNED);
    promotion.setEnrollmentCount(0);
    promotion.setDurationValue(training.getDurationValue());
    promotion.setDurationUnit(training.getDurationUnit());

    return continuousPromotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public PageResponse<ContinuousPromotionResponse> getAllPaged(int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdDate").descending());
    Page<ContinuousPromotion> pageResult = continuousPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public ContinuousPromotionResponse getById(Long id) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  @Transactional
  public Long update(Long id, ContinuousPromotionRequest request) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    if (!promotion.getName().equalsIgnoreCase(request.getName())
        && continuousPromotionRepository.existsByNameIgnoreCase(request.getName())) {
      throw new EntityAlreadyExistsException("PROMOTION_NAME_ALREADY_EXISTS");
    }

    if (promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("PROMOTION_CANNOT_BE_MODIFIED_IN_CURRENT_STATUS");
    }

    if (promotion.getEnrollmentCount() > 0) {
      boolean isRegistrationFeeChanged =
          request.getRegistrationFee().compareTo(promotion.getRegistrationFee()) != 0;
      boolean isTuitionFeeChanged =
          request.getTuitionFee().compareTo(promotion.getTuitionFee()) != 0;

      if (isRegistrationFeeChanged || isTuitionFeeChanged) {
        throw new BusinessValidationException("CANNOT_MODIFY_FEES_WITH_ACTIVE_ENROLLMENTS");
      }
    }

    if (promotion.getStatus() == PromotionStatus.IN_PROGRESS
        && !request.getStartDate().isEqual(promotion.getStartDate())) {
      throw new BusinessValidationException("CANNOT_MODIFY_START_DATE_WHEN_IN_PROGRESS");
    }

    mapper.updateEntityFromRequest(request, promotion);

    return continuousPromotionRepository.save(promotion).getId();
  }

  @Transactional(readOnly = true)
  public List<ContinuousPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    Sort sort = Sort.by(Sort.Direction.DESC, "startDate");
    List<ContinuousPromotion> promotions;

    if (limit != null && limit > 0) {
      Pageable pageable = PageRequest.of(0, limit, sort);
      promotions = continuousPromotionRepository.findByStatus(status, pageable).getContent();
    } else {
      promotions = continuousPromotionRepository.findByStatus(status, sort);
    }

    return promotions.stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public void changeStatus(Long id, PromotionStatus status) {
    ContinuousPromotion promotion =
        continuousPromotionRepository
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
    continuousPromotionRepository.save(promotion);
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
