package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.dto.response.ExamSessionResponse;
import com.tiba.pts.modules.academicyear.mapper.ExamSessionMapper;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamSessionServiceUpdateTest {

  @Mock
  private ExamSessionRepository examSessionRepository;

  @Mock
  private PeriodRepository periodRepository;

  @Mock
  private ExamSessionMapper examSessionMapper;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private ExamSessionService examSessionService;

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to change sessionType")
  void updateExamSession_throwsWhenSessionTypeChanged() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 10))
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage",
        SessionType.RETAKE,
        LocalDate.of(2026, 6, 15),
        LocalDate.of(2026, 6, 20),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("ACADEMIC_EXAM_SESSION_CANNOT_CHANGE_TYPE", ex.getMessage());
    verify(examSessionMapper, never()).updateEntityFromRequest(any(), any());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should successfully update session when sessionType is unchanged")
  void updateExamSession_successWhenTypeUnchanged() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 10))
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale Modifiee",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    ExamSessionResponse expectedResponse = new ExamSessionResponse(
        sessionId,
        "Session Principale Modifiee",
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        false,
        SessionType.MAIN
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));
    when(examSessionRepository.findByPeriodIdAndSessionType(10L, SessionType.RETAKE))
        .thenReturn(Optional.empty());
    when(examSessionRepository.save(session)).thenReturn(session);
    when(examSessionMapper.toResponse(session)).thenReturn(expectedResponse);

    ExamSessionResponse response = examSessionService.updateExamSession(sessionId, request);

    verify(examSessionMapper).updateEntityFromRequest(request, session);
    verify(examSessionRepository).save(session);
    assertEquals(sessionId, response.id());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to update locked exam session")
  void updateExamSession_throwsWhenSessionLocked() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .isLocked(true)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Modifiee",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("CANNOT_UPDATE_LOCKED_EXAM_SESSION", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to update session in locked period (MAIN)")
  void updateExamSession_throwsWhenPeriodLocked_mainSession() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(true)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Modifiee",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to update session in locked period (RETAKE)")
  void updateExamSession_throwsWhenPeriodLocked_retakeSession() {
    Long sessionId = 2L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(true)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Rattrapage")
        .sessionType(SessionType.RETAKE)
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage Modifiee",
        SessionType.RETAKE,
        LocalDate.of(2026, 6, 15),
        LocalDate.of(2026, 6, 20),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("CANNOT_UPDATE_SESSION_IN_LOCKED_PERIOD", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to update session when academic year is locked")
  void updateExamSession_throwsWhenAcademicYearLocked() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(true).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Modifiee",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to update session in CLOSING year")
  void updateExamSession_throwsWhenYearIsClosing() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.CLOSING).isLocked(false).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Modifiee",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("UPDATE_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw EntityAlreadyExistsException when label already exists in the period")
  void updateExamSession_throwsWhenLabelAlreadyExists() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Deja Existante",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 2),
        LocalDate.of(2026, 6, 12),
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodIdAndIdNot(
        "Session Deja Existante", 10L, sessionId)).thenReturn(true);

    com.tiba.pts.core.exception.EntityAlreadyExistsException ex = assertThrows(
        com.tiba.pts.core.exception.EntityAlreadyExistsException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("EXAM_SESSION_LABEL_ALREADY_EXISTS_IN_THIS_PERIOD", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should successfully update exam session when dates are outside period and academic year dates")
  void updateExamSession_successWhenDatesOutsidePeriodAndAcademicYear() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 20))
        .isLocked(false)
        .academicYear(AcademicYear.builder()
            .startDate(LocalDate.of(2025, 9, 1))
            .endDate(LocalDate.of(2026, 6, 30))
            .status(YearStatus.IN_PROGRESS)
            .isLocked(false)
            .build())
        .build();

    ExamSession session = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 10))
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Modifiee Hors Bornes",
        SessionType.MAIN,
        LocalDate.of(2025, 8, 20), // Before period start and academic year start
        LocalDate.of(2026, 7, 10), // After period end and academic year end
        10L
    );

    ExamSessionResponse expectedResponse = new ExamSessionResponse(
        sessionId,
        "Session Modifiee Hors Bornes",
        LocalDate.of(2025, 8, 20),
        LocalDate.of(2026, 7, 10),
        false,
        SessionType.MAIN
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodIdAndIdNot(
        request.label(), 10L, sessionId)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(10L, SessionType.RETAKE))
        .thenReturn(Optional.empty());
    when(examSessionRepository.save(session)).thenReturn(session);
    when(examSessionMapper.toResponse(session)).thenReturn(expectedResponse);

    ExamSessionResponse response = examSessionService.updateExamSession(sessionId, request);

    verify(examSessionMapper).updateEntityFromRequest(request, session);
    verify(examSessionRepository).save(session);
    assertEquals(sessionId, response.id());
    assertEquals(LocalDate.of(2025, 8, 20), response.startDate());
    assertEquals(LocalDate.of(2026, 7, 10), response.endDate());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when updating MAIN end date to be on or after RETAKE start date")
  void updateExamSession_throwsWhenMainEndNotBeforeRetakeStart() {
    Long sessionId = 1L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession mainSession = ExamSession.builder()
        .id(sessionId)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 10))
        .isLocked(false)
        .period(period)
        .build();

    ExamSession retakeSession = ExamSession.builder()
        .id(2L)
        .label("Session Rattrapage")
        .sessionType(SessionType.RETAKE)
        .startDate(LocalDate.of(2026, 6, 20))
        .endDate(LocalDate.of(2026, 6, 25))
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 26),
        LocalDate.of(2026, 6, 30), // Moved after RETAKE
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(mainSession));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodIdAndIdNot(
        request.label(), 10L, sessionId)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(10L, SessionType.RETAKE))
        .thenReturn(Optional.of(retakeSession));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("MAIN_SESSION_END_DATE_MUST_BE_BEFORE_RETAKE_START_DATE", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when updating RETAKE start date to be before or on MAIN end date")
  void updateExamSession_throwsWhenRetakeStartNotAfterMainEnd() {
    Long sessionId = 2L;
    Period period = Period.builder()
        .id(10L)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession mainSession = ExamSession.builder()
        .id(1L)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 10))
        .isLocked(false)
        .period(period)
        .build();

    ExamSession retakeSession = ExamSession.builder()
        .id(sessionId)
        .label("Session Rattrapage")
        .sessionType(SessionType.RETAKE)
        .startDate(LocalDate.of(2026, 6, 20))
        .endDate(LocalDate.of(2026, 6, 25))
        .isLocked(false)
        .period(period)
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage",
        SessionType.RETAKE,
        LocalDate.of(2026, 5, 1),
        LocalDate.of(2026, 5, 10), // Moved before MAIN
        10L
    );

    when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(retakeSession));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodIdAndIdNot(
        request.label(), 10L, sessionId)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(10L, SessionType.MAIN))
        .thenReturn(Optional.of(mainSession));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.updateExamSession(sessionId, request)
    );

    assertEquals("RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }
}
