package com.tiba.pts.modules.academicyear.dto.request;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AcademicYearRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  @DisplayName("Should automatically trim label in compact constructor")
  void shouldTrimLabelAutomatically() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            " 2025-2026 \t",
            LocalDate.of(2025, 9, 1),
            LocalDate.of(2026, 6, 30));

    assertEquals("2025-2026", request.label());

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);
    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should pass validation when label and dates are completely consistent")
  void shouldPassValidation_whenLabelMatchesStartAndEndDates() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            "2025-2026",
            LocalDate.of(2025, 9, 1),
            LocalDate.of(2026, 6, 30));

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should fail validation when gap between start year and end year in label is not 1")
  void shouldFailValidation_whenYearGapIsInvalid() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            "2025-2027",
            LocalDate.of(2025, 9, 1),
            LocalDate.of(2027, 6, 30));

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("INVALID_YEAR_GAP"));
  }

  @Test
  @DisplayName("Should fail validation when duration is not between 210 and 365/366 days")
  void shouldFailValidation_whenDurationIsInvalid() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            "2025-2026",
            LocalDate.of(2025, 9, 1),
            LocalDate.of(2026, 1, 1)); // ~122 days -> invalid (< 210)

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("INVALID_DURATION_MUST_BE_BETWEEN_210_AND_365_DAYS"));
  }

  @Test
  @DisplayName("Should pass validation for standard real-world school dates (e.g. 15 Sept to 10 May, 237 days)")
  void shouldPassValidation_whenDurationIsRealWorldSchoolYear() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            "2026-2027",
            LocalDate.of(2026, 9, 15),
            LocalDate.of(2027, 5, 10)); // 237 days -> valid

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);

    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should fail validation when duration exceeds one year")
  void shouldFailValidation_whenDurationExceedsMaxDays() {
    AcademicYearRequest request =
        new AcademicYearRequest(
            "2025-2026",
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2026, 12, 31)); // 729 days -> invalid (> 366)

    Set<ConstraintViolation<AcademicYearRequest>> violations = validator.validate(request);

    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("INVALID_DURATION_MUST_BE_BETWEEN_210_AND_365_DAYS"));
  }
}
