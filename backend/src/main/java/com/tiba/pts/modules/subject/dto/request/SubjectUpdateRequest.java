package com.tiba.pts.modules.subject.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record SubjectUpdateRequest(
    @NotBlank(message = "SUBJECT_NAME_REQUIRED")
        @Size(max = 255, message = "SUBJECT_NAME_TOO_LONG")
        String name,
    @Size(max = 5000, message = "SUBJECT_DESCRIPTION_TOO_LONG") String description,
    @NotNull(message = "SUBJECT_THEORY_HOURS_REQUIRED")
        @Min(value = 0, message = "SUBJECT_THEORY_HOURS_INVALID")
        @Max(value = 1000, message = "SUBJECT_THEORY_HOURS_EXCEEDS_MAX")
        Integer theoryHours,
    @NotNull(message = "SUBJECT_PRACTICAL_HOURS_REQUIRED")
        @Min(value = 0, message = "SUBJECT_PRACTICAL_HOURS_INVALID")
        @Max(value = 1000, message = "SUBJECT_PRACTICAL_HOURS_EXCEEDS_MAX")
        Integer practicalHours,
    @NotNull(message = "SUBJECT_DEFAULT_COEFFICIENT_REQUIRED")
        @DecimalMin(value = "0.5", message = "SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW")
        @DecimalMax(value = "20.0", message = "SUBJECT_DEFAULT_COEFFICIENT_EXCEEDS_MAX")
        @Digits(integer = 3, fraction = 2, message = "SUBJECT_DEFAULT_COEFFICIENT_INVALID_PRECISION")
        BigDecimal defaultCoefficient) {

  public SubjectUpdateRequest {
    name = (name != null) ? name.trim() : null;
  }

  @JsonIgnore
  @AssertTrue(message = "SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO")
  public boolean isTotalHoursValid() {
    if (theoryHours == null || practicalHours == null || theoryHours < 0 || practicalHours < 0) {
      return true;
    }
    return theoryHours + practicalHours > 0;
  }
}
