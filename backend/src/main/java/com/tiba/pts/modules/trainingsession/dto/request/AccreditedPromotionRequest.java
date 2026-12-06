package com.tiba.pts.modules.trainingsession.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AccreditedPromotionRequest(
    @NotBlank(message = "SESSION_PROMOTION_NAME_REQUIRED")
        @Size(max = 255, message = "SESSION_PROMOTION_NAME_TOO_LONG")
        String name,
    @NotNull(message = "SESSION_REGISTRATION_OPENING_DATE_REQUIRED")
        LocalDate registrationOpeningDate,
    @NotNull(message = "SESSION_REGISTRATION_DEADLINE_REQUIRED") LocalDate registrationDeadline,
    @NotNull(message = "SESSION_REGISTRATION_FEE_REQUIRED")
        @DecimalMin(value = "0.0", inclusive = true, message = "SESSION_FEE_MUST_BE_POSITIVE")
        BigDecimal registrationFee,
    @NotNull(message = "SESSION_TUITION_FEE_REQUIRED")
        @DecimalMin(value = "0.0", inclusive = true, message = "SESSION_FEE_MUST_BE_POSITIVE")
        BigDecimal tuitionFee,
    @NotNull(message = "SESSION_CAPACITY_REQUIRED")
        @Min(value = 1, message = "SESSION_CAPACITY_MUST_BE_POSITIVE")
        Integer capacity,
    @NotNull(message = "SESSION_TRAINING_ID_REQUIRED") Long trainingId,
    @NotNull(message = "SESSION_ACADEMIC_YEAR_ID_REQUIRED") Long academicYearId) {

  public AccreditedPromotionRequest {
    if (name != null) {
      name = name.trim();
    }
  }

  @JsonIgnore
  @AssertTrue(message = "SESSION_REGISTRATION_DEADLINE_MUST_BE_AFTER_OPENING_DATE")
  public boolean isDateRangeValid() {
    if (registrationOpeningDate == null || registrationDeadline == null) {
      return true;
    }
    return registrationDeadline.isAfter(registrationOpeningDate);
  }
}
