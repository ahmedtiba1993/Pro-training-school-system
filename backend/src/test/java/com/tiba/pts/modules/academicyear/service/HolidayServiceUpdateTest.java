package com.tiba.pts.modules.academicyear.service;

import com.tiba.pts.core.exception.BusinessValidationException;
import com.tiba.pts.core.exception.EntityAlreadyExistsException;
import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Holiday;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.HolidayRequest;
import com.tiba.pts.modules.academicyear.dto.response.HolidayResponse;
import com.tiba.pts.modules.academicyear.mapper.HolidayMapper;
import com.tiba.pts.modules.academicyear.repository.AcademicYearRepository;
import com.tiba.pts.modules.academicyear.repository.HolidayRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HolidayServiceUpdateTest {

  @Mock
  private HolidayRepository holidayRepository;

  @Mock
  private AcademicYearRepository academicYearRepository;

  @Mock
  private HolidayMapper holidayMapper;

  @InjectMocks
  private HolidayService holidayService;

  @Test
  @DisplayName("Should successfully update holiday and preserve managed AcademicYear entity")
  void updateHoliday_success_preservesManagedAcademicYear() {
    Long holidayId = 1L;
    Long yearId = 10L;

    AcademicYear managedYear = AcademicYear.builder()
        .id(yearId)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .build();

    Holiday existingHoliday = Holiday.builder()
        .id(holidayId)
        .label("Vacances d'Hiver")
        .labelAr("عطلة الشتاء")
        .type(HolidayType.SCHOOL_BREAK)
        .startDate(LocalDate.of(2025, 12, 20))
        .endDate(LocalDate.of(2026, 1, 5))
        .academicYear(managedYear)
        .build();

    HolidayRequest request = new HolidayRequest(
        "Vacances d'Hiver Modifiees",
        "عطلة الشتاء المعدلة",
        LocalDate.of(2025, 12, 22),
        LocalDate.of(2026, 1, 6),
        HolidayType.SCHOOL_BREAK,
        yearId
    );

    HolidayResponse expectedResponse = new HolidayResponse(
        holidayId,
        "Vacances d'Hiver Modifiees",
        "عطلة الشتاء المعدلة",
        LocalDate.of(2025, 12, 22),
        LocalDate.of(2026, 1, 6),
        HolidayType.SCHOOL_BREAK,
        yearId,
        16L
    );

    when(holidayRepository.findById(holidayId)).thenReturn(Optional.of(existingHoliday));
    when(holidayRepository.existsByLabelIgnoreCaseAndAcademicYearIdAndIdNot(
        request.label(), yearId, holidayId)).thenReturn(false);
    when(holidayRepository.existsOverlappingDates(
        yearId, request.startDate(), request.endDate(), holidayId)).thenReturn(false);
    when(holidayRepository.save(existingHoliday)).thenReturn(existingHoliday);
    when(holidayMapper.toResponse(existingHoliday)).thenReturn(expectedResponse);

    HolidayResponse response = holidayService.updateHoliday(holidayId, request);

    assertNotNull(response);
    assertEquals("Vacances d'Hiver Modifiees", response.label());
    assertSame(managedYear, existingHoliday.getAcademicYear());
    assertEquals("2025-2026", existingHoliday.getAcademicYear().getLabel());
    assertEquals(YearStatus.IN_PROGRESS, existingHoliday.getAcademicYear().getStatus());
    verify(holidayMapper).updateEntityFromRequest(request, existingHoliday);
    verify(holidayRepository).save(existingHoliday);
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when attempting to move holiday to another academic year")
  void updateHoliday_throwsWhenMovingToAnotherYear() {
    Long holidayId = 1L;
    Long originalYearId = 10L;
    Long differentYearId = 99L;

    AcademicYear managedYear = AcademicYear.builder()
        .id(originalYearId)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .build();

    Holiday existingHoliday = Holiday.builder()
        .id(holidayId)
        .label("Vacances")
        .academicYear(managedYear)
        .build();

    HolidayRequest request = new HolidayRequest(
        "Vacances",
        null,
        LocalDate.of(2025, 12, 20),
        LocalDate.of(2026, 1, 5),
        HolidayType.SCHOOL_BREAK,
        differentYearId
    );

    when(holidayRepository.findById(holidayId)).thenReturn(Optional.of(existingHoliday));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> holidayService.updateHoliday(holidayId, request)
    );

    assertEquals("CANNOT_MOVE_HOLIDAY_TO_ANOTHER_ACADEMIC_YEAR", ex.getMessage());
    verify(holidayRepository, never()).save(any());
  }

  @Test
  @DisplayName("Should throw BusinessValidationException when parent academic year is locked")
  void updateHoliday_throwsWhenParentYearLocked() {
    Long holidayId = 1L;
    Long yearId = 10L;

    AcademicYear managedYear = AcademicYear.builder()
        .id(yearId)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .isLocked(true)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .build();

    Holiday existingHoliday = Holiday.builder()
        .id(holidayId)
        .label("Vacances")
        .academicYear(managedYear)
        .build();

    HolidayRequest request = new HolidayRequest(
        "Vacances",
        null,
        LocalDate.of(2025, 12, 20),
        LocalDate.of(2026, 1, 5),
        HolidayType.SCHOOL_BREAK,
        yearId
    );

    when(holidayRepository.findById(holidayId)).thenReturn(Optional.of(existingHoliday));

    BusinessValidationException ex = assertThrows(
        BusinessValidationException.class,
        () -> holidayService.updateHoliday(holidayId, request)
    );

    assertEquals("ACADEMIC_YEAR_IS_LOCKED", ex.getMessage());
    verify(holidayRepository, never()).save(any());
  }
}
