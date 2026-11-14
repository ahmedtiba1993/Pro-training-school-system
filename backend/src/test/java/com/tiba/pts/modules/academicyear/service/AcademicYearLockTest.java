package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.ExamSession;
import com.tiba.pts.modules.academicyear.domain.entity.Holiday;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.AcademicYearRequest;
import com.tiba.pts.modules.academicyear.dto.request.ExamSessionRequest;
import com.tiba.pts.modules.academicyear.dto.request.HolidayRequest;
import com.tiba.pts.modules.academicyear.dto.request.PeriodRequest;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.mapper.ExamSessionMapper;
import com.tiba.pts.modules.academicyear.mapper.HolidayMapper;
import com.tiba.pts.modules.academicyear.mapper.PeriodMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.repository.PromotionRepository;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AcademicYearLockTest {

  @Nested
  @DisplayName("AcademicYearService Lock Tests")
  class AcademicYearServiceTests {

    @Mock private AcademicYearRepository academicYearRepository;
    @Mock private AcademicYearMapper academicYearMapper;
    @Mock private PeriodRepository periodRepository;
    @Mock private HolidayRepository holidayRepository;
    @Mock private AccreditedPromotionService accreditedPromotionService;
    @Mock private ExamSessionRepository examSessionRepository;

    @InjectMocks private AcademicYearService academicYearService;

    @Test
    @DisplayName("updateAcademicYear should throw ACADEMIC_YEAR_CANNOT_BE_UPDATED_LOCKED when year is locked")
    void updateAcademicYear_whenLocked() {
      Long yearId = 1L;
      AcademicYear lockedYear =
          AcademicYear.builder()
              .id(yearId)
              .label("2024-2025")
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .status(YearStatus.IN_PROGRESS)
              .isLocked(true)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(lockedYear));

      AcademicYearRequest request =
          new AcademicYearRequest(
              "2024-2025", LocalDate.of(2024, 9, 1), LocalDate.of(2025, 6, 30));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.updateAcademicYear(yearId, request));

      assertEquals("ACADEMIC_YEAR_CANNOT_BE_UPDATED_LOCKED", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("deleteAcademicYear should throw ACADEMIC_YEAR_CANNOT_BE_DELETED_LOCKED when year is locked")
    void deleteAcademicYear_whenLocked() {
      Long yearId = 1L;
      AcademicYear lockedYear =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(lockedYear));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.deleteAcademicYear(yearId));

      assertEquals("ACADEMIC_YEAR_CANNOT_DELETE", ex.getMessage());
      verify(academicYearRepository, never()).delete(any());
    }

    @Test
    @DisplayName("toggleLock should throw exception when year status is PLANNED (DRAFT)")
    void toggleLock_whenPlanned() {
      Long yearId = 1L;
      AcademicYear plannedYear =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(false)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(plannedYear));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.toggleLock(yearId));

      assertEquals("ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_IN_DRAFT", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleLock should succeed when year status is ENROLLMENT")
    void toggleLock_whenEnrollment() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.ENROLLMENT)
              .isLocked(false)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      academicYearService.toggleLock(yearId);

      assertTrue(year.getIsLocked());
      verify(academicYearRepository, atLeastOnce()).save(year);
    }


    @Test
    @DisplayName("changeStatus to ENROLLMENT should throw ACADEMIC_YEAR_MUST_HAVE_PERIODS_FOR_ENROLLMENT when year has no periods")
    void changeStatus_toEnrollment_throwsWhenNoPeriods() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(false)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByStatus(YearStatus.ENROLLMENT)).thenReturn(false);
      when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
          .thenReturn(List.of());

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.changeStatus(yearId, YearStatus.ENROLLMENT));

      assertEquals("ACADEMIC_YEAR_MUST_HAVE_PERIODS_FOR_ENROLLMENT", ex.getMessage());
      verify(academicYearRepository, never()).save(year);
    }

    @Test
    @DisplayName("changeStatus to ENROLLMENT should throw EVERY_PERIOD_MUST_HAVE_MAIN_SESSION_FOR_ENROLLMENT when period lacks MAIN session")
    void changeStatus_toEnrollment_throwsWhenPeriodHasNoMainSession() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(false)
              .build();

      Period period = Period.builder().id(10L).academicYear(year).build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByStatus(YearStatus.ENROLLMENT)).thenReturn(false);
      when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
          .thenReturn(List.of(period));
      when(examSessionRepository.existsByPeriodIdAndSessionType(10L, SessionType.MAIN))
          .thenReturn(false);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.changeStatus(yearId, YearStatus.ENROLLMENT));

      assertEquals("EVERY_PERIOD_MUST_HAVE_MAIN_SESSION_FOR_ENROLLMENT", ex.getMessage());
      verify(academicYearRepository, never()).save(year);
    }

    @Test
    @DisplayName("changeStatus to ENROLLMENT should succeed and set isLocked = false when coming from PLANNED with periods and MAIN sessions")
    void changeStatus_toEnrollment_successWithPeriodsAndMainSessions() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true) // was locked in PLANNED
              .build();

      Period period = Period.builder().id(10L).academicYear(year).build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByStatus(YearStatus.ENROLLMENT)).thenReturn(false);
      when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
          .thenReturn(List.of(period));
      when(examSessionRepository.existsByPeriodIdAndSessionType(10L, SessionType.MAIN))
          .thenReturn(true);

      academicYearService.changeStatus(yearId, YearStatus.ENROLLMENT);

      assertEquals(YearStatus.ENROLLMENT, year.getStatus());
      assertFalse(year.getIsLocked());
      verify(academicYearRepository, atLeastOnce()).save(year);
    }

    @Test
    @DisplayName("changeStatus to IN_PROGRESS should preserve isLocked")
    void changeStatus_toInProgress_preservesIsLocked() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .label("2025-2026")
              .startDate(LocalDate.now().minusDays(1))
              .endDate(LocalDate.now().plusMonths(9))
              .status(YearStatus.ENROLLMENT)
              .isLocked(true)
              .isDefault(false)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(academicYearRepository.existsByStatus(YearStatus.IN_PROGRESS)).thenReturn(false);

      academicYearService.changeStatus(yearId, YearStatus.IN_PROGRESS);

      assertEquals(YearStatus.IN_PROGRESS, year.getStatus());
      assertTrue(year.getIsLocked());
    }

    @Test
    @DisplayName("changeStatus to CLOSING should force isLocked = true on academic year, periods and exam sessions")
    void changeStatus_toClosing_cascadesIsLockedToPeriodsAndSessions() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .label("2024-2025")
              .startDate(LocalDate.now().minusMonths(10))
              .endDate(LocalDate.now().minusDays(1))
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(100L)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(10L)
              .academicYear(year)
              .isLocked(false)
              .sessions(new java.util.ArrayList<>(java.util.List.of(session)))
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
          .thenReturn(java.util.List.of(period));
      when(examSessionRepository.findByPeriodIdOrderByStartDateAsc(10L))
          .thenReturn(java.util.List.of(session));

      academicYearService.changeStatus(yearId, YearStatus.CLOSING);

      assertEquals(YearStatus.CLOSING, year.getStatus());
      assertTrue(year.getIsLocked());
      assertTrue(period.getIsLocked());
      assertTrue(session.getIsLocked());
      verify(periodRepository).saveAll(java.util.List.of(period));
      verify(examSessionRepository).saveAll(java.util.List.of(session));
    }

    @Test
    @DisplayName("changeStatus to COMPLETED should force isLocked = true on academic year, periods and exam sessions")
    void changeStatus_toCompleted_cascadesIsLockedToPeriodsAndSessions() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .label("2024-2025")
              .startDate(LocalDate.now().minusMonths(10))
              .endDate(LocalDate.now().minusDays(1))
              .status(YearStatus.CLOSING)
              .isLocked(true)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(100L)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(10L)
              .academicYear(year)
              .isLocked(false)
              .sessions(new java.util.ArrayList<>(java.util.List.of(session)))
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
      when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId))
          .thenReturn(java.util.List.of(period));
      when(examSessionRepository.findByPeriodIdOrderByStartDateAsc(10L))
          .thenReturn(java.util.List.of(session));

      academicYearService.changeStatus(yearId, YearStatus.COMPLETED);

      assertEquals(YearStatus.COMPLETED, year.getStatus());
      assertTrue(year.getIsLocked());
      assertTrue(period.getIsLocked());
      assertTrue(session.getIsLocked());
      verify(periodRepository).saveAll(java.util.List.of(period));
      verify(examSessionRepository).saveAll(java.util.List.of(session));
    }

    @Test
    @DisplayName("toggleLock should throw exception when year status is CLOSING")
    void toggleLock_whenClosing() {
      Long yearId = 1L;
      AcademicYear closingYear =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.CLOSING)
              .isLocked(true)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(closingYear));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.toggleLock(yearId));

      assertEquals("ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_WHEN_CLOSING_OR_COMPLETED", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleLock should throw exception when year status is COMPLETED")
    void toggleLock_whenCompleted() {
      Long yearId = 1L;
      AcademicYear completedYear =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.COMPLETED)
              .isLocked(true)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(completedYear));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.toggleLock(yearId));

      assertEquals("ACADEMIC_YEAR_CANNOT_MODIFY_LOCK_WHEN_CLOSING_OR_COMPLETED", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleLock should lock successfully when isLocked is null (no NPE)")
    void toggleLock_whenNull() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(null)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      academicYearService.toggleLock(yearId);

      assertTrue(year.getIsLocked());
      verify(academicYearRepository).save(year);
    }

    @Test
    @DisplayName("toggleLock should unlock successfully when isLocked is true")
    void toggleLock_whenTrue() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(true)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      academicYearService.toggleLock(yearId);

      assertFalse(year.getIsLocked());
      verify(academicYearRepository).save(year);
    }

    @Test
    @DisplayName("changeStatus should throw BusinessValidationException when transitioning to PLANNED")
    void changeStatus_whenTransitionToPlanned_throwsBusinessValidationException() {
      Long yearId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> academicYearService.changeStatus(yearId, YearStatus.PLANNED));

      assertEquals("INVALID_STATUS_TRANSITION", ex.getMessage());
      verify(academicYearRepository, never()).save(any());
    }
  }

  @Nested
  @DisplayName("PeriodService Lock Tests")
  class PeriodServiceTests {

    @Test
    @DisplayName("togglePeriodLock should throw exception when parent academic year is in PLANNED status")
    void togglePeriodLock_whenYearPlanned() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.PLANNED)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.togglePeriodLock(periodId));

      assertEquals("CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("togglePeriodLock should throw exception when parent academic year is in ENROLLMENT status")
    void togglePeriodLock_whenYearEnrollment() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.ENROLLMENT)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.togglePeriodLock(periodId));

      assertEquals("CANNOT_MODIFY_PERIOD_LOCK_IN_PLANNED_OR_ENROLLMENT", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("togglePeriodLock should throw exception when parent academic year is in COMPLETED status")
    void togglePeriodLock_whenYearCompleted() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.COMPLETED)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(true)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.togglePeriodLock(periodId));

      assertEquals("CANNOT_UNLOCK_PERIOD_OF_COMPLETED_YEAR", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("togglePeriodLock should unlock successfully when parent academic year is in CLOSING status")
    void togglePeriodLock_whenYearClosing() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.CLOSING)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(true)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      periodService.togglePeriodLock(periodId);

      assertFalse(period.getIsLocked());
      verify(periodRepository).save(period);
    }

    @Test
    @DisplayName("togglePeriodLock should unlock successfully when parent academic year is in IN_PROGRESS status")
    void togglePeriodLock_whenYearInProgress() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(true)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      periodService.togglePeriodLock(periodId);

      assertFalse(period.getIsLocked());
      verify(periodRepository).save(period);
    }

    @Test
    @DisplayName("togglePeriodLock should cascade lock to all child exam sessions when locking period")
    void togglePeriodLock_whenLocking_shouldCascadeLockToChildSessions() {
      Long periodId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .endDate(LocalDate.now().minusDays(1))
              .build();

      ExamSession session1 =
          ExamSession.builder()
              .id(101L)
              .period(period)
              .isLocked(false)
              .build();

      ExamSession session2 =
          ExamSession.builder()
              .id(102L)
              .period(period)
              .isLocked(false)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));
      when(examSessionRepository.findByPeriodIdOrderByStartDateAsc(periodId))
          .thenReturn(List.of(session1, session2));

      periodService.togglePeriodLock(periodId);

      assertTrue(period.getIsLocked());
      assertTrue(session1.getIsLocked());
      assertTrue(session2.getIsLocked());
      verify(periodRepository).save(period);
      verify(examSessionRepository).saveAll(List.of(session1, session2));
    }

    @Mock private PeriodRepository periodRepository;
    @Mock private AcademicYearRepository academicYearRepository;
    @Mock private PeriodMapper periodMapper;
    @Mock private PromotionRepository promotionRepository;
    @Mock private ExamSessionRepository examSessionRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private PeriodService periodService;

    @Test
    @DisplayName("createPeriod should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void createPeriod_whenAcademicYearLocked() {
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      PeriodRequest request =
          new PeriodRequest(
              "Semestre 1",
              LocalDate.of(2024, 9, 15),
              LocalDate.of(2025, 1, 31),
              yearId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.createPeriod(request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("updatePeriod should throw CANNOT_UPDATE_LOCKED_PERIOD when period is locked")
    void updatePeriod_whenPeriodLocked() {
      Long periodId = 1L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .isLocked(true)
              .academicYear(year)
              .startDate(LocalDate.of(2024, 9, 15))
              .endDate(LocalDate.of(2025, 1, 31))
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      PeriodRequest request =
          new PeriodRequest(
              "Semestre 1 Modifié",
              LocalDate.of(2024, 9, 15),
              LocalDate.of(2025, 1, 31),
              yearId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.updatePeriod(periodId, request));

      assertEquals("CANNOT_UPDATE_LOCKED_PERIOD", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("updatePeriod should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void updatePeriod_whenAcademicYearLocked() {
      Long periodId = 1L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .isLocked(false)
              .academicYear(year)
              .startDate(LocalDate.of(2024, 9, 15))
              .endDate(LocalDate.of(2025, 1, 31))
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      PeriodRequest request =
          new PeriodRequest(
              "Semestre 1 Modifié",
              LocalDate.of(2024, 9, 15),
              LocalDate.of(2025, 1, 31),
              yearId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.updatePeriod(periodId, request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(periodRepository, never()).save(any());
    }

    @Test
    @DisplayName("deletePeriod should throw PERIOD_CANNOT_DELETE_LOCKED when parent year is locked")
    void deletePeriod_whenAcademicYearLocked() {
      Long periodId = 1L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .isLocked(false)
              .academicYear(year)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> periodService.deletePeriod(periodId));

      assertEquals("PERIOD_CANNOT_DELETE_LOCKED", ex.getMessage());
      verify(periodRepository, never()).delete(any());
    }

    @Test
    @DisplayName("createPeriod should throw ResourceNotFoundException when parent academic year is not found")
    void createPeriod_whenAcademicYearNotFound() {
      Long yearId = 999L;
      PeriodRequest request =
          new PeriodRequest("S1", LocalDate.now(), LocalDate.now().plusMonths(3), yearId);

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.empty());

      ResourceNotFoundException ex =
          assertThrows(
              ResourceNotFoundException.class,
              () -> periodService.createPeriod(request));

      assertEquals("ACADEMIC_YEAR_NOT_FOUND", ex.getMessage());
    }

    @Test
    @DisplayName("getPeriodsByPromotion should throw ResourceNotFoundException when promotion is not found")
    void getPeriodsByPromotion_whenPromotionNotFound() {
      Long promoId = 999L;
      when(promotionRepository.findById(promoId)).thenReturn(Optional.empty());

      ResourceNotFoundException ex =
          assertThrows(
              ResourceNotFoundException.class,
              () -> periodService.getPeriodsByPromotion(promoId));

      assertEquals("PROMOTION_NOT_FOUND", ex.getMessage());
    }
  }

  @Nested
  @DisplayName("HolidayService Lock Tests")
  class HolidayServiceTests {

    @Mock private HolidayRepository holidayRepository;
    @Mock private AcademicYearRepository academicYearRepository;
    @Mock private HolidayMapper holidayMapper;

    @InjectMocks private HolidayService holidayService;

    @Test
    @DisplayName("createHoliday should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void createHoliday_whenAcademicYearLocked() {
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .build();

      when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));

      HolidayRequest request =
          new HolidayRequest(
              "Aid",
              "العيد",
              LocalDate.of(2024, 10, 1),
              LocalDate.of(2024, 10, 2),
              HolidayType.PUBLIC_HOLIDAY,
              yearId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> holidayService.createHoliday(request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(holidayRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateHoliday should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void updateHoliday_whenAcademicYearLocked() {
      Long holidayId = 1L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .startDate(LocalDate.of(2024, 9, 1))
              .endDate(LocalDate.of(2025, 6, 30))
              .build();

      Holiday holiday =
          Holiday.builder()
              .id(holidayId)
              .academicYear(year)
              .startDate(LocalDate.of(2024, 10, 1))
              .endDate(LocalDate.of(2024, 10, 2))
              .build();

      when(holidayRepository.findById(holidayId)).thenReturn(Optional.of(holiday));

      HolidayRequest request =
          new HolidayRequest(
              "Aid Modifié",
              "العيد",
              LocalDate.of(2024, 10, 1),
              LocalDate.of(2024, 10, 2),
              HolidayType.PUBLIC_HOLIDAY,
              yearId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> holidayService.updateHoliday(holidayId, request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(holidayRepository, never()).save(any());
    }

    @Test
    @DisplayName("deleteHoliday should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void deleteHoliday_whenAcademicYearLocked() {
      Long holidayId = 1L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.PLANNED)
              .isLocked(true)
              .build();

      Holiday holiday =
          Holiday.builder()
              .id(holidayId)
              .academicYear(year)
              .build();

      when(holidayRepository.findById(holidayId)).thenReturn(Optional.of(holiday));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> holidayService.deleteHoliday(holidayId));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(holidayRepository, never()).delete(any());
    }
  }

  @Nested
  @DisplayName("ExamSessionService Lock Tests")
  class ExamSessionServiceTests {

    @Test
    @DisplayName("toggleSessionLock should throw exception when parent academic year is in PLANNED status")
    void toggleSessionLock_whenYearPlanned() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.PLANNED)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .period(period)
              .isLocked(false)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.toggleSessionLock(sessionId));

      assertEquals("CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleSessionLock should throw exception when parent academic year is in ENROLLMENT status")
    void toggleSessionLock_whenYearEnrollment() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.ENROLLMENT)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .period(period)
              .isLocked(false)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.toggleSessionLock(sessionId));

      assertEquals("CANNOT_MODIFY_SESSION_LOCK_IN_PLANNED_OR_ENROLLMENT", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleSessionLock should throw exception when parent academic year is in COMPLETED status")
    void toggleSessionLock_whenYearCompleted() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.COMPLETED)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .period(period)
              .isLocked(true)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.toggleSessionLock(sessionId));

      assertEquals("CANNOT_UNLOCK_SESSION_OF_COMPLETED_YEAR", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleSessionLock should throw EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED when unlocking session and parent period is locked")
    void toggleSessionLock_whenPeriodLocked() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(true)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .period(period)
              .isLocked(true)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.toggleSessionLock(sessionId));

      assertEquals("EXAM_SESSION_CANNOT_UNLOCK_WHEN_PERIOD_LOCKED", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("toggleSessionLock should unlock successfully in CLOSING status when period is unlocked")
    void toggleSessionLock_whenYearClosing_andPeriodUnlocked() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.CLOSING)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .sessionType(SessionType.MAIN)
              .period(period)
              .isLocked(true)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));
      when(examSessionRepository.findByPeriodIdAndSessionType(5L, SessionType.RETAKE))
          .thenReturn(Optional.empty());

      examSessionService.toggleSessionLock(sessionId);

      assertFalse(session.getIsLocked());
      verify(examSessionRepository).save(session);
    }

    @Test
    @DisplayName("toggleSessionLock should lock successfully in IN_PROGRESS status when period is unlocked")
    void toggleSessionLock_whenYearInProgress_andPeriodUnlocked() {
      Long sessionId = 1L;
      AcademicYear year =
          AcademicYear.builder()
              .id(10L)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(false)
              .build();

      Period period =
          Period.builder()
              .id(5L)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .sessionType(SessionType.MAIN)
              .period(period)
              .isLocked(false)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      examSessionService.toggleSessionLock(sessionId);

      assertTrue(session.getIsLocked());
      verify(examSessionRepository).save(session);
    }

    @Mock private ExamSessionRepository examSessionRepository;
    @Mock private PeriodRepository periodRepository;
    @Mock private ExamSessionMapper examSessionMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private ExamSessionService examSessionService;

    @Test
    @DisplayName("createExamSession should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void createExamSession_whenAcademicYearLocked() {
      Long periodId = 5L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .build();

      when(periodRepository.findById(periodId)).thenReturn(Optional.of(period));

      ExamSessionRequest request =
          new ExamSessionRequest(
              "Session Principale S1",
              SessionType.MAIN,
              LocalDate.of(2025, 1, 10),
              LocalDate.of(2025, 1, 20),
              periodId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.createExamSession(request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateExamSession should throw ACADEMIC_YEAR_IS_LOCKED when parent year is locked")
    void updateExamSession_whenAcademicYearLocked() {
      Long sessionId = 1L;
      Long periodId = 5L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .sessionType(SessionType.MAIN)
              .period(period)
              .isLocked(false)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      ExamSessionRequest request =
          new ExamSessionRequest(
              "Session Principale Modifiée",
              SessionType.MAIN,
              LocalDate.of(2025, 1, 10),
              LocalDate.of(2025, 1, 20),
              periodId);

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.updateExamSession(sessionId, request));

      assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
      verify(examSessionRepository, never()).save(any());
    }

    @Test
    @DisplayName("deleteExamSession should throw EXAM_SESSION_CANNOT_DELETE_LOCKED when parent year is locked")
    void deleteExamSession_whenAcademicYearLocked() {
      Long sessionId = 1L;
      Long periodId = 5L;
      Long yearId = 10L;
      AcademicYear year =
          AcademicYear.builder()
              .id(yearId)
              .status(YearStatus.IN_PROGRESS)
              .isLocked(true)
              .build();

      Period period =
          Period.builder()
              .id(periodId)
              .academicYear(year)
              .isLocked(false)
              .build();

      ExamSession session =
          ExamSession.builder()
              .id(sessionId)
              .sessionType(SessionType.MAIN)
              .period(period)
              .isLocked(false)
              .build();

      when(examSessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

      BusinessValidationException ex =
          assertThrows(
              BusinessValidationException.class,
              () -> examSessionService.deleteExamSession(sessionId));

      assertEquals("EXAM_SESSION_CANNOT_DELETE_LOCKED", ex.getMessage());
      verify(examSessionRepository, never()).delete(any());
    }
  }
}
