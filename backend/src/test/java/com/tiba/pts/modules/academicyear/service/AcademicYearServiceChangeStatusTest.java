package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.domain.event.AcademicYearStatusChangedEvent;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.ExamSessionRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AcademicYearServiceChangeStatusTest {

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private AcademicYearMapper academicYearMapper;

  @Mock
  private PeriodRepository periodRepository;

  @Mock
  private HolidayRepository holidayRepository;

  @Mock
  private ExamSessionRepository examSessionRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private AcademicYearService academicYearService;

  @Test
  @DisplayName("changeStatus should be idempotent and perform 0 saves and 0 mapper calls when new status is identical")
  void changeStatus_shouldBeIdempotent_whenSameStatus() {
    AcademicYear year = AcademicYear.builder()
        .id(1L)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .startDate(LocalDate.now().minusMonths(3))
        .endDate(LocalDate.now().plusMonths(6))
        .build();

    when(academicYearRepository.findById(1L)).thenReturn(Optional.of(year));

    academicYearService.changeStatus(1L, YearStatus.IN_PROGRESS);

    verify(academicYearRepository, never()).save(any());
    verify(academicYearMapper, never()).toResponse(any());
    verifyNoInteractions(eventPublisher);
  }

  @Test
  @DisplayName("changeStatus to CLOSING should persist targetYear once and cascade locks")
  void changeStatus_toClosing_shouldPersistOnce() {
    AcademicYear year = AcademicYear.builder()
        .id(2L)
        .label("2024-2025")
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .startDate(LocalDate.now().minusMonths(10))
        .endDate(LocalDate.now().minusDays(1)) // strictly in the past
        .build();

    when(academicYearRepository.findById(2L)).thenReturn(Optional.of(year));
    when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(2L)).thenReturn(Collections.emptyList());

    academicYearService.changeStatus(2L, YearStatus.CLOSING);

    assertEquals(YearStatus.CLOSING, year.getStatus());
    assertTrue(year.getIsLocked());
    verify(academicYearRepository, times(1)).save(year);
    verify(eventPublisher, times(1))
        .publishEvent(new AcademicYearStatusChangedEvent(2L, YearStatus.CLOSING));
  }

  @Test
  @DisplayName("changeStatus to COMPLETED should persist targetYear once and cascade locks")
  void changeStatus_toCompleted_shouldPersistOnce() {
    AcademicYear year = AcademicYear.builder()
        .id(3L)
        .label("2024-2025")
        .status(YearStatus.CLOSING)
        .isLocked(true)
        .startDate(LocalDate.now().minusMonths(12))
        .endDate(LocalDate.now().minusMonths(2))
        .build();

    when(academicYearRepository.findById(3L)).thenReturn(Optional.of(year));
    when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(3L)).thenReturn(Collections.emptyList());

    academicYearService.changeStatus(3L, YearStatus.COMPLETED);

    assertEquals(YearStatus.COMPLETED, year.getStatus());
    assertTrue(year.getIsLocked());
    verify(academicYearRepository, times(1)).save(year);
    verify(eventPublisher, times(1))
        .publishEvent(new AcademicYearStatusChangedEvent(3L, YearStatus.COMPLETED));
  }

  @Test
  @DisplayName("changeStatus should reject invalid transition with BusinessValidationException")
  void changeStatus_invalidTransition_shouldThrow() {
    AcademicYear year = AcademicYear.builder()
        .id(4L)
        .label("2025-2026")
        .status(YearStatus.PLANNED)
        .build();

    when(academicYearRepository.findById(4L)).thenReturn(Optional.of(year));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> academicYearService.changeStatus(4L, YearStatus.CLOSING)
    );

    assertEquals("STATUS_MUST_BE_IN_PROGRESS_TO_START_CLOSING", ex.getMessage());
    verify(academicYearRepository, never()).save(any());
    verifyNoInteractions(eventPublisher);
  }
}
