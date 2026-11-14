package com.tiba.pts.modules.academicyear.mapper;

import com.tiba.pts.modules.academicyear.domain.entity.AcademicYear;
import com.tiba.pts.modules.academicyear.domain.entity.Holiday;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import com.tiba.pts.modules.academicyear.domain.enums.YearStatus;
import com.tiba.pts.modules.academicyear.dto.request.HolidayRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class HolidayMapperTest {

  private HolidayMapper mapper;

  @BeforeEach
  void setUp() {
    mapper = new HolidayMapperImpl();
  }

  @Test
  @DisplayName("updateEntityFromRequest should update holiday fields without overwriting managed AcademicYear")
  void updateEntityFromRequest_shouldNotOverwriteManagedAcademicYear() {
    AcademicYear managedYear = AcademicYear.builder()
        .id(10L)
        .label("2025-2026")
        .status(YearStatus.IN_PROGRESS)
        .isLocked(false)
        .startDate(LocalDate.of(2025, 9, 1))
        .endDate(LocalDate.of(2026, 6, 30))
        .build();

    Holiday holiday = Holiday.builder()
        .id(1L)
        .label("Vacances Originales")
        .labelAr("العطلة الأصلية")
        .type(HolidayType.PUBLIC_HOLIDAY)
        .startDate(LocalDate.of(2025, 11, 1))
        .endDate(LocalDate.of(2025, 11, 2))
        .academicYear(managedYear)
        .build();

    HolidayRequest request = new HolidayRequest(
        "Vacances Mises A Jour",
        "العطلة المحدثة",
        LocalDate.of(2025, 11, 5),
        LocalDate.of(2025, 11, 10),
        HolidayType.SCHOOL_BREAK,
        10L
    );

    mapper.updateEntityFromRequest(request, holiday);

    // Assert that holiday fields were updated
    assertEquals("Vacances Mises A Jour", holiday.getLabel());
    assertEquals("العطلة المحدثة", holiday.getLabelAr());
    assertEquals(LocalDate.of(2025, 11, 5), holiday.getStartDate());
    assertEquals(LocalDate.of(2025, 11, 10), holiday.getEndDate());
    assertEquals(HolidayType.SCHOOL_BREAK, holiday.getType());

    // Assert that the managed AcademicYear reference is preserved with all its fields intact
    assertSame(managedYear, holiday.getAcademicYear());
    assertEquals("2025-2026", holiday.getAcademicYear().getLabel());
    assertEquals(YearStatus.IN_PROGRESS, holiday.getAcademicYear().getStatus());
    assertEquals(LocalDate.of(2025, 9, 1), holiday.getAcademicYear().getStartDate());
    assertEquals(LocalDate.of(2026, 6, 30), holiday.getAcademicYear().getEndDate());
  }
}
