package com.tiba.pts.modules.academicyear.dto.request;

import com.tiba.pts.modules.academicyear.domain.enums.SessionType;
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

class ExamSessionRequestValidationTest {

  private static Validator validator;

  @BeforeAll
  static void setUpValidator() {
    ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
    validator = factory.getValidator();
  }

  @Test
  @DisplayName("Should automatically trim label in compact constructor")
  void shouldTrimLabelAutomatically() {
    ExamSessionRequest request =
        new ExamSessionRequest(
            "  Session Principale  ",
            SessionType.MAIN,
            LocalDate.of(2026, 6, 1),
            LocalDate.of(2026, 6, 10),
            1L);

    assertEquals("Session Principale", request.label());
    Set<ConstraintViolation<ExamSessionRequest>> violations = validator.validate(request);
    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should accept single day exam session (startDate == endDate)")
  void shouldAcceptSingleDayExamSession() {
    ExamSessionRequest request =
        new ExamSessionRequest(
            "Examen Final Journée Unique",
            SessionType.MAIN,
            LocalDate.of(2026, 6, 15),
            LocalDate.of(2026, 6, 15),
            1L);

    Set<ConstraintViolation<ExamSessionRequest>> violations = validator.validate(request);
    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should accept multi-day exam session (startDate < endDate)")
  void shouldAcceptMultiDayExamSession() {
    ExamSessionRequest request =
        new ExamSessionRequest(
            "Session Principale",
            SessionType.MAIN,
            LocalDate.of(2026, 6, 1),
            LocalDate.of(2026, 6, 10),
            1L);

    Set<ConstraintViolation<ExamSessionRequest>> violations = validator.validate(request);
    assertThat(violations).isEmpty();
  }

  @Test
  @DisplayName("Should reject inverted date range (endDate < startDate)")
  void shouldRejectInvertedDateRange() {
    ExamSessionRequest request =
        new ExamSessionRequest(
            "Session Invalide",
            SessionType.MAIN,
            LocalDate.of(2026, 6, 10),
            LocalDate.of(2026, 6, 1),
            1L);

    Set<ConstraintViolation<ExamSessionRequest>> violations = validator.validate(request);
    assertThat(violations)
        .anyMatch(v -> v.getMessage().equals("END_DATE_MUST_BE_AFTER_START_DATE"));
  }

  @Test
  @DisplayName("Should reject blank label")
  void shouldRejectBlankLabel() {
    ExamSessionRequest request =
        new ExamSessionRequest(
            "   ",
            SessionType.MAIN,
            LocalDate.of(2026, 6, 1),
            LocalDate.of(2026, 6, 10),
            1L);

    Set<ConstraintViolation<ExamSessionRequest>> violations = validator.validate(request);
    assertThat(violations).anyMatch(v -> v.getMessage().equals("LABEL_REQUIRED"));
  }
}
