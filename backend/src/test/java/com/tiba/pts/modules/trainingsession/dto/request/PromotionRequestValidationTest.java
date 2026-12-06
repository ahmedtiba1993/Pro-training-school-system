package com.tiba.pts.modules.trainingsession.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PromotionRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  @DisplayName("AccreditedPromotionRequest: should trim name and pass when valid")
  void accreditedRequest_shouldPassWhenValid() {
    AccreditedPromotionRequest request =
        new AccreditedPromotionRequest(
            "  Promo Info  ",
            LocalDate.of(2025, 6, 1),
            LocalDate.of(2025, 8, 31),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30,
            1L,
            10L);

    assertThat(request.name()).isEqualTo("Promo Info");
    assertThat(validator.validate(request)).isEmpty();
  }

  @Test
  @DisplayName("AccreditedPromotionUpdateRequest: should fail when registrationDeadline <= openingDate")
  void accreditedUpdateRequest_shouldFailWhenDeadlineNotAfterOpening() {
    AccreditedPromotionUpdateRequest request =
        new AccreditedPromotionUpdateRequest(
            "Promo Info",
            LocalDate.of(2025, 6, 10),
            LocalDate.of(2025, 6, 10),
            new BigDecimal("200.00"),
            new BigDecimal("1500.00"),
            30);

    Set<ConstraintViolation<AccreditedPromotionUpdateRequest>> violations =
        validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("SESSION_REGISTRATION_DEADLINE_MUST_BE_AFTER_OPENING_DATE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionRequest: should pass when registrationDeadline <= startDate")
  void acceleratedPromotionRequest_shouldPass_whenRegistrationDeadlineBeforeOrEqualToStartDate() {
    AcceleratedPromotionRequest request =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 31),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            120,
            1L);

    Set<ConstraintViolation<AcceleratedPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("AcceleratedPromotionRequest: should fail when registrationDeadline is after startDate")
  void acceleratedPromotionRequest_shouldFail_whenRegistrationDeadlineIsAfterStartDate() {
    AcceleratedPromotionRequest request =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 2, 10),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            120,
            1L);

    Set<ConstraintViolation<AcceleratedPromotionRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(
            v ->
                v.getMessage()
                    .equals("SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionRequest: should allow null totalDuration and reject non-positive values")
  void acceleratedPromotionRequest_shouldValidateTotalDuration() {
    AcceleratedPromotionRequest omitted =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 31),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            null,
            1L);

    assertThat(validator.validate(omitted)).isEmpty();

    AcceleratedPromotionRequest nonPositive =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 31),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            0,
            1L);

    assertThat(validator.validate(nonPositive))
        .anyMatch(v -> v.getMessage().equals("SESSION_TOTAL_DURATION_MUST_BE_POSITIVE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionRequest: should allow same-day session and fail when endDate < startDate")
  void acceleratedPromotionRequest_shouldAllowSameDayAndRejectEndDateBeforeStartDate() {
    AcceleratedPromotionRequest sameDay =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 31),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 2, 1),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            8,
            1L);

    assertThat(validator.validate(sameDay)).isEmpty();

    AcceleratedPromotionRequest beforeStart =
        new AcceleratedPromotionRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 15),
            LocalDate.of(2025, 2, 2),
            LocalDate.of(2025, 2, 1),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            8,
            1L);

    assertThat(validator.validate(beforeStart))
        .anyMatch(
            v -> v.getMessage().equals("SESSION_END_DATE_MUST_BE_AFTER_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionUpdateRequest: should allow same-day session and fail when endDate < startDate")
  void acceleratedUpdateRequest_shouldAllowSameDayAndRejectEndDateBeforeStartDate() {
    AcceleratedPromotionUpdateRequest sameDay =
        new AcceleratedPromotionUpdateRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 15),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 2, 1),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            120);

    assertThat(validator.validate(sameDay)).isEmpty();

    AcceleratedPromotionUpdateRequest beforeStart =
        new AcceleratedPromotionUpdateRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 15),
            LocalDate.of(2025, 2, 2),
            LocalDate.of(2025, 2, 1),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            120);

    Set<ConstraintViolation<AcceleratedPromotionUpdateRequest>> violations =
        validator.validate(beforeStart);

    assertThat(violations)
        .anyMatch(
            v -> v.getMessage().equals("SESSION_END_DATE_MUST_BE_AFTER_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionUpdateRequest: should allow null totalDuration and reject non-positive values")
  void acceleratedUpdateRequest_shouldValidateTotalDuration() {
    AcceleratedPromotionUpdateRequest omitted =
        new AcceleratedPromotionUpdateRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 15),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            null);

    assertThat(validator.validate(omitted)).isEmpty();

    AcceleratedPromotionUpdateRequest nonPositive =
        new AcceleratedPromotionUpdateRequest(
            "Promotion Test",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 15),
            LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 6, 30),
            BigDecimal.valueOf(100),
            BigDecimal.valueOf(1000),
            25,
            0);

    assertThat(validator.validate(nonPositive))
        .anyMatch(v -> v.getMessage().equals("SESSION_TOTAL_DURATION_MUST_BE_POSITIVE"));
  }

  @Test
  @DisplayName("ContinuousPromotionRequest: should pass when valid")
  void continuousPromotionRequest_shouldPass_whenValid() {
    ContinuousPromotionRequest request =
        new ContinuousPromotionRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            5,
            1L);

    Set<ConstraintViolation<ContinuousPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("ContinuousPromotionRequest: should default minCapacity to 1 and enforce bounds")
  void continuousPromotionRequest_shouldDefaultAndValidateMinCapacity() {
    ContinuousPromotionRequest defaulted =
        new ContinuousPromotionRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            null,
            1L);

    assertThat(defaulted.minCapacity()).isEqualTo(1);
    assertThat(validator.validate(defaulted)).isEmpty();

    ContinuousPromotionRequest nonPositive =
        new ContinuousPromotionRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            0,
            1L);

    assertThat(validator.validate(nonPositive))
        .anyMatch(v -> v.getMessage().equals("SESSION_MIN_CAPACITY_MUST_BE_POSITIVE"));

    ContinuousPromotionRequest exceedsCapacity =
        new ContinuousPromotionRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            25,
            1L);

    assertThat(validator.validate(exceedsCapacity))
        .anyMatch(v -> v.getMessage().equals("SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY"));
  }

  @Test
  @DisplayName("ContinuousPromotionUpdateRequest: should fail when registrationDeadline is after startDate")
  void continuousUpdateRequest_shouldFail_whenRegistrationDeadlineIsAfterStartDate() {
    ContinuousPromotionUpdateRequest request =
        new ContinuousPromotionUpdateRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 4, 5),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            null);

    Set<ConstraintViolation<ContinuousPromotionUpdateRequest>> violations =
        validator.validate(request);

    assertThat(violations)
        .anyMatch(
            v ->
                v.getMessage()
                    .equals("SESSION_REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("ContinuousPromotionUpdateRequest: should allow null minCapacity and reject minCapacity > capacity")
  void continuousUpdateRequest_shouldValidateMinCapacity() {
    ContinuousPromotionUpdateRequest omitted =
        new ContinuousPromotionUpdateRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            null);

    assertThat(omitted.minCapacity()).isNull();
    assertThat(validator.validate(omitted)).isEmpty();

    ContinuousPromotionUpdateRequest exceeds =
        new ContinuousPromotionUpdateRequest(
            "Promotion Continue Test",
            LocalDate.of(2025, 3, 1),
            LocalDate.of(2025, 3, 31),
            LocalDate.of(2025, 4, 1),
            LocalDate.of(2025, 9, 30),
            BigDecimal.valueOf(150),
            BigDecimal.valueOf(1200),
            20,
            21);

    assertThat(validator.validate(exceeds))
        .anyMatch(v -> v.getMessage().equals("SESSION_MIN_CAPACITY_EXCEEDS_CAPACITY"));
  }

  @Test
  @DisplayName("PromotionSubjectRequest: should enforce [0.50, 20.00] bounds and 2 decimal scale")
  void promotionSubjectRequest_shouldValidateCoefficientBoundsAndPrecision() {
    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("0.50"), 10, 5)))
        .isEmpty();
    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("20.00"), 15, 0)))
        .isEmpty();
    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 12, 8)))
        .isEmpty();

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("0.49"), 10, 5)))
        .anyMatch(v -> v.getMessage().equals("SESSION_COEFFICIENT_MIN_VALUE"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("20.01"), 10, 5)))
        .anyMatch(v -> v.getMessage().equals("SESSION_COEFFICIENT_MAX_VALUE"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("1.234"), 10, 5)))
        .anyMatch(v -> v.getMessage().equals("SESSION_COEFFICIENT_INVALID_PRECISION"));
  }

  @Test
  @DisplayName("PromotionSubjectRequest: should require theoryHours and practicalHours and enforce bounds and positive total")
  void promotionSubjectRequest_shouldValidateHoursBoundsAndSum() {
    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), null, 10)))
        .anyMatch(v -> v.getMessage().equals("SESSION_THEORY_HOURS_REQUIRED"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 10, null)))
        .anyMatch(v -> v.getMessage().equals("SESSION_PRACTICAL_HOURS_REQUIRED"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), -1, 10)))
        .anyMatch(v -> v.getMessage().equals("SESSION_THEORY_HOURS_INVALID"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 1001, 0)))
        .anyMatch(v -> v.getMessage().equals("SESSION_THEORY_HOURS_EXCEEDS_MAX"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 10, -1)))
        .anyMatch(v -> v.getMessage().equals("SESSION_PRACTICAL_HOURS_INVALID"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 0, 1001)))
        .anyMatch(v -> v.getMessage().equals("SESSION_PRACTICAL_HOURS_EXCEEDS_MAX"));

    assertThat(
            validator.validate(
                new PromotionSubjectRequest(1L, 2L, null, new BigDecimal("2.00"), 0, 0)))
        .anyMatch(v -> v.getMessage().equals("SESSION_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO"));
  }
}
