package com.tiba.pts.modules.subject.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SubjectUpdateRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  private SubjectUpdateRequest buildValidRequest(BigDecimal defaultCoefficient) {
    return new SubjectUpdateRequest(
        "Algorithmique", null, 2, 2, defaultCoefficient);
  }

  @Test
  void shouldTrimNameInCompactConstructor() {
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("  Algorithmique  ", "Desc", 2, 1, BigDecimal.ONE);

    assertThat(request.name()).isEqualTo("Algorithmique");
    assertThat(validator.validate(request)).isEmpty();
  }

  @Test
  void shouldFail_whenNameIsBlank() {
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("   ", null, 2, 2, BigDecimal.ONE);

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("name");
              assertThat(violation.getMessage()).isEqualTo("SUBJECT_NAME_REQUIRED");
            });
  }

  @Test
  void shouldFail_whenDefaultCoefficientIsNull() {
    SubjectUpdateRequest request = buildValidRequest(null);

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("defaultCoefficient");
              assertThat(violation.getMessage()).isEqualTo("SUBJECT_DEFAULT_COEFFICIENT_REQUIRED");
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.0", "0.49", "-0.5", "-5.0"})
  void shouldFail_whenDefaultCoefficientIsTooLow(String invalidCoefficient) {
    SubjectUpdateRequest request = buildValidRequest(new BigDecimal(invalidCoefficient));

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("defaultCoefficient");
              assertThat(violation.getMessage()).isEqualTo("SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW");
            });
  }

  @Test
  void shouldFail_whenDefaultCoefficientExceedsMax() {
    SubjectUpdateRequest request = buildValidRequest(new BigDecimal("20.01"));

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("defaultCoefficient");
              assertThat(violation.getMessage())
                  .isEqualTo("SUBJECT_DEFAULT_COEFFICIENT_EXCEEDS_MAX");
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.5", "1.5", "20.0"})
  void shouldPass_whenDefaultCoefficientIsWithinBounds(String validCoefficient) {
    SubjectUpdateRequest request = buildValidRequest(new BigDecimal(validCoefficient));

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  void shouldFail_whenTotalHoursIsZero() {
    SubjectUpdateRequest request =
        new SubjectUpdateRequest("Algorithmique", null, 0, 0, BigDecimal.ONE);

    Set<ConstraintViolation<SubjectUpdateRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(
            violation ->
                "SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO".equals(violation.getMessage()));
  }

  @Test
  void shouldPass_whenOnlyTheoryOrOnlyPracticalHoursArePositive() {
    SubjectUpdateRequest theoryOnly =
        new SubjectUpdateRequest("Algorithmique", null, 4, 0, BigDecimal.ONE);
    assertThat(validator.validate(theoryOnly)).isEmpty();

    SubjectUpdateRequest practicalOnly =
        new SubjectUpdateRequest("Algorithmique", null, 0, 3, BigDecimal.ONE);
    assertThat(validator.validate(practicalOnly)).isEmpty();
  }
}
