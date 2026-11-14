package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.dto.PageResponse;
import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Holiday;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.AcademicYearRequest;
import com.tiba.pts.modules.academicyear.dto.response.AcademicCalendarResponse;
import com.tiba.pts.modules.academicyear.dto.response.AcademicYearResponse;
import com.tiba.pts.modules.academicyear.dto.response.ActiveAcademicYearResponse;
import com.tiba.pts.modules.academicyear.dto.response.PublicAcademicYearResponse;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AcademicYearService {

  private final AcademicYearRepository academicYearRepository;
  private final AcademicYearMapper academicYearMapper;
  private final PeriodRepository periodRepository;
  private final HolidayRepository holidayRepository;
  private final ExamSessionRepository examSessionRepository;
  private final AccreditedPromotionService accreditedPromotionService;

  /** Creates a new academic year. */
  @Transactional
  public Long createAcademicYear(AcademicYearRequest request) {
    validateAcademicYear(request);
    AcademicYear academicYear = academicYearMapper.toEntity(request);
    academicYear.setIsLocked(false);
    academicYear.setIsDefault(false);
    academicYear.setStatus(YearStatus.PLANNED);
    return academicYearRepository.save(academicYear).getId();
  }

  /** Retrieves a paginated list of academic years. */
  @Transactional(readOnly = true)
  public PageResponse<AcademicYearResponse> getAllPaged(int page, int size) {
    int safePage = Math.max(page, 0);
    int safeSize = (size <= 0) ? 10 : Math.min(size, 100);
    Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("startDate").descending());
    Page<AcademicYear> pageResult = academicYearRepository.findAll(pageable);
    return PageResponse.of(pageResult, academicYearMapper::toResponse);
  }

  /** Updates an existing academic year. */
  @Transactional
  public Long updateAcademicYear(Long id, AcademicYearRequest request) {
    AcademicYear existingYear = getOrThrow(id);

    // 1. Lock check
    if (Boolean.TRUE.equals(existingYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_BE_UPDATED_LOCKED");
    }

    YearStatus status = existingYear.getStatus();

    // 2. Strictly forbidden in CLOSING or COMPLETED status
    if (status == YearStatus.CLOSING || status == YearStatus.COMPLETED) {
      throw new BusinessValidationException("UPDATE_FORBIDDEN_FOR_CURRENT_STATUS");
    }

    // 3. In-memory change detection
    boolean labelChanged = !existingYear.getLabel().equals(request.label());
    boolean startDateChanged = !existingYear.getStartDate().equals(request.startDate());
    boolean endDateChanged = !existingYear.getEndDate().equals(request.endDate());
    boolean datesChanged = startDateChanged || endDateChanged;

    // If nothing changed, return immediately (0 additional SQL queries)
    if (!labelChanged && !datesChanged) {
      return existingYear.getId();
    }

    // 4. Rules for LABEL changes
    if (labelChanged) {
      if (status == YearStatus.ENROLLMENT) {
        throw new BusinessValidationException("LABEL_NOT_MODIFIABLE_WHEN_ENROLLMENT");
      }
      if (status == YearStatus.IN_PROGRESS) {
        throw new BusinessValidationException("LABEL_NOT_MODIFIABLE_WHEN_IN_PROGRESS");
      }
      // In PLANNED status: verify that the new label is not already taken
      if (academicYearRepository.existsByLabelIgnoreCase(request.label())) {
        throw new EntityAlreadyExistsException("ACADEMIC_YEAR_LABEL_ALREADY_EXISTS");
      }
    }

    // 5. Rules for DATE changes
    if (datesChanged) {
      if (status == YearStatus.IN_PROGRESS && startDateChanged) {
        throw new BusinessValidationException("START_DATE_NOT_MODIFIABLE_WHEN_IN_PROGRESS");
      }

      // Shrinkage protection against child entities (Periods, Holidays, Sessions)
      validateShrinkageProtection(existingYear, request.startDate(), request.endDate());

      // Overlap check against other academic years
      if (academicYearRepository.existsOverlappingDates(
          request.startDate(), request.endDate(), id)) {
        throw new EntityAlreadyExistsException("ACADEMIC_YEAR_DATES_OVERLAP");
      }
    }

    // 6. Mapping and Save
    academicYearMapper.updateEntityFromRequest(request, existingYear);
    AcademicYear savedYear = academicYearRepository.save(existingYear);

    // 7. Synchronize attached promotions if dates changed
    if (datesChanged) {
      accreditedPromotionService.syncDatesWithAcademicYear(
          savedYear.getId(), savedYear.getStartDate(), savedYear.getEndDate());
    }

    return savedYear.getId();
  }

  /** Retrieves an academic year by its ID. */
  @Transactional(readOnly = true)
  public AcademicYearResponse getById(Long id) {
    return academicYearRepository
        .findById(id)
        .map(academicYearMapper::toResponse)
        .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));
  }

  /** Deletes an academic year by its ID. */
  @Transactional
  public void deleteAcademicYear(Long id) {
    AcademicYear academicYear = getOrThrow(id);

    if (academicYear.getStatus() != YearStatus.PLANNED
        || Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_DELETE");
    }

    if (periodRepository.existsByAcademicYearId(id)) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_DELETE_HAS_PERIODS");
    }

    if (holidayRepository.existsByAcademicYearId(id)) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_DELETE_HAS_HOLIDAYS");
    }

    if (accreditedPromotionService.hasPromotionsForAcademicYear(id)) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_BE_DELETED_HAS_PROMOTIONS");
    }

    academicYearRepository.delete(academicYear);
  }

  /** Sets the specified academic year as the default one. */
  @Transactional
  public void setDefaultAcademicYear(Long id) {
    // Retrieve the new target year
    AcademicYear targetYear = getOrThrow(id);

    // Check if TargetYear is already the default
    if (Boolean.TRUE.equals(targetYear.getIsDefault())) {
      return;
    }

    // Check targetYear status
    YearStatus status = targetYear.getStatus();
    if (status == YearStatus.COMPLETED || status == YearStatus.PLANNED) {
      throw new BusinessValidationException("CANNOT_SET_DEFAULT_FOR_CLOSED_OR_PLANNED_YEAR");
    }

    // Look for current default year and revoke it
    academicYearRepository
        .findByIsDefaultTrue()
        .ifPresent(oldYear -> {
          oldYear.setIsDefault(false);
          academicYearRepository.save(oldYear);
        });

    // Apply the new status
    targetYear.setIsDefault(true);
    academicYearRepository.save(targetYear);
  }

  /** Changes the lifecycle status of an academic year. */
  @Transactional
  public void changeStatus(Long id, YearStatus newStatus) {
    AcademicYear targetYear = getOrThrow(id);

    // do nothing if the status is already correct
    if (targetYear.getStatus() == newStatus) {
      return;
    }

    // Routing to specific transition logic
    switch (newStatus) {
      case ENROLLMENT -> processEnrollmentTransition(targetYear);
      case IN_PROGRESS -> processInProgressTransition(targetYear);
      case CLOSING -> processClosingTransition(targetYear);
      case COMPLETED -> processCompletedTransition(targetYear);
      default -> throw new BusinessValidationException("INVALID_STATUS_TRANSITION");
    }
    academicYearRepository.save(targetYear);

    accreditedPromotionService.syncStatusWithAcademicYear(id, newStatus);
  }

  /** Toggles the lock status of an academic year. */
  @Transactional
  public void toggleLock(Long id) {
    AcademicYear targetYear = getOrThrow(id);

    // TOTAL PROHIBITION if the year is in DRAFT (PLANNED)
    if (targetYear.getStatus() == YearStatus.PLANNED) {
      throw new BusinessValidationException("ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_IN_DRAFT");
    }

    // TOTAL PROHIBITION if the year is closing or completed
    if (targetYear.getStatus() == YearStatus.CLOSING
        || targetYear.getStatus() == YearStatus.COMPLETED) {
      throw new BusinessValidationException(
          "ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_WHEN_CLOSING_OR_COMPLETED");
    }

    // Toggle: Reverse current boolean value safely avoiding NPE
    boolean isCurrentlyLocked = Boolean.TRUE.equals(targetYear.getIsLocked());
    targetYear.setIsLocked(!isCurrentlyLocked);

    // Save (always explicit as a best practice)
    academicYearRepository.save(targetYear);
  }

  /** Returns the list of all "open" academic years (Excludes CLOSING and COMPLETED). */
  @Transactional(readOnly = true)
  public List<AcademicYearResponse> getOpenAcademicYears() {

    List<YearStatus> excludedStatuses = List.of(YearStatus.CLOSING, YearStatus.COMPLETED);

    return academicYearRepository.findByStatusNotInOrderByStartDateDesc(excludedStatuses).stream()
        .map(academicYearMapper::toResponse)
        .toList();
  }

  /** Returns the currently ongoing academic year (IN_PROGRESS) */
  @Transactional(readOnly = true)
  public ActiveAcademicYearResponse getCurrentAcademicYear() {

    AcademicYear year =
        academicYearRepository
            .findByStatus(YearStatus.IN_PROGRESS)
            .orElseThrow(() -> new ResourceNotFoundException("NO_YEAR_CURRENTLY_IN_PROGRESS"));

    LocalDate today = LocalDate.now();

    // Overall Year Statistics
    long remainingDaysInYear = Math.max(0, ChronoUnit.DAYS.between(today, year.getEndDate()));
    long totalDaysInYear = ChronoUnit.DAYS.between(year.getStartDate(), year.getEndDate());
    long passedDaysInYear = ChronoUnit.DAYS.between(year.getStartDate(), today);
    int yearProgress = 0;
    if (totalDaysInYear > 0) {
      int calculatedYearProgress = (int) ((passedDaysInYear * 100.0) / totalDaysInYear);
      yearProgress = Math.min(100, Math.max(0, calculatedYearProgress));
    }

    // Period Statistics (Course period)
    String currentPeriodLabel = null;
    int periodProgress = 0;
    Long remainingDaysInCurrentPeriod = null;

    // Find the term/semester that is active today
    var currentPeriodOpt = periodRepository.findCurrentPeriodByYearId(year.getId(), today);

    if (currentPeriodOpt.isPresent()) {
      Period currentPeriod = currentPeriodOpt.get();
      currentPeriodLabel = currentPeriod.getLabel();

      // Days before the end of courses (End of the term)
      long remDays = ChronoUnit.DAYS.between(today, currentPeriod.getEndDate());
      remainingDaysInCurrentPeriod = Math.max(0, remDays);

      // Calculate progress percentage
      long totalDaysInPeriod =
          ChronoUnit.DAYS.between(currentPeriod.getStartDate(), currentPeriod.getEndDate());
      long passedDaysInPeriod = ChronoUnit.DAYS.between(currentPeriod.getStartDate(), today);

      if (totalDaysInPeriod > 0) {
        int calculatedProgress = (int) ((passedDaysInPeriod * 100.0) / totalDaysInPeriod);
        // Safety: Clamp percentage between 0 and 100
        periodProgress = Math.min(100, Math.max(0, calculatedProgress));
      }
    }

    // Build the response
    return academicYearMapper.toActiveResponse(
        year,
        remainingDaysInYear,
        yearProgress,
        currentPeriodLabel,
        periodProgress,
        remainingDaysInCurrentPeriod);
  }

  /** Returns the default academic year. */
  @Transactional(readOnly = true)
  public PublicAcademicYearResponse getDefaultAcademicYear() {
    return academicYearRepository
        .findByIsDefaultTrue()
        .map(academicYearMapper::toPublicResponse)
        .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));
  }

  /** Returns the full calendar for the default academic year. */
  @Transactional(readOnly = true)
  public AcademicCalendarResponse getDefaultAcademicCalendar() {
    AcademicYear defaultYear =
        academicYearRepository
            .findByIsDefaultTrue()
            .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));

    List<Period> periods =
        periodRepository.findByAcademicYearIdOrderByStartDateAsc(defaultYear.getId());
    List<Holiday> holidays =
        holidayRepository.findByAcademicYearIdOrderByStartDateAsc(defaultYear.getId());

    return academicYearMapper.toCalendarResponse(defaultYear, periods, holidays);
  }

  // ==========================================
  //            PRIVATE Functions
  // ==========================================

  /** Retrieves an academic year by its ID or throws ResourceNotFoundException. */
  private AcademicYear getOrThrow(Long id) {
    return academicYearRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_YEAR_NOT_FOUND"));
  }

  /** Validates business rules before creating a new academic year. */
  private void validateAcademicYear(AcademicYearRequest request) {
    // 1. Label uniqueness
    if (academicYearRepository.existsByLabelIgnoreCase(request.label())) {
      throw new EntityAlreadyExistsException("ACADEMIC_YEAR_LABEL_ALREADY_EXISTS");
    }

    // 2. Date overlap prevention
    if (academicYearRepository.existsOverlappingDates(
        request.startDate(), request.endDate(), null)) {
      throw new EntityAlreadyExistsException("ACADEMIC_YEAR_DATES_OVERLAP");
    }
  }

  /** Validates and applies the transition to ENROLLMENT status. */
  private void processEnrollmentTransition(AcademicYear existingYear) {
    // Target year must be in PLANNED status
    if (existingYear.getStatus() != YearStatus.PLANNED) {
      throw new BusinessValidationException("STATUS_MUST_BE_PLANNED_TO_START_ENROLLMENT");
    }

    // No other year should currently be in ENROLLMENT
    if (academicYearRepository.existsByStatus(YearStatus.ENROLLMENT)) {
      throw new BusinessValidationException("ANOTHER_YEAR_IS_ALREADY_IN_ENROLLMENT");
    }

    // Rule: Must have at least 1 Period
    List<Period> periods =
        periodRepository.findByAcademicYearIdOrderByStartDateAsc(existingYear.getId());
    if (periods == null || periods.isEmpty()) {
      throw new BusinessValidationException("ACADEMIC_YEAR_MUST_HAVE_PERIODS_FOR_ENROLLMENT");
    }

    // Rule: Every Period must have a MAIN session
    for (Period period : periods) {
      if (!examSessionRepository.existsByPeriodIdAndSessionType(period.getId(), SessionType.MAIN)) {
        throw new BusinessValidationException("EVERY_PERIOD_MUST_HAVE_MAIN_SESSION_FOR_ENROLLMENT");
      }
    }

    // Apply new rules (if coming from PLANNED, isLocked is false)
    existingYear.setStatus(YearStatus.ENROLLMENT);
    existingYear.setIsLocked(false);
  }

  /** Validates and applies the transition to IN_PROGRESS status. */
  private void processInProgressTransition(AcademicYear targetYear) {
    // Current status MUST be ENROLLMENT
    if (targetYear.getStatus() != YearStatus.ENROLLMENT) {
      throw new BusinessValidationException("STATUS_MUST_BE_ENROLLMENT_TO_START_PROGRESS");
    }

    // Uniqueness of IN_PROGRESS status
    if (academicYearRepository.existsByStatus(YearStatus.IN_PROGRESS)) {
      throw new BusinessValidationException("ANOTHER_YEAR_IS_ALREADY_IN_PROGRESS");
    }

    // Verify start date (startDate <= today)
    if (LocalDate.now().isBefore(targetYear.getStartDate())) {
      throw new BusinessValidationException("CANNOT_START_YEAR_BEFORE_START_DATE");
    }

    // Apply new status (preserves isLocked as specified)
    targetYear.setStatus(YearStatus.IN_PROGRESS);
    setDefaultAcademicYear(targetYear.getId());
  }

  /** Validates and applies the transition to CLOSING status. */
  private void processClosingTransition(AcademicYear targetYear) {
    // Current status MUST be IN_PROGRESS
    if (targetYear.getStatus() != YearStatus.IN_PROGRESS) {
      throw new BusinessValidationException("STATUS_MUST_BE_IN_PROGRESS_TO_START_CLOSING");
    }

    // Today's date must be strictly after the end date
    if (!LocalDate.now().isAfter(targetYear.getEndDate())) {
      throw new BusinessValidationException("CANNOT_CLOSE_YEAR_BEFORE_END_DATE");
    }

    // Apply new status and system LOCK
    targetYear.setStatus(YearStatus.CLOSING);
    targetYear.setIsLocked(true);

    // Cascade system LOCK to all child Periods and ExamSessions
    cascadeLockToPeriodsAndSessions(targetYear.getId());
  }

  /** Validates and applies the transition to COMPLETED status. */
  private void processCompletedTransition(AcademicYear targetYear) {
    // The year MUST be in CLOSING phase to be definitively completed
    if (targetYear.getStatus() != YearStatus.CLOSING) {
      throw new BusinessValidationException("STATUS_MUST_BE_CLOSING_TO_BE_CLOSED");
    }

    targetYear.setStatus(YearStatus.COMPLETED);
    targetYear.setIsLocked(true);

    // Cascade system LOCK to all child Periods and ExamSessions
    cascadeLockToPeriodsAndSessions(targetYear.getId());
  }

  /** Cascades the system lock to all child periods and exam sessions of an academic year. */
  private void cascadeLockToPeriodsAndSessions(Long academicYearId) {
    List<Period> periods = periodRepository.findByAcademicYearIdOrderByStartDateAsc(academicYearId);
    if (periods != null && !periods.isEmpty()) {
      for (Period period : periods) {
        period.setIsLocked(true);
        List<ExamSession> sessions =
            examSessionRepository.findByPeriodIdOrderByStartDateAsc(period.getId());
        if (sessions != null && !sessions.isEmpty()) {
          for (ExamSession session : sessions) {
            session.setIsLocked(true);
          }
          examSessionRepository.saveAll(sessions);
        } else if (period.getSessions() != null) {
          for (ExamSession session : period.getSessions()) {
            session.setIsLocked(true);
          }
        }
      }
      periodRepository.saveAll(periods);
    }
  }

  /**
   * Prevents shrinking the academic year date range if child entities (periods, holidays) fall
   * outside the new bounds.
   */
  private void validateShrinkageProtection(
      AcademicYear existingYear, LocalDate newStart, LocalDate newEnd) {

    Long yearId = existingYear.getId();

    // A. Check START bounds (MIN) only if startDate was moved forward
    if (newStart.isAfter(existingYear.getStartDate())) {

      periodRepository
          .findMinStartDateByAcademicYearId(yearId)
          .ifPresent(
              minStart -> {
                if (newStart.isAfter(minStart)) {
                  throw new BusinessValidationException("CANNOT_SHRINK_YEAR_BEFORE_FIRST_PERIOD");
                }
              });

      holidayRepository
          .findMinStartDateByAcademicYearId(yearId)
          .ifPresent(
              minStart -> {
                if (newStart.isAfter(minStart)) {
                  throw new BusinessValidationException("CANNOT_SHRINK_YEAR_BEFORE_FIRST_HOLIDAY");
                }
              });
    }

    // B. Check END bounds (MAX) only if endDate was moved backward
    if (newEnd.isBefore(existingYear.getEndDate())) {

      periodRepository
          .findMaxEndDateByAcademicYearId(yearId)
          .ifPresent(
              maxEnd -> {
                if (newEnd.isBefore(maxEnd)) {
                  throw new BusinessValidationException("CANNOT_SHRINK_YEAR_AFTER_LAST_PERIOD");
                }
              });

      holidayRepository
          .findMaxEndDateByAcademicYearId(yearId)
          .ifPresent(
              maxEnd -> {
                if (newEnd.isBefore(maxEnd)) {
                  throw new BusinessValidationException("CANNOT_SHRINK_YEAR_AFTER_LAST_HOLIDAY");
                }
              });
    }
  }
}
