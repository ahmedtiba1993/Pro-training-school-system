package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.mapper.ExamSessionMapper;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExamSessionServiceCreateTest {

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
  @DisplayName("Should successfully create MAIN exam session")
  void createExamSession_success() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 5),
        LocalDate.of(2026, 6, 15),
        periodId
    );

    ExamSession entity = ExamSession.builder()
        .id(1L)
        .label(request.label())
        .sessionType(request.sessionType())
        .startDate(request.startDate())
        .endDate(request.endDate())
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(false);
    when(examSessionRepository.existsByPeriodIdAndSessionType(periodId, SessionType.MAIN)).thenReturn(false);
    when(examSessionMapper.toEntity(request)).thenReturn(entity);
    when(examSessionRepository.save(any())).thenReturn(entity);

    Long createdId = examSessionService.createExamSession(request);

    assertEquals(1L, createdId);
    verify(examSessionRepository).save(entity);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when creating session in CLOSING year")
  void createExamSession_throwsWhenYearIsClosing() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.CLOSING).isLocked(false).build())
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 5),
        LocalDate.of(2026, 6, 15),
        periodId
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.createExamSession(request)
    );

    assertEquals("CREATION_FORBIDDEN_YEAR_IS_CLOSING_OR_COMPLETED", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw EntityAlreadyExistsException when label already exists in the period")
  void createExamSession_throwsWhenLabelAlreadyExists() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 5),
        LocalDate.of(2026, 6, 15),
        periodId
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(true);

    EntityAlreadyExistsException ex = assertThrows(
        EntityAlreadyExistsException.class,
        () -> examSessionService.createExamSession(request)
    );

    assertEquals("EXAM_SESSION_LABEL_ALREADY_EXISTS_IN_THIS_PERIOD", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should successfully create exam session when dates are outside period and academic year dates")
  void createExamSession_successWhenDatesOutsidePeriodAndAcademicYear() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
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

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale Hors Bornes",
        SessionType.MAIN,
        LocalDate.of(2026, 7, 5),
        LocalDate.of(2026, 7, 15), // Outside both period (2026-06-20) and academic year (2026-06-30)
        periodId
    );

    ExamSession entity = ExamSession.builder()
        .id(2L)
        .label(request.label())
        .sessionType(request.sessionType())
        .startDate(request.startDate())
        .endDate(request.endDate())
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(false);
    when(examSessionRepository.existsByPeriodIdAndSessionType(periodId, SessionType.MAIN)).thenReturn(false);
    when(examSessionMapper.toEntity(request)).thenReturn(entity);
    when(examSessionRepository.save(any())).thenReturn(entity);

    Long createdId = examSessionService.createExamSession(request);

    assertEquals(2L, createdId);
    verify(examSessionRepository).save(entity);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when creating MAIN session in locked period")
  void createExamSession_throwsWhenMainSessionInLockedPeriod() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .isLocked(true) // Period is locked
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Principale",
        SessionType.MAIN,
        LocalDate.of(2026, 6, 5),
        LocalDate.of(2026, 6, 15),
        periodId
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.createExamSession(request)
    );

    assertEquals("CANNOT_CREATE_MAIN_SESSION_IN_LOCKED_PERIOD", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should successfully create RETAKE exam session even if period is locked")
  void createExamSession_success_retakeInLockedPeriod() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .startDate(LocalDate.of(2026, 6, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .isLocked(true) // Period is locked
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession mainSession = ExamSession.builder()
        .id(1L)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 5))
        .endDate(LocalDate.of(2026, 6, 15))
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage",
        SessionType.RETAKE,
        LocalDate.of(2026, 6, 20),
        LocalDate.of(2026, 6, 25),
        periodId
    );

    ExamSession retakeEntity = ExamSession.builder()
        .id(2L)
        .label(request.label())
        .sessionType(request.sessionType())
        .startDate(request.startDate())
        .endDate(request.endDate())
        .build();

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(false);
    when(examSessionRepository.existsByPeriodIdAndSessionType(periodId, SessionType.RETAKE)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(periodId, SessionType.MAIN)).thenReturn(Optional.of(mainSession));
    when(examSessionMapper.toEntity(request)).thenReturn(retakeEntity);
    when(examSessionRepository.save(any())).thenReturn(retakeEntity);

    Long createdId = examSessionService.createExamSession(request);

    assertEquals(2L, createdId);
    verify(examSessionRepository).save(retakeEntity);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when creating RETAKE without a MAIN session")
  void createExamSession_throwsWhenCreatingRetakeWithoutMain() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage",
        SessionType.RETAKE,
        LocalDate.of(2026, 6, 20),
        LocalDate.of(2026, 6, 25),
        periodId
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(false);
    when(examSessionRepository.existsByPeriodIdAndSessionType(periodId, SessionType.RETAKE)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(periodId, SessionType.MAIN)).thenReturn(Optional.empty());

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.createExamSession(request)
    );

    assertEquals("CANNOT_CREATE_RETAKE_WITHOUT_MAIN_SESSION", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when RETAKE starts before or on MAIN end date")
  void createExamSession_throwsWhenRetakeStartsBeforeOrOnMainEnd() {
    Long periodId = 10L;
    Period period = Period.builder()
        .id(periodId)
        .isLocked(false)
        .academicYear(AcademicYear.builder().status(YearStatus.IN_PROGRESS).isLocked(false).build())
        .build();

    ExamSession mainSession = ExamSession.builder()
        .id(1L)
        .label("Session Principale")
        .sessionType(SessionType.MAIN)
        .startDate(LocalDate.of(2026, 6, 5))
        .endDate(LocalDate.of(2026, 6, 15))
        .build();

    // RETAKE starts on 2026-06-15 (same day as MAIN end, or earlier e.g. November before January)
    ExamSessionRequest request = new ExamSessionRequest(
        "Session Rattrapage",
        SessionType.RETAKE,
        LocalDate.of(2026, 6, 15),
        LocalDate.of(2026, 6, 25),
        periodId
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
    when(examSessionRepository.existsByLabelIgnoreCaseAndPeriodId(request.label(), periodId)).thenReturn(false);
    when(examSessionRepository.existsByPeriodIdAndSessionType(periodId, SessionType.RETAKE)).thenReturn(false);
    when(examSessionRepository.findByPeriodIdAndSessionType(periodId, SessionType.MAIN)).thenReturn(Optional.of(mainSession));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> examSessionService.createExamSession(request)
    );

    assertEquals("RETAKE_START_DATE_MUST_BE_AFTER_MAIN_SESSION_END_DATE", ex.getMessage());
    verify(examSessionRepository, never()).save(any());
  }
}
