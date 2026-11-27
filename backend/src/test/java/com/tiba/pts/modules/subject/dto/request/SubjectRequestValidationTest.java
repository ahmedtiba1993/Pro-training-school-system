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

class SubjectRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  private SubjectRequest buildValidRequest(BigDecimal defaultCoefficient) {
    SubjectRequest request = new SubjectRequest();
    request.setCode("INFO_ALGO");
    request.setName("Algorithmique");
    request.setTheoryHours(2);
    request.setPracticalHours(2);
    request.setDefaultCoefficient(defaultCoefficient);
    request.setTrainingId(1L);
    return request;
  }

  @Test
  void shouldFail_whenDefaultCoefficientIsNull() {
    SubjectRequest request = buildValidRequest(null);

    Set<ConstraintViolation<SubjectRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("defaultCoefficient");
              assertThat(violation.getMessage()).isEqualTo("SUBJECT_DEFAULT_COEFFICIENT_REQUIRED");
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.0", "0.49", "-0.5", "-5.0"})
  void shouldFail_whenDefaultCoefficientIsZeroOrNegative(String invalidCoefficient) {
    SubjectRequest request = buildValidRequest(new BigDecimal(invalidCoefficient));

    Set<ConstraintViolation<SubjectRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anySatisfy(
            violation -> {
              assertThat(violation.getPropertyPath().toString()).isEqualTo("defaultCoefficient");
              assertThat(violation.getMessage())
                  .isEqualTo("SUBJECT_DEFAULT_COEFFICIENT_TOO_LOW");
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"0.5", "1.0", "2.5", "20.0"})
  void shouldPass_whenDefaultCoefficientIsPositive(String validCoefficient) {
    SubjectRequest request = buildValidRequest(new BigDecimal(validCoefficient));

    Set<ConstraintViolation<SubjectRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  void shouldFail_whenTotalHoursIsZero() {
    SubjectRequest request = buildValidRequest(BigDecimal.ONE);
    request.setTheoryHours(0);
    request.setPracticalHours(0);

    Set<ConstraintViolation<SubjectRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(
            violation ->
                "SUBJECT_TOTAL_HOURS_MUST_BE_GREATER_THAN_ZERO".equals(violation.getMessage()));
  }

  @Test
  void shouldPass_whenOnlyTheoryOrOnlyPracticalHoursArePositive() {
    SubjectRequest theoryOnly = buildValidRequest(BigDecimal.ONE);
    theoryOnly.setTheoryHours(4);
    theoryOnly.setPracticalHours(0);
    assertThat(validator.validate(theoryOnly)).isEmpty();

    SubjectRequest practicalOnly = buildValidRequest(BigDecimal.ONE);
    practicalOnly.setTheoryHours(0);
    practicalOnly.setPracticalHours(3);
    assertThat(validator.validate(practicalOnly)).isEmpty();
  }
}
