package com.tiba.pts.modules.trainingsession.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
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
import com.tiba.pts.modules.trainingsession.dto.response.AccreditedPromotionStatsResponse;
import com.tiba.pts.modules.trainingsession.dto.response.OngoingPromotionResponse;
import com.tiba.pts.modules.trainingsession.mapper.AccreditedPromotionMapper;
import com.tiba.pts.modules.trainingsession.repository.AccreditedPromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import com.tiba.pts.modules.trainingsession.repository.projection.PromotionStatusStatsProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccreditedPromotionService {

  private final AccreditedPromotionRepository accreditedPromotionRepository;
  private final AccreditedPromotionMapper mapper;
  private final TrainingRepository trainingRepository;
  private final AcademicYearRepository academicYearRepository;
  private final PromotionRepository promotionRepository;

  @Transactional
  public Long createAccreditedPromotion(AccreditedPromotionRequest request) {

    // Verify if the training exists
    Training training =
        trainingRepository
            .findById(request.getTrainingId())
            .orElseThrow(() -> new ResourceNotFoundException("TRAINING_NOT_FOUND"));

    // Verify if the academic year exists
    AcademicYear academicYear =
        academicYearRepository
            .findById(request.getAcademicYearId())
            .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));

    // Verify the academic year status
    if (academicYear.getStatus() != YearStatus.PLANNED
        && academicYear.getStatus() != YearStatus.ENROLLMENT
        && academicYear.getStatus() != YearStatus.IN_PROGRESS) {
      throw new BusinessValidationException("ACADEMIC_YEAR_MUST_BE_ACTIVE");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // Verify consistency between registration deadline and academic year start date
    if (academicYear.getStartDate() != null
        && request.getRegistrationDeadline() != null
        && request.getRegistrationDeadline().isAfter(academicYear.getStartDate())) {
      throw new BusinessValidationException(
          "REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");
    }

    // Verify the training type
    if (training.getTrainingType() != TrainingType.ACCREDITED) {
      throw new BusinessValidationException("TRAINING_MUST_BE_ACCREDITED_TYPE");
    }

    // Verify the training status (must be ACTIVE)
    if (training.getStatus() != TrainingStatus.ACTIVE) {
      throw new BusinessValidationException("TRAINING_MUST_BE_ACTIVE");
    }

    // Verify uniqueness of name for this training and academic year
    if (accreditedPromotionRepository.existsByTrainingIdAndAcademicYearIdAndNameIgnoreCase(
        training.getId(), academicYear.getId(), request.getName())) {
      throw new EntityAlreadyExistsException(
          "ACCREDITED_PROMOTION_NAME_ALREADY_EXISTS_FOR_THIS_YEAR");
    }

    // Dynamic Code generation ({TRAINING_CODE}-{YY1}{YY2}-P{SEQ})
    String generatedCode = generatePromotionCode(training, academicYear);

    // Mapping (Using MapStruct)
    AccreditedPromotion promotion = mapper.toEntity(request);

    // Attaching relationships & dates
    promotion.setTraining(training);
    promotion.setAcademicYear(academicYear);
    promotion.setStartDate(academicYear.getStartDate());
    promotion.setEndDate(academicYear.getEndDate());
    promotion.setCode(generatedCode);

    // Force default business values (Same status as AcademicYear)
    promotion.setStatus(PromotionStatus.valueOf(academicYear.getStatus().name()));
    promotion.setEnrollmentCount(0);

    // Save
    AccreditedPromotion savedPromotion = accreditedPromotionRepository.save(promotion);

    return savedPromotion.getId();
  }

  @Transactional(readOnly = true)
  public PageResponse<AccreditedPromotionResponse> getAllPaged(int page, int size) {
    Pageable pageable = PageRequest.of(page, size, Sort.by("createdDate").descending());
    Page<AccreditedPromotion> pageResult = accreditedPromotionRepository.findAll(pageable);
    return PageResponse.of(pageResult, mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public AccreditedPromotionResponse getById(Long id) {
    AccreditedPromotion promotion =
        accreditedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));
    return mapper.toResponse(promotion);
  }

  @Transactional
  public void updateAccreditedPromotion(Long id, AccreditedPromotionUpdateRequest request) {

    // Retrieve the entity
    AccreditedPromotion promotion =
        accreditedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    // THE SAFEGUARD (The Read-Only rule)
    if (promotion.getStatus() == PromotionStatus.COMPLETED
        || promotion.getStatus() == PromotionStatus.CANCELLED) {
      throw new BusinessValidationException("CANNOT_CHANGE");
    }

    if (promotion.getAcademicYear() != null && Boolean.TRUE.equals(promotion.getAcademicYear().getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // Pricing Rule: Forbidden to modify if enrollments are ongoing
    if (promotion.getEnrollmentCount() > 0
        && request.registrationFee().compareTo(promotion.getRegistrationFee()) != 0) {
      throw new BusinessValidationException(
          "CANNOT_CHANGE_REGISTRATION_FEE_WITH_ACTIVE_ENROLLMENTS");
    }
    if (promotion.getEnrollmentCount() > 0
        && request.tuitionFee().compareTo(promotion.getTuitionFee()) != 0) {
      throw new BusinessValidationException("CANNOT_CHANGE_TUITION_FEE_WITH_ACTIVE_ENROLLMENTS");
    }

    // Anti-Eviction Rule: Capacity
    if (request.capacity() < promotion.getEnrollmentCount()) {
      throw new BusinessValidationException("CAPACITY_CANNOT_BE_LESS_THAN_ENROLLMENT_COUNT");
    }

    // Date Rule: Registration deadline must not be after start date
    if (promotion.getStartDate() != null
        && request.registrationDeadline() != null
        && request.registrationDeadline().isAfter(promotion.getStartDate())) {
      throw new BusinessValidationException(
          "REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE");
    }

    // Update via MapStruct (which will now copy the registration dates)
    mapper.updateEntity(request, promotion);
  }

  @Transactional(readOnly = true)
  public List<AccreditedPromotionResponse> getPromotionsByStatus(
      PromotionStatus status, Integer limit) {
    Sort sort = Sort.by(Sort.Direction.DESC, "startDate");
    List<AccreditedPromotion> promotions;

    if (limit != null && limit > 0) {
      Pageable pageable = PageRequest.of(0, limit, sort);
      promotions = accreditedPromotionRepository.findByStatus(status, pageable).getContent();
    } else {
      promotions = accreditedPromotionRepository.findByStatus(status, sort);
    }

    return promotions.stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public void changeStatus(Long id, PromotionStatus newStatus) {
    AccreditedPromotion promotion =
        accreditedPromotionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    PromotionStatus currentStatus = promotion.getStatus();

    // If status is identical, return directly (idempotent)
    if (currentStatus == newStatus) {
      return;
    }

    // Check business transition rules using Rich Enum
    if (!currentStatus.canTransitionTo(newStatus)) {
      throw new BusinessValidationException("INVALID_STATUS_TRANSITION");
    }

    promotion.setStatus(newStatus);
    accreditedPromotionRepository.save(promotion);
  }

  @Transactional
  public void syncStatusWithAcademicYear(Long yearId, YearStatus newYearStatus) {
    PromotionStatus targetStatus = PromotionStatus.valueOf(newYearStatus.name());
    accreditedPromotionRepository.updateStatusByAcademicYearId(targetStatus, yearId);
  }

  @Transactional
  public void syncDatesWithAcademicYear(Long yearId, LocalDate newStartDate, LocalDate newEndDate) {

    // Safeguard: verify that the new end date does not precede a registration deadline
    accreditedPromotionRepository
        .findMaxRegistrationDeadlineByAcademicYearId(yearId)
        .ifPresent(
            maxDeadline -> {
              if (newEndDate.isBefore(maxDeadline)) {
                throw new BusinessValidationException(
                    "CANNOT_SHRINK_YEAR_BEFORE_PROMOTION_REGISTRATION_DEADLINE");
              }
            });

    accreditedPromotionRepository.updateDatesByAcademicYearId(newStartDate, newEndDate, yearId);
  }

  @Transactional(readOnly = true)
  public List<AccreditedPromotionStatsResponse> getPromotionStatistics() {

    List<PromotionStatus> targetStatuses =
        List.of(
            PromotionStatus.PLANNED,
            PromotionStatus.ENROLLMENT,
            PromotionStatus.IN_PROGRESS,
            PromotionStatus.CLOSING);

    // Optimized retrieval in a single query
    List<PromotionStatusStatsProjection> projections =
        accreditedPromotionRepository.getStatsByStatuses(targetStatuses);

    // EnumMap
    Map<PromotionStatus, PromotionStatusStatsProjection> statsMap =
        new EnumMap<>(PromotionStatus.class);
    for (PromotionStatusStatsProjection proj : projections) {
      statsMap.put(proj.getStatus(), proj);
    }

    // Building the final response, with safe handling of empty statuses
    return targetStatuses.stream()
        .map(
            status -> {
              PromotionStatusStatsProjection proj = statsMap.get(status);
              long count = (proj != null) ? proj.getPromotionCount() : 0L;
              long enrollments = (proj != null) ? proj.getTotalEnrollments() : 0L;

              return new AccreditedPromotionStatsResponse(status, count, enrollments);
            })
        .toList();
  }

  /**
   * Retrieves the list of promotions with ENROLLMENT and IN_PROGRESS statuses. Returns a
   * lightweight version (OngoingPromotionResponse).
   *
   * @param limit The maximum number of elements to return (can be null)
   * @return List of OngoingPromotionResponse
   */
  @Transactional(readOnly = true)
  public List<OngoingPromotionResponse> getOngoingPromotions(Integer limit) {
    List<PromotionStatus> targetStatuses =
        List.of(PromotionStatus.ENROLLMENT, PromotionStatus.IN_PROGRESS);

    Sort sort = Sort.by(Sort.Direction.DESC, "startDate");
    List<AccreditedPromotion> promotions;

    if (limit != null && limit > 0) {
      Pageable pageable = PageRequest.of(0, limit, sort);
      promotions =
          accreditedPromotionRepository.findByStatusIn(targetStatuses, pageable).getContent();
    } else {
      promotions = accreditedPromotionRepository.findByStatusIn(targetStatuses, sort);
    }

    // Using MapStruct to transform into OngoingPromotionResponse
    return promotions.stream().map(mapper::toOngoingResponse).toList();
  }

  private String generatePromotionCode(Training training, AcademicYear academicYear) {
    String label = academicYear.getLabel();
    if (label == null || !label.matches("^\\d{4}-\\d{4}$")) {
      throw new BusinessValidationException("ACADEMIC_YEAR_INVALID_LABEL_FORMAT");
    }

    String[] parts = label.split("-");
    String yy1 = parts[0].substring(parts[0].length() - 2);
    String yy2 = parts[1].substring(parts[1].length() - 2);
    String yearSuffix = yy1 + yy2;

    String trainingCode = training.getCode().toUpperCase().trim();
    String baseCodePrefix = String.format("%s-%s-P", trainingCode, yearSuffix);

    long existingCount =
        accreditedPromotionRepository.countByTrainingAndAcademicYear(
            training.getId(), academicYear.getId());
    long seq = existingCount + 1;

    String generatedCode = String.format("%s%02d", baseCodePrefix, seq);
    while (promotionRepository.existsByCodeIgnoreCase(generatedCode)) {
      seq++;
      generatedCode = String.format("%s%02d", baseCodePrefix, seq);
    }

    return generatedCode;
  }

  @Transactional(readOnly = true)
  public boolean hasPromotionsForAcademicYear(Long academicYearId) {
    return accreditedPromotionRepository.existsByAcademicYearId(academicYearId);
  }
}
