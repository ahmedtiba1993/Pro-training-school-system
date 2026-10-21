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
  @DisplayName("AcceleratedPromotionRequest: should pass validation when registrationDeadline is before or equal to startDate")
  void acceleratedPromotionRequest_shouldPass_whenRegistrationDeadlineBeforeOrEqualToStartDate() {
    AcceleratedPromotionRequest request = new AcceleratedPromotionRequest();
    request.setName("Promotion Test");
    request.setTrainingId(1L);
    request.setRegistrationOpeningDate(LocalDate.of(2025, 1, 1));
    request.setRegistrationDeadline(LocalDate.of(2025, 1, 31));
    request.setStartDate(LocalDate.of(2025, 2, 1));
    request.setEndDate(LocalDate.of(2025, 6, 30));
    request.setRegistrationFee(BigDecimal.valueOf(100));
    request.setTuitionFee(BigDecimal.valueOf(1000));
    request.setCapacity(25);

    Set<ConstraintViolation<AcceleratedPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).noneMatch(v -> v.getMessage().equals("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("AcceleratedPromotionRequest: should fail validation when registrationDeadline is strictly after startDate")
  void acceleratedPromotionRequest_shouldFail_whenRegistrationDeadlineIsAfterStartDate() {
    AcceleratedPromotionRequest request = new AcceleratedPromotionRequest();
    request.setName("Promotion Test");
    request.setTrainingId(1L);
    request.setRegistrationOpeningDate(LocalDate.of(2025, 1, 1));
    request.setRegistrationDeadline(LocalDate.of(2025, 2, 10)); // After startDate
    request.setStartDate(LocalDate.of(2025, 2, 1));
    request.setEndDate(LocalDate.of(2025, 6, 30));
    request.setRegistrationFee(BigDecimal.valueOf(100));
    request.setTuitionFee(BigDecimal.valueOf(1000));
    request.setCapacity(25);

    Set<ConstraintViolation<AcceleratedPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("ContinuousPromotionRequest: should pass validation when registrationDeadline is before or equal to startDate")
  void continuousPromotionRequest_shouldPass_whenRegistrationDeadlineBeforeOrEqualToStartDate() {
    ContinuousPromotionRequest request = new ContinuousPromotionRequest();
    request.setName("Promotion Continue Test");
    request.setTrainingId(1L);
    request.setRegistrationOpeningDate(LocalDate.of(2025, 3, 1));
    request.setRegistrationDeadline(LocalDate.of(2025, 3, 31));
    request.setStartDate(LocalDate.of(2025, 4, 1));
    request.setEndDate(LocalDate.of(2025, 9, 30));
    request.setRegistrationFee(BigDecimal.valueOf(150));
    request.setTuitionFee(BigDecimal.valueOf(1200));
    request.setCapacity(20);

    Set<ConstraintViolation<ContinuousPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).noneMatch(v -> v.getMessage().equals("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }

  @Test
  @DisplayName("ContinuousPromotionRequest: should fail validation when registrationDeadline is strictly after startDate")
  void continuousPromotionRequest_shouldFail_whenRegistrationDeadlineIsAfterStartDate() {
    ContinuousPromotionRequest request = new ContinuousPromotionRequest();
    request.setName("Promotion Continue Test");
    request.setTrainingId(1L);
    request.setRegistrationOpeningDate(LocalDate.of(2025, 3, 1));
    request.setRegistrationDeadline(LocalDate.of(2025, 4, 5)); // After startDate
    request.setStartDate(LocalDate.of(2025, 4, 1));
    request.setEndDate(LocalDate.of(2025, 9, 30));
    request.setRegistrationFee(BigDecimal.valueOf(150));
    request.setTuitionFee(BigDecimal.valueOf(1200));
    request.setCapacity(20);

    Set<ConstraintViolation<ContinuousPromotionRequest>> violations = validator.validate(request);

    assertThat(violations).anyMatch(v -> v.getMessage().equals("REGISTRATION_DEADLINE_MUST_BE_BEFORE_OR_EQUAL_START_DATE"));
  }
}
