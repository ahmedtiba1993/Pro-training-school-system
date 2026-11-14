package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.ResourceNotFoundException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Period;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.response.ActiveAcademicYearResponse;
import com.tiba.pts.modules.academicyear.mapper.AcademicYearMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import com.tiba.pts.modules.academicyear.repository.PeriodRepository;
import com.tiba.pts.modules.trainingsession.service.AccreditedPromotionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AcademicYearService - getCurrentAcademicYear Tests")
class AcademicYearServiceCurrentYearTest {

  @Mock private AcademicYearRepository academicYearRepository;
  @Mock private PeriodRepository periodRepository;
  @Mock private HolidayRepository holidayRepository;
  @Mock private AcademicYearMapper academicYearMapper;
  @Mock private AccreditedPromotionService accreditedPromotionService;

  @InjectMocks private AcademicYearService academicYearService;

  @Test
  @DisplayName("Should throw ResourceNotFoundException when no academic year is IN_PROGRESS")
  void shouldThrowWhenNoYearInProgress() {
    when(academicYearRepository.findByStatus(YearStatus.IN_PROGRESS))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> academicYearService.getCurrentAcademicYear())
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("NO_YEAR_CURRENTLY_IN_PROGRESS");
  }

  @Test
  @DisplayName("Should return null for currentPeriodLabel when no period is active (Inter-période)")
  void shouldReturnNullPeriodWhenInterPeriod() {
    LocalDate today = LocalDate.now();
    LocalDate startDate = today.minusMonths(3);
    LocalDate endDate = today.plusMonths(7);

    AcademicYear year = AcademicYear.builder()
        .id(1L)
        .label("2026-2027")
        .startDate(startDate)
        .endDate(endDate)
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .isDefault(true)
        .build();

    when(academicYearRepository.findByStatus(YearStatus.IN_PROGRESS))
        .thenReturn(Optional.of(year));
    when(periodRepository.findCurrentPeriodByYearId(eq(1L), any(LocalDate.class)))
        .thenReturn(Optional.empty());

    when(academicYearMapper.toActiveResponse(
        eq(year),
        anyLong(),
        anyInt(),
        isNull(),
        eq(0),
        isNull()))
        .thenAnswer(inv -> new ActiveAcademicYearResponse(
            1L,
            "2026-2027",
            startDate,
            endDate,
            YearStatus.IN_PROGRESS,
            inv.getArgument(1),
            inv.getArgument(2),
            null,
            0,
            null));

    ActiveAcademicYearResponse response = academicYearService.getCurrentAcademicYear();

    assertThat(response).isNotNull();
    assertThat(response.currentPeriodLabel()).isNull();
    assertThat(response.remainingDaysInCurrentPeriod()).isNull();
    assertThat(response.periodProgress()).isZero();
    assertThat(response.yearProgress()).isGreaterThan(0).isLessThanOrEqualTo(100);

    verify(academicYearMapper).toActiveResponse(
        eq(year),
        anyLong(),
        anyInt(),
        isNull(),
        eq(0),
        isNull());
  }

  @Test
  @DisplayName("Should populate active period details when today falls inside a period")
  void shouldPopulateActivePeriodDetailsWhenPeriodIsActive() {
    LocalDate today = LocalDate.now();
    LocalDate startDate = today.minusMonths(2);
    LocalDate endDate = today.plusMonths(8);

    AcademicYear year = AcademicYear.builder()
        .id(1L)
        .label("2026-2027")
        .startDate(startDate)
        .endDate(endDate)
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .isDefault(true)
        .build();

    Period period = Period.builder()
        .id(10L)
        .label("Semestre 1")
        .startDate(today.minusMonths(1))
        .endDate(today.plusMonths(2))
        .academicYear(year)
        .build();

    when(academicYearRepository.findByStatus(YearStatus.IN_PROGRESS))
        .thenReturn(Optional.of(year));
    when(periodRepository.findCurrentPeriodByYearId(eq(1L), any(LocalDate.class)))
        .thenReturn(Optional.of(period));

    when(academicYearMapper.toActiveResponse(
        eq(year),
        anyLong(),
        anyInt(),
        eq("Semestre 1"),
        anyInt(),
        anyLong()))
        .thenAnswer(inv -> new ActiveAcademicYearResponse(
            1L,
            "2026-2027",
            startDate,
            endDate,
            YearStatus.IN_PROGRESS,
            inv.getArgument(1),
            inv.getArgument(2),
            inv.getArgument(3),
            inv.getArgument(4),
            inv.getArgument(5)));

    ActiveAcademicYearResponse response = academicYearService.getCurrentAcademicYear();

    assertThat(response).isNotNull();
    assertThat(response.currentPeriodLabel()).isEqualTo("Semestre 1");
    assertThat(response.remainingDaysInCurrentPeriod()).isPositive();
    assertThat(response.periodProgress()).isGreaterThan(0).isLessThanOrEqualTo(100);
    assertThat(response.yearProgress()).isGreaterThan(0).isLessThanOrEqualTo(100);
  }
}
