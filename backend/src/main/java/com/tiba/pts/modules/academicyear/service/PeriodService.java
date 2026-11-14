package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.event.BeforePeriodDeleteEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.PeriodRequest;
import com.tiba.pts.modules.academicyear.dto.response.DefaultPeriodResponse;
import com.tiba.pts.modules.academicyear.dto.response.PeriodResponse;
import com.tiba.pts.modules.academicyear.mapper.PeriodMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.domain.entity.AccreditedPromotion;
import com.tiba.pts.modules.trainingsession.domain.entity.Promotion;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PeriodService {

  private final PeriodRepository periodRepository;
  private final AcademicYearRepository academicYearRepository;
  private final PeriodMapper periodMapper;
  private final PromotionRepository promotionRepository;
  private final ExamSessionRepository examSessionRepository;
  private final ApplicationEventPublisher eventPublisher;

  /** Creates a new academic period. */
  @Transactional
  public Long createPeriod(PeriodRequest request) {

    // Retrieve the Parent Year
    AcademicYear academicYear =
        academicYearRepository
            .findById(request.academicYearId())
            .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));

    // Check the Academic Year (The Parent)
    YearStatus yearStatus = academicYear.getStatus();
    if (yearStatus == YearStatus.CLOSING || yearStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_CLOSED");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // Inclusion Rule (The House Walls)
    LocalDate pStart = request.startDate();
    LocalDate pEnd = request.endDate();
    LocalDate yStart = academicYear.getStartDate();
    LocalDate yEnd = academicYear.getEndDate();

    if (pStart.isBefore(yStart) || pEnd.isAfter(yEnd)) {
      throw new BusinessValidationException("PERIOD_DATES_MUST_BE_WITHIN_ACADEMIC_YEAR_DATES");
    }

    // Label uniqueness within the year (Optional, but good for data integrity)
    if (periodRepository.existsByAcademicYearIdAndLabelIgnoreCase(
        academicYear.getId(), request.label())) {
      throw new EntityAlreadyExistsException("PERIOD_LABEL_ALREADY_EXISTS_IN_THIS_YEAR");
    }

    // Anti-Overlap Rule (Sibling Periods)
    if (periodRepository.existsOverlappingDates(academicYear.getId(), pStart, pEnd, null)) {
      throw new EntityAlreadyExistsException("PERIOD_DATES_OVERLAP_EXISTING_PERIOD");
    }

    // Mapping (Entity creation)
    Period period = periodMapper.toEntity(request);
    period.setAcademicYear(academicYear);
    period.setIsLocked(false);
    period.setOrderIndex(0);

    // Save the new period and recalculate chronological orderIndexes
    Period savedPeriod = periodRepository.save(period);
    recalculateAllOrderIndexes(academicYear.getId());

    return savedPeriod.getId();
  }

  /** Retrieves all periods for a given academic year, sorted chronologically. */
  @Transactional(readOnly = true)
  public List<PeriodResponse> getPeriodsByAcademicYear(Long academicYearId) {

    // Verify if the year exists to return a clean 404 error
    if (!academicYearRepository.existsById(academicYearId)) {
      throw new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND");
    }

    return periodRepository.findByAcademicYearIdOrderByStartDateAsc(academicYearId).stream()
        .map(periodMapper::toResponse)
        .toList();
  }

  /** Updates an existing academic period. */
  @Transactional
  public PeriodResponse updatePeriod(Long id, PeriodRequest request) {

    // Retrieve the existing period
    Period existingPeriod =
        periodRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PERIOD_NOT_FOUND"));

    // The infamous Lock check (Fail-fast)
    if (Boolean.TRUE.equals(existingPeriod.getIsLocked())) {
      throw new BusinessValidationException("CANNOT_UPDATE_LOCKED_PERIOD");
    }

    // Check the Parent Year (Moving to another year is forbidden)
    AcademicYear academicYear = existingPeriod.getAcademicYear();
    if (!academicYear.getId().equals(request.academicYearId())) {
      throw new BusinessValidationException("CANNOT_MOVE_PERIOD_TO_ANOTHER_ACADEMIC_YEAR");
    }

    YearStatus yearStatus = academicYear.getStatus();
    if (yearStatus == YearStatus.CLOSING || yearStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("UPDATE_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // Inclusion Rule (Parent year boundaries)
    LocalDate pStart = request.startDate();
    LocalDate pEnd = request.endDate();
    if (pStart.isBefore(academicYear.getStartDate()) || pEnd.isAfter(academicYear.getEndDate())) {
      throw new BusinessValidationException("PERIOD_DATES_MUST_BE_WITHIN_ACADEMIC_YEAR_DATES");
    }

    // Label uniqueness (excluding the current period)
    boolean labelExists =
        periodRepository.existsByLabelIgnoreCaseAndAcademicYearIdAndIdNot(
            request.label(), academicYear.getId(), id);
    if (labelExists) {
      throw new EntityAlreadyExistsException("PERIOD_LABEL_ALREADY_EXISTS_IN_THIS_YEAR");
    }

    // Anti-Overlap (excluding the current period)
    if (periodRepository.existsOverlappingDates(academicYear.getId(), pStart, pEnd, id)) {
      throw new EntityAlreadyExistsException("PERIOD_DATES_OVERLAP_EXISTING_PERIOD");
    }

    // Should we recalculate the order? (If the start date changes)
    boolean startDateChanged = !existingPeriod.getStartDate().equals(pStart);

    // Update via MapStruct
    periodMapper.updatePeriodFromRequest(request, existingPeriod);

    Period updatedPeriod = periodRepository.save(existingPeriod);

    // Smart recalculation of the order if the date has changed
    if (startDateChanged) {
      recalculateAllOrderIndexes(academicYear.getId());
    }

    return periodMapper.toResponse(updatedPeriod);
  }

  /** Deletes an academic period by its ID and readjusts subsequent order indexes. */
  @Transactional
  public void deletePeriod(Long id) {
    Period period =
        periodRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_PERIOD_NOT_FOUND"));

    AcademicYear year = period.getAcademicYear();
    if (Boolean.TRUE.equals(year != null ? year.getIsLocked() : null)
        || Boolean.TRUE.equals(period.getIsLocked())) {
      throw new BusinessValidationException("PERIOD_CANNOT_DELETE_LOCKED");
    }

    if (examSessionRepository.existsByPeriodId(id)) {
      throw new BusinessValidationException("PERIOD_CANNOT_BE_DELETED_HAS_EXAM_SESSIONS");
    }

    Long academicYearId = year != null ? year.getId() : null;

    // Hook for future modules (PromotionSubject, Schedule...)
    eventPublisher.publishEvent(new BeforePeriodDeleteEvent(id));

    // Safety net against SQL 500 errors
    try {
      periodRepository.delete(period);
      periodRepository.flush();
    } catch (DataIntegrityViolationException ex) {
      throw new BusinessValidationException("PERIOD_CANNOT_DELETE_IN_USE");
    }

    // Recalculate chronological orderIndexes for remaining periods (1, 2, 3...)
    recalculateAllOrderIndexes(academicYearId);
  }

  /** Toggles the lock state (isLocked) of a period. */
  @Transactional
  public void togglePeriodLock(Long id) {
    // 1. Retrieve the period
    Period period =
        periodRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("PERIOD_NOT_FOUND"));

    YearStatus parentStatus = period.getAcademicYear().getStatus();

    if (parentStatus == YearStatus.PLANNED || parentStatus == YearStatus.ENROLLMENT) {
      throw new BusinessValidationException("CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT");
    }

    if (parentStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("CANNOT_UNLOCK_PERIOD_OF_COMPLETED_YEAR");
    }

    boolean isCurrentlyLocked = Boolean.TRUE.equals(period.getIsLocked());

    if (!isCurrentlyLocked) {
      if (period.getEndDate().isAfter(LocalDate.now())) {
        throw new BusinessValidationException("CANNOT_LOCK_PERIOD_BEFORE_ITS_END_DATE");
      }
      period.setIsLocked(true);

      // Cascade lock to all child ExamSessions
      List<ExamSession> sessions =
          examSessionRepository.findByPeriodIdOrderByStartDateAsc(period.getId());
      if (sessions != null && !sessions.isEmpty()) {
        for (ExamSession session : sessions) {
          session.setIsLocked(true);
        }
        examSessionRepository.saveAll(sessions);
      }
    } else {
      period.setIsLocked(false);
    }

    // Save
    periodRepository.save(period);
  }

  /** Retrieves all periods for the academic year associated with an accredited promotion. */
  @Transactional(readOnly = true)
  public List<PeriodResponse> getPeriodsByPromotion(Long promotionId) {

    // Retrieve and verify the existence of the Promotion
    Promotion promotion =
        promotionRepository
            .findById(promotionId)
            .orElseThrow(() -> new ResourceNotFoundException("PROMOTION_NOT_FOUND"));

    // Safeguard: Only accredited promotions have an academic year and periods
    if (!(promotion instanceof AccreditedPromotion accreditedPromotion)) {
      throw new BusinessValidationException("PROMOTION_MUST_BE_ACCREDITED_TO_HAVE_PERIODS");
    }

    // Extract the academic year ID
    Long academicYearId = accreditedPromotion.getAcademicYear().getId();

    // Retrieve sorted periods and map to response DTO
    return periodRepository.findByAcademicYearIdOrderByStartDateAsc(academicYearId).stream()
        .map(periodMapper::toResponse)
        .toList();
  }

  /** Retrieves lightweight period summaries for the default academic year. */
  @Transactional(readOnly = true)
  public List<DefaultPeriodResponse> getPeriodsOfDefaultAcademicYear() {
    List<Period> periods = periodRepository.findAllByAcademicYearIsDefaultTrue();
    return periodMapper.toDefaultResponseList(periods);
  }

  // ==========================================
  //            PRIVATE Functions
  // ==========================================

  /** Recalculates all orderIndexes of an academic year in chronological order. */
  private void recalculateAllOrderIndexes(Long academicYearId) {
    if (academicYearId == null) {
      return;
    }
    List<Period> allPeriods =
        periodRepository.findByAcademicYearIdOrderByStartDateAsc(academicYearId);
    int index = 1;
    for (Period period : allPeriods) {
      period.setOrderIndex(index++);
    }
    periodRepository.saveAll(allPeriods);
  }
}
