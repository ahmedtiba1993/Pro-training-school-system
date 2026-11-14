package com.tiba.pts.modules.academicyear.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.tiba.pts.modules.academicyear.domain.enums.HolidayType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record HolidayRequest(
    @NotBlank(message = "TITLE_REQUIRED") String label,
    String labelAr,
    @NotNull(message = "START_DATE_REQUIRED") LocalDate startDate,
    LocalDate endDate,
    @NotNull(message = "HOLIDAY_TYPE_REQUIRED") HolidayType type,
    @NotNull(message = "ACADEMIC_YEAR_ID_REQUIRED") Long academicYearId) {

  public HolidayRequest {
    if (label != null) {
      label = label.trim();
    }
    if (labelAr != null) {
      labelAr = labelAr.trim();
    }
  }

  @JsonIgnore
  @AssertTrue(message = "ACADEMIC_HOLIDAY_END_DATE_BEFORE_START_DATE")
  public boolean isDateRangeValid() {
    // If startDate is null (handled by @NotNull) or if endDate is null (single day),
    if (startDate == null || endDate == null) {
      return true;
    }

    // Only perform the check if both dates are present
    return !endDate.isBefore(startDate);
  }
}
