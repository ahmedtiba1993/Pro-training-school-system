package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.PeriodRequest;
import com.tiba.pts.modules.academicyear.dto.response.PeriodResponse;
import com.tiba.pts.modules.academicyear.mapper.PeriodMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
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
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PeriodServiceUpdateTest {

  @Mock
  private PeriodRepository periodRepository;

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private PeriodMapper periodMapper;

  @Mock
  private ExamSessionRepository examSessionRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private PeriodService periodService;

  @Test
  @DisplayName("Should allow shrinking period start date without checking exam session dates")
  void updatePeriod_allowsShrinkingStartDateIndependentlyOfSessions() {
    Long periodId = 1L;
    Long yearId = 100L;
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .build();

    Period existingPeriod = Period.builder()
        .id(periodId)
        .label("Semestre 1")
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 1, 31))
        .isLocked(false)
        .academicYear(year)
        .build();

    PeriodRequest request = new PeriodRequest(
        "Semestre 1",
        LocalDate.of(2025, 11, 1),
        LocalDate.of(2026, 1, 31),
        yearId
    );

    PeriodResponse expectedResponse = new PeriodResponse(
        periodId,
        "Semestre 1",
        LocalDate.of(2025, 11, 1),
        LocalDate.of(2026, 1, 31),
        1,
        false,
        Collections.emptyList()
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(existingPeriod));
    when(periodRepository.existsByLabelIgnoreCaseAndAcademicYearIdAndIdNot(request.label(), yearId, periodId)).thenReturn(false);
    when(periodRepository.existsOverlappingDates(yearId, request.startDate(), request.endDate(), periodId)).thenReturn(false);
    when(periodRepository.save(existingPeriod)).thenReturn(existingPeriod);
    when(periodRepository.findByAcademicYearIdOrderByStartDateAsc(yearId)).thenReturn(Collections.singletonList(existingPeriod));
    when(periodMapper.toResponse(existingPeriod)).thenReturn(expectedResponse);

    PeriodResponse response = periodService.updatePeriod(periodId, request);

    assertEquals(LocalDate.of(2025, 11, 1), response.startDate());
    verify(periodRepository).save(existingPeriod);
    verifyNoInteractions(examSessionRepository);
  }

  @Test
  @DisplayName("Should allow shrinking period end date without checking exam session dates")
  void updatePeriod_allowsShrinkingEndDateIndependentlyOfSessions() {
    Long periodId = 1L;
    Long yearId = 100L;
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .build();

    Period existingPeriod = Period.builder()
        .id(periodId)
        .label("Semestre 1")
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 1, 31))
        .isLocked(false)
        .academicYear(year)
        .build();

    PeriodRequest request = new PeriodRequest(
        "Semestre 1",
        LocalDate.of(2025, 9, 1),
        LocalDate.of(2026, 1, 10),
        yearId
    );

    PeriodResponse expectedResponse = new PeriodResponse(
        periodId,
        "Semestre 1",
        LocalDate.of(2025, 9, 1),
        LocalDate.of(2026, 1, 10),
        1,
        false,
        Collections.emptyList()
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(existingPeriod));
    when(periodRepository.existsByLabelIgnoreCaseAndAcademicYearIdAndIdNot(request.label(), yearId, periodId)).thenReturn(false);
    when(periodRepository.existsOverlappingDates(yearId, request.startDate(), request.endDate(), periodId)).thenReturn(false);
    when(periodRepository.save(existingPeriod)).thenReturn(existingPeriod);
    when(periodMapper.toResponse(existingPeriod)).thenReturn(expectedResponse);

    PeriodResponse response = periodService.updatePeriod(periodId, request);

    assertEquals(LocalDate.of(2026, 1, 10), response.endDate());
    verify(periodRepository).save(existingPeriod);
    verifyNoInteractions(examSessionRepository);
  }

  @Test
  @DisplayName("Should successfully update period label and end date")
  void updatePeriod_success() {
    Long periodId = 1L;
    Long yearId = 100L;
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .build();

    Period existingPeriod = Period.builder()
        .id(periodId)
        .label("Semestre 1")
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 1, 31))
        .isLocked(false)
        .academicYear(year)
        .build();

    PeriodRequest request = new PeriodRequest(
        "Semestre 1 Modifie",
        LocalDate.of(2025, 9, 1),
        LocalDate.of(2026, 1, 25),
        yearId
    );

    PeriodResponse expectedResponse = new PeriodResponse(
        periodId,
        "Semestre 1 Modifie",
        LocalDate.of(2025, 9, 1),
        LocalDate.of(2026, 1, 25),
        1,
        false,
        Collections.emptyList()
    );

    when(periodRepository.findById(periodId)).thenReturn(Optional.of(existingPeriod));
    when(periodRepository.existsByLabelIgnoreCaseAndAcademicYearIdAndIdNot(request.label(), yearId, periodId)).thenReturn(false);
    when(periodRepository.existsOverlappingDates(yearId, request.startDate(), request.endDate(), periodId)).thenReturn(false);
    when(periodRepository.save(existingPeriod)).thenReturn(existingPeriod);
    when(periodMapper.toResponse(existingPeriod)).thenReturn(expectedResponse);

    PeriodResponse response = periodService.updatePeriod(periodId, request);

    assertEquals("Semestre 1 Modifie", response.label());
    verify(periodRepository).save(existingPeriod);
  }
}
