package com.tiba.pts.modules.trainingsession.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PromotionSubjectRequest(
    @NotNull(message = "SESSION_PROMOTION_ID_REQUIRED") Long promotionId,
    @NotNull(message = "SESSION_SUBJECT_ID_REQUIRED") Long subjectId,
    Long academicPeriodId,
    @NotNull(message = "SESSION_COEFFICIENT_REQUIRED")
        @DecimalMin(value = "0.50", inclusive = true, message = "SESSION_COEFFICIENT_MIN_VALUE")
        @DecimalMax(value = "20.00", inclusive = true, message = "SESSION_COEFFICIENT_MAX_VALUE")
        @Digits(integer = 3, fraction = 2, message = "SESSION_COEFFICIENT_INVALID_PRECISION")
        BigDecimal coefficient,
    @NotNull(message = "SESSION_THEORY_HOURS_REQUIRED")
        @Min(value = 0, message = "SESSION_THEORY_HOURS_INVALID")
        @Max(value = 1000, message = "SESSION_THEORY_HOURS_EXCEEDS_MAX")
        Integer theoryHours,
    @NotNull(message = "SESSION_PRACTICAL_HOURS_REQUIRED")
        @Min(value = 0, message = "SESSION_PRACTICAL_HOURS_INVALID")
        @Max(value = 1000, message = "SESSION_PRACTICAL_HOURS_EXCEEDS_MAX")
        Integer practicalHours) {

  @JsonIgnore
  @AssertTrue(message = "SESSION_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO")
  public boolean isTotalHoursValid() {
    if (theoryHours == null || practicalHours == null || theoryHours < 0 || practicalHours < 0) {
      return true;
    }
    return theoryHours + practicalHours > 0;
  }
}
