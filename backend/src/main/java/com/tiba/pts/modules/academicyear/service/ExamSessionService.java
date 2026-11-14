package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.event.BeforeExamSessionDeleteEvent;
import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.dto.response.ExamSessionResponse;
import com.tiba.pts.modules.academicyear.mapper.ExamSessionMapper;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExamSessionService {

  private final ExamSessionRepository examSessionRepository;
  private final PeriodRepository periodRepository;
  private final ExamSessionMapper examSessionMapper;
  private final ApplicationEventPublisher eventPublisher;

  /** Creates a new exam session for a period. */
  @Transactional
  public Long createExamSession(ExamSessionRequest request) {
    // Retrieve the Period and its Academic Year
    Period period =
        periodRepository
            .findById(request.periodId())
            .orElseThrow(() -> new ResourceNotFoundException("PERIOD_NOT_FOUND"));

    AcademicYear academicYear = period.getAcademicYear();

    // Check the academic year status
    YearStatus yearStatus = academicYear.getStatus();
    if (yearStatus == YearStatus.CLOSING || yearStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // The period must not be locked for a MAIN session
    if (request.sessionType() == SessionType.MAIN && Boolean.TRUE.equals(period.getIsLocked())) {
      throw new BusinessValidationException("CANNOT_CREATE_MAIN_SESSION_IN_LOCKED_PERIOD");
    }

    // Label uniqueness within the period
    if (examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), period.getId())) {
      throw new EntityAlreadyExistsException("EXAM_SESSION_LABEL_ALREADY_EXISTS_IN_THIS_PERIOD");
    }

    LocalDate reqStart = request.startDate();

    // Rules for the Main Session (MAIN)
    if (request.sessionType() == SessionType.MAIN) {

      // Uniqueness of the MAIN session
      if (examSessionRepository.existsByPeriodIdAndSessionType(period.getId(), SessionType.MAIN)) {
        throw new EntityAlreadyExistsException("MAIN_SESSION_ALREADY_EXISTS_FOR_THIS_PERIOD");
      }
    }
    // Rules for the Retake Session (RETAKE)
    else if (request.sessionType() == SessionType.RETAKE) {

      // Uniqueness of the RETAKE session
      if (examSessionRepository.existsByPeriodIdAndSessionType(
          period.getId(), SessionType.RETAKE)) {
        throw new EntityAlreadyExistsException("RETAKE_SESSION_ALREADY_EXISTS_FOR_THIS_PERIOD");
      }

      // The MAIN session MUST exist (retrieved to verify dates)
      ExamSession mainSession =
          examSessionRepository
              .findByPeriodIdAndSessionType(period.getId(), SessionType.MAIN)
              .orElseThrow(
                  () ->
                      new BusinessValidationException("CANNOT_CREATE_RETAKE_WITHOUT_MAIN_SESSION"));

      // The retake start date must be AFTER the main session end date
      if (!reqStart.isAfter(mainSession.getEndDate())) {
        throw new BusinessValidationException(
            "RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE");
      }
    }

    // Mapping, lock forcing, and save
    ExamSession session = examSessionMapper.toEntity(request);
    session.setPeriod(period);
    session.setIsLocked(false);

    return examSessionRepository.save(session).getId();
  }

  /** Retrieves all exam sessions for a given period, sorted chronologically. */
  @Transactional(readOnly = true)
  public List<ExamSessionResponse> getExamSessionsByPeriod(Long periodId) {

    if (!periodRepository.existsById(periodId)) {
      throw new ResourceNotFoundException("PERIOD_NOT_FOUND");
    }

    return examSessionRepository.findByPeriodIdOrderByStartDateAsc(periodId).stream()
        .map(examSessionMapper::toResponse)
        .toList();
  }

  /** Updates an existing exam session. */
  @Transactional
  public ExamSessionResponse updateExamSession(Long id, ExamSessionRequest request) {

    // Retrieve the Session (and deduce the Period and Year)
    ExamSession existingSession =
        examSessionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EXAM_SESSION_NOT_FOUND"));

    Period period = existingSession.getPeriod();
    AcademicYear academicYear = period.getAcademicYear();

    // Check if the Session itself is locked
    if (Boolean.TRUE.equals(existingSession.getIsLocked())) {
      throw new BusinessValidationException("CANNOT_UPDATE_LOCKED_EXAM_SESSION");
    }

    // Check if parent Period is locked
    if (Boolean.TRUE.equals(period.getIsLocked())) {
      throw new BusinessValidationException("CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD");
    }

    // Check the Academic Year status
    YearStatus yearStatus = academicYear.getStatus();
    if (yearStatus == YearStatus.CLOSING || yearStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("UPDATE_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED");
    }

    if (Boolean.TRUE.equals(academicYear.getIsLocked())) {
      throw new BusinessValidationException("ACADEMIC_YEAR_IS_LOCKED");
    }

    // Label uniqueness within the period (excluding current session)
    if (examSessionRepository.existsByLabelIgnoreCaseAndPeriodIdAndIdNot(
        request.label(), period.getId(), id)) {
      throw new EntityAlreadyExistsException("EXAM_SESSION_LABEL_ALREADY_EXISTS_IN_THIS_PERIOD");
    }

    if (request.sessionType() != existingSession.getSessionType()) {
      throw new BusinessValidationException("ACADEMIC_EXAM_SESSION_CANNOT_CHANGE_TYPE");
    }

    LocalDate reqStart = request.startDate();
    LocalDate reqEnd = request.endDate();

    // Update of a Main Session (MAIN)
    if (existingSession.getSessionType() == SessionType.MAIN) {

      // The Domino Effect: Check if there is a RETAKE session blocking the new end date
      examSessionRepository
          .findByPeriodIdAndSessionType(period.getId(), SessionType.RETAKE)
          .ifPresent(
              retakeSession -> {
                if (!reqEnd.isBefore(retakeSession.getStartDate())) {
                  throw new BusinessValidationException(
                      "MAIN_SESSION_END_DATE_MUST_BE_BEFORE_RETAKE_START_DATE");
                }
              });
    }
    // Update of a Retake Session (RETAKE)
    else if (existingSession.getSessionType() == SessionType.RETAKE) {

      // The Domino Effect: Check the existing MAIN session
      ExamSession mainSession =
          examSessionRepository
              .findByPeriodIdAndSessionType(period.getId(), SessionType.MAIN)
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "DATA_CORRUPTION: RETAKE_EXISTS_BUT_MAIN_IS_MISSING"));

      if (!reqStart.isAfter(mainSession.getEndDate())) {
        throw new BusinessValidationException(
            "RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE");
      }
    }

    // Apply modifications
    examSessionMapper.updateEntityFromRequest(request, existingSession);

    // Save
    ExamSession savedSession = examSessionRepository.save(existingSession);

    return examSessionMapper.toResponse(savedSession);
  }

  /** Deletes an exam session by its ID. */
  @Transactional
  public void deleteExamSession(Long id) {
    ExamSession session =
        examSessionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ACADEMIC_EXAM_SESSION_NOT_FOUND"));

    Period period = session.getPeriod();
    AcademicYear year = period != null ? period.getAcademicYear() : null;

    if (Boolean.TRUE.equals(year != null ? year.getIsLocked() : null)
        || Boolean.TRUE.equals(period != null ? period.getIsLocked() : null)
        || Boolean.TRUE.equals(session.getIsLocked())) {
      throw new BusinessValidationException("EXAM_SESSION_CANNOT_DELETE_LOCKED");
    }

    if (session.getSessionType() == SessionType.MAIN
        && period != null
        && examSessionRepository.existsByPeriodIdAndSessionType(
            period.getId(), SessionType.RETAKE)) {
      throw new BusinessValidationException(
          "ACADEMIC_EXAM_SESSION_CANNOT_DELETE_MAIN_WITH_RETAKE");
    }

    // Hook for future modules (ExamTimetable, Transcript...)
    eventPublisher.publishEvent(new BeforeExamSessionDeleteEvent(id));

    // Safety net against SQL 500 errors
    try {
      examSessionRepository.delete(session);
      examSessionRepository.flush();
    } catch (DataIntegrityViolationException ex) {
      throw new BusinessValidationException("EXAM_SESSION_CANNOT_DELETE_IN_USE");
    }
  }

  /** Toggles the lock state (isLocked) of an exam session. */
  @Transactional
  public void toggleSessionLock(Long id) {
    // Retrieve the session
    ExamSession session =
        examSessionRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EXAM_SESSION_NOT_FOUND"));

    Period period = session.getPeriod();
    YearStatus parentStatus = period.getAcademicYear().getStatus();

    if (parentStatus == YearStatus.PLANNED || parentStatus == YearStatus.ENROLLMENT) {
      throw new BusinessValidationException("CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT");
    }

    if (parentStatus == YearStatus.COMPLETED) {
      throw new BusinessValidationException("CANNOT_UNLOCK_SESSION_OF_COMPLETED_YEAR");
    }

    boolean isCurrentlyLocked = Boolean.TRUE.equals(session.getIsLocked());

    if (!isCurrentlyLocked) {
      session.setIsLocked(true);
    } else {
      // Forbid unlocking a child session if the parent period is locked
      if (Boolean.TRUE.equals(period.getIsLocked())) {
        throw new BusinessValidationException("EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED");
      }

      // Specific rules for the MAIN session
      if (session.getSessionType() == SessionType.MAIN) {
        // The Golden Rule (The Double Lock)
        examSessionRepository
            .findByPeriodIdAndSessionType(period.getId(), SessionType.RETAKE)
            .ifPresent(
                retakeSession -> {
                  if (Boolean.TRUE.equals(retakeSession.getIsLocked())) {
                    throw new BusinessValidationException(
                        "CANNOT_UNLOCK_MAIN_SESSION_WHILE_RETAKE_IS_LOCKED");
                  }
                });
      }

      // If all checks pass, unlock
      session.setIsLocked(false);
    }

    // Save
    examSessionRepository.save(session);
  }
}
