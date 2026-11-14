package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Holiday;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.HolidayRequest;
import com.tiba.pts.modules.academicyear.mapper.HolidayMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HolidayServiceCreateSingleDayTest {

  @Mock
  private HolidayRepository holidayRepository;

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private HolidayMapper holidayMapper;

  @InjectMocks
  private HolidayService holidayService;

  @Test
  @DisplayName("HolidayRequest: should validate when startDate equals endDate (single-day holiday)")
  void holidayRequest_validWhenStartEqualsEnd() {
    HolidayRequest request = new HolidayRequest(
        "Fete du Travail",
        "عيد العمال",
        LocalDate.of(2026, 5, 1),
        LocalDate.of(2026, 5, 1),
        HolidayType.PUBLIC_HOLIDAY,
        1L
    );

    assertTrue(request.isDateRangeValid());
  }

  @Test
  @DisplayName("HolidayRequest: should validate when endDate is null")
  void holidayRequest_validWhenEndIsNull() {
    HolidayRequest request = new HolidayRequest(
        "Fete du Travail",
        "عيد العمال",
        LocalDate.of(2026, 5, 1),
        null,
        HolidayType.PUBLIC_HOLIDAY,
        1L
    );

    assertTrue(request.isDateRangeValid());
  }

  @Test
  @DisplayName("HolidayRequest: should reject when endDate is before startDate")
  void holidayRequest_invalidWhenEndBeforeStart() {
    HolidayRequest request = new HolidayRequest(
        "Invalid Holiday",
        null,
        LocalDate.of(2026, 5, 2),
        LocalDate.of(2026, 5, 1),
        HolidayType.PUBLIC_HOLIDAY,
        1L
    );

    assertFalse(request.isDateRangeValid());
  }

  @Test
  @DisplayName("Holiday: getNumberOfDays should return 1 for a single-day holiday")
  void holiday_getNumberOfDays_singleDay() {
    Holiday holidaySameDate = Holiday.builder()
        .startDate(LocalDate.of(2026, 5, 1))
        .endDate(LocalDate.of(2026, 5, 1))
        .build();
    assertEquals(1, holidaySameDate.getNumberOfDays());

    Holiday holidayNullEnd = Holiday.builder()
        .startDate(LocalDate.of(2026, 5, 1))
        .endDate(null)
        .build();
    assertEquals(1, holidayNullEnd.getNumberOfDays());
  }

  @Test
  @DisplayName("HolidayService.createHoliday: should populate endDate with startDate when request endDate is null")
  void createHoliday_populatesEndDateWhenNullInRequest() {
    Long yearId = 1L;
    LocalDate day = LocalDate.of(2026, 5, 1);
    AcademicYear year = AcademicYear.builder()
        .id(yearId)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .status(YearStatus.IN_PROGRESS)
        .build();

    HolidayRequest request = new HolidayRequest(
        "Fete du Travail",
        "عيد العمال",
        day,
        null,
        HolidayType.PUBLIC_HOLIDAY,
        yearId
    );

    Holiday holidayEntity = Holiday.builder()
        .label(request.label())
        .startDate(day)
        .endDate(null)
        .build();

    Holiday savedHoliday = Holiday.builder()
        .id(100L)
        .label(request.label())
        .startDate(day)
        .endDate(day)
        .academicYear(year)
        .build();

    when(academicYearRepository.findById(yearId)).thenReturn(Optional.of(year));
    when(holidayRepository.existsOverlappingDates(yearId, day, day, null)).thenReturn(false);
    when(holidayRepository.existsByLabelIgnoreCaseAndAcademicYearId(request.label(), yearId)).thenReturn(false);
    when(holidayMapper.toEntity(request)).thenReturn(holidayEntity);
    when(holidayRepository.save(any(Holiday.class))).thenReturn(savedHoliday);

    Long savedId = holidayService.createHoliday(request);

    assertEquals(100L, savedId);

    ArgumentCaptor<Holiday> captor = ArgumentCaptor.forClass(Holiday.class);
    verify(holidayRepository).save(captor.capture());
    Holiday captured = captor.getValue();

    assertNotNull(captured.getEndDate(), "endDate must NOT be null in DB");
    assertEquals(day, captured.getEndDate(), "endDate must equal startDate for single-day holiday");
  }
}
