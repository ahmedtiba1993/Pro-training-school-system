package com.tiba.pts.modules.trainingsession.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContinuousPromotionRequest(
    @NotBlank(message = "SESSION_PROMOTION_NAME_REQUIRED")
        @Size(max = 255, message = "SESSION_PROMOTION_NAME_TOO_LONG")
        String name,
    @NotNull(message = "SESSION_REGISTRATION_OPENING_DATE_REQUIRED")
        LocalDate registrationOpeningDate,
    @NotNull(message = "SESSION_REGISTRATION_DEADLINE_REQUIRED") LocalDate registrationDeadline,
    @NotNull(message = "SESSION_START_DATE_REQUIRED") LocalDate startDate,
    @NotNull(message = "SESSION_END_DATE_REQUIRED") LocalDate endDate,
    @NotNull(message = "SESSION_REGISTRATION_FEE_REQUIRED")
        @DecimalMin(value = "0.0", inclusive = true, message = "SESSION_FEE_MUST_BE_POSITIVE")
        BigDecimal registrationFee,
    @NotNull(message = "SESSION_TUITION_FEE_REQUIRED")
        @DecimalMin(value = "0.0", inclusive = true, message = "SESSION_FEE_MUST_BE_POSITIVE")
        BigDecimal tuitionFee,
    @NotNull(message = "SESSION_CAPACITY_REQUIRED")
        @Min(value = 1, message = "SESSION_CAPACITY_MUST_BE_POSITIVE")
        Integer capacity,
    @Min(value = 1, message = "SESSION_MIN_CAPACITY_MUST_BE_POSITIVE")
        Integer minCapacity,
    @NotNull(message = "SESSION_TRAINING_ID_REQUIRED") Long trainingId) {

  public ContinuousPromotionRequest {
    if (name != null) {
      name = name.trim();
    }
    if (minCapacity == null) {
      minCapacity = 1;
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

  @JsonIgnore
  @AssertTrue(message = "SESSION_END_DATE_MUST_BE_AFTER_START_DATE")
  public boolean isEndDateAfterStartDate() {
    if (startDate == null || endDate == null) {
      return true;
    }
    return endDate.isAfter(startDate);
  }

  @JsonIgnore
  @AssertTrue(message = "SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE")
  public boolean isRegistrationDeadlineBeforeStartDate() {
    if (registrationDeadline == null || startDate == null) {
      return true;
    }
    return !registrationDeadline.isAfter(startDate);
  }

  @JsonIgnore
  @AssertTrue(message = "SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY")
  public boolean isMinCapacityValid() {
    if (minCapacity == null || capacity == null) {
      return true;
    }
    return minCapacity <= capacity;
  }
}
